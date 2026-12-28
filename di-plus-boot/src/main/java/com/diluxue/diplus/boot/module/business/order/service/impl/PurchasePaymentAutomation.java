package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO.Transition;
import com.diluxue.diplus.boot.module.business.finance.service.PurchasePrepayment;
import com.diluxue.diplus.boot.module.business.order.dao.OrderInstallmentDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderInstallmentAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderInstallmentEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.order.service.OrderRules;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.current;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;
import static com.diluxue.diplus.boot.module.business.order.service.impl.PurchasePaymentPolicies.*;

/** 仅由面辅料采购保存、审核和反审核事务触发。分期是计划，预付款才占用财务来源额度。 */
@Component
@RequiredArgsConstructor
class PurchasePaymentAutomation {
    private final AutomationService automation;
    private final OrderInstallmentDao installments;
    private final TradeOrderDao orders;
    private final OrderReferences references;
    private final StockReferences stock;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final PageDesignService design;
    private final PurchasePrepayment prepayments;
    private final AuditEventPublisher publisher;

    /** 主单落库后才执行。无手工计划时按固定时机生成，避免覆盖人工维护的期数和动态列。 */
    void generate(TradeOrderEntity order, String action, boolean creating) {
        if ("save".equals(action) || "approve".equals(action)) {
            if (automation.get(INSTALLMENTS) && matches(order, automation.get(PLAN_TYPE))
                    && "save".equals(action) == "1".equals(automation.get(PLAN_STAGE))) {
                generatePlan(order, creating, "save".equals(action));
            }
        }
        if (!("approve".equals(action) || "finance".equals(action)) || !automation.get(PREPAYMENT)
                || !matches(order, automation.get(PREPAY_TYPE))
                || "finance".equals(action) != "2".equals(automation.get(PREPAY_STAGE))) return;
        // 审核至财审之间改配置时不重复占用。
        if (order.getAutoPrepaymentId() != null) return;
        authorize(order, "autoprepayment");
        var payment = prepayments.create(order, automation.get(APPROVE), automation.get(POST));
        link(order, action, payment);
    }

    /** 预付款关联保留原节点与财务版本，复核主单刚成功写入的版本和操作范围。 */
    private void link(TradeOrderEntity order, String stage, Transition payment) {
        var wrapper = Wrappers.lambdaUpdate(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getId, order.getId()).eq(TradeOrderEntity::getKind, current().name())
                .eq(TradeOrderEntity::getVersion, order.getVersion())
                .isNull(payment != null, TradeOrderEntity::getAutoPrepaymentId)
                .eq(payment == null, TradeOrderEntity::getAutoPrepaymentId, order.getAutoPrepaymentId())
                .set(TradeOrderEntity::getAutoPrepaymentId, payment == null ? null : payment.id())
                .set(TradeOrderEntity::getAutoPrepaymentVersion, payment == null ? null : payment.version())
                .set(TradeOrderEntity::getAutoPrepaymentStage, stage);
        RequestUtil.verifyCurrentSession();
        check(orders.update(null, scopes.update(wrapper, current().scope, TradeOrderEntity::getDepartmentId)) == 1,
                "采购预付款关联已变化，请刷新");
        record(order, payment == null ? "解除自动预付款关联" : "自动生成预付款", 1);
    }

    /** 原配置即使停用，也不能跳过对上轮自动结果的核对。手工预付仍由原有采购占用保护处理。 */
    void undo(TradeOrderEntity order, String action) {
        boolean approval = "unapprove".equals(action) || "reject".equals(action) && "APPROVED".equals(order.getStatus());
        boolean finance = "unfinance".equals(action);
        if (!approval && !finance) return;
        if (order.getAutoPrepaymentId() != null && (finance ? "finance" : "approve").equals(order.getAutoPrepaymentStage())) {
            authorize(order, "autoprepayment");
            lock(order);
            prepayments.cancel(order);
            link(order, null, null);
        }
        if (!approval) return;
        var query = Wrappers.lambdaQuery(OrderInstallmentEntity.class).eq(OrderInstallmentEntity::getOrderId, order.getId())
                .eq(OrderInstallmentEntity::getPaymentTrigger, "APPROVE");
        var generated = installments.selectList(query);
        if (generated.isEmpty()) return;
        authorizePlan(order, false, false);
        lock(order);
        RequestUtil.verifyCurrentSession();
        check(installments.delete(query) == generated.size(), "审核分期已变化，请刷新");
        design.saveRowChanges(current().resource, order.getId(), "installments", List.of(), List.of(), List.of(),
                generated.stream().map(OrderInstallmentEntity::getId).collect(java.util.stream.Collectors.toSet()));
        record(order, "撤销审核生成的采购分期", generated.size());
    }

    /** 反向操作先锁采购版本，禁止并发操作在核对与释放财务引用之间改变原单。 */
    private void lock(TradeOrderEntity order) {
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId)
                .eq(TradeOrderEntity::getId, order.getId()).eq(TradeOrderEntity::getKind, current().name())
                .eq(TradeOrderEntity::getVersion, order.getVersion()).eq(TradeOrderEntity::getStatus, order.getStatus());
        check(orders.selectOne(scopes.query(query, current().scope, TradeOrderEntity::getDepartmentId)
                .last("FOR UPDATE")) != null, "采购单已变化，请刷新");
    }

    /** 保存生成的计划随采购金额、填单日重算。已改比例或金额的行、手工行、已换付款方式的草稿保留原计划。 */
    void refreshPlan(TradeOrderEntity order, TradeOrderEntity previous) {
        if (previous.getTotalAmount() == null || previous.getTotalAmount().signum() <= 0
                || previous.getTotalAmount().compareTo(order.getTotalAmount()) == 0
                && Objects.equals(previous.getOrderDate(), order.getOrderDate())) return;
        if (!automation.get(INSTALLMENTS) || !"1".equals(automation.get(PLAN_STAGE))
                || !matches(order, automation.get(PLAN_TYPE)) || !matches(previous, order.getPayType())) return;
        var saved = previous.getInstallments();
        if (saved == null) saved = installments.selectList(Wrappers.lambdaQuery(OrderInstallmentEntity.class)
                .eq(OrderInstallmentEntity::getOrderId, order.getId()).orderByAsc(OrderInstallmentEntity::getPositionNo));
        if (saved.isEmpty() || saved.stream().anyMatch(item -> !"SAVE".equals(item.getPaymentTrigger()))) return;
        var rates = RATES.stream().map(automation::get).toList();
        if ("单期".equals(previous.getPaymentStages()) && rates.stream().filter(rate -> rate.signum() > 0).count() > 1) return;
        var expected = plan(previous, rates, true);
        if (!samePlan(saved, expected) || order.getInstallments() != null && !samePlan(order.getInstallments(), expected)) return;
        authorizePlan(order, false, false);
        var changed = plan(order, rates, true);
        previous.setInstallments(saved);
        if (order.getInstallments() == null) order.setInstallments(BeanUtil.copyList(saved, OrderInstallmentEntity.class));
        for (int i = 0; i < changed.size(); i++) {
            order.getInstallments().get(i).setAmount(changed.get(i).getAmount());
            order.getInstallments().get(i).setPayDate(changed.get(i).getPayDate());
        }
        record(order, "重算保存生成的采购分期", changed.size());
    }

    /** 比较业务值而非小数尾零，手工行即使金额相同也不可转成自动管理。 */
    static boolean samePlan(List<OrderInstallmentEntity> actual, List<OrderInstallmentEntity> expected) {
        if (actual.size() != expected.size()) return false;
        for (int i = 0; i < actual.size(); i++) {
            var row = actual.get(i);
            var original = expected.get(i);
            if (!"SAVE".equals(row.getPaymentTrigger()) || !Objects.equals(row.getPeriod(), original.getPeriod())
                    || !Objects.equals(row.getPayDate(), original.getPayDate()) || row.getPercentage() == null
                    || row.getPercentage().compareTo(original.getPercentage()) != 0 || row.getAmount() == null
                    || row.getAmount().compareTo(original.getAmount()) != 0) return false;
        }
        return true;
    }

    /** 精确匹配已配置付款方式。空白不产生自动动作。 */
    static boolean matches(TradeOrderEntity order, String type) {
        return type != null && !type.isBlank() && type.equals(order.getPayType());
    }

    /** 当前采购已锁定，校验实际仓库、往来对象以及关联价格和汇率的可见性。 */
    private void authorize(TradeOrderEntity order, String operation) {
        var resource = current().resource;
        var permission = "order:" + resource.toLowerCase(Locale.ROOT) + ":";
        check(DemandLedger.allowed(permission + "query") && DemandLedger.allowed(permission + operation),
                "请检查采购自动分期或自动预付执行权限");
        check(List.of("status", "partyId", "payType", "totalAmount", "lines").stream().allMatch(k -> fields.canView(resource, k))
                && List.of("quantity", "price", "amount").stream().allMatch(k -> fields.canView(resource + "Line", k)),
                "请检查采购来源和金额查看权限");
        if ("autoprepayment".equals(operation)) {
            check(List.of("bankAccountId", "currencyId", "exchangeRate").stream().allMatch(k -> fields.canView(resource, k)),
                    "请检查账户、币种和汇率查看权限");
        }
        check(order.getPartyId() != null, "请填写采购供应商");
        references.requireParty(order.getPartyId());
        if (order.getWarehouse() != null && !order.getWarehouse().isBlank()) {
            check(fields.canView(resource, "warehouse"), "请检查采购仓库查看权限");
            stock.requirePurchaseWarehouse(order.getWarehouse());
        }
    }

    /** 分期独立核对主单整组、分期列及执行动作。 */
    private void authorizePlan(TradeOrderEntity order, boolean creating, boolean adding) {
        authorize(order, "autoinstallment");
        var resource = current().resource;
        check(List.of("orderDate", "installments", "paymentStages").stream().allMatch(k -> fields.canView(resource, k)),
                "请检查采购分期和日期查看权限");
        fields.requireEdit(resource + (creating ? "Create" : ""), "installments");
        for (var key : List.of("period", "percentage", "amount", "payDate")) {
            check(fields.canView(resource + "Installment", key), "请检查采购分期明细查看权限");
            fields.requireEdit(resource + "Installment" + (adding ? "Create" : ""), key);
        }
    }

    /** 付款比例按累计值算尾差，停用期不占行，保留原期号。 */
    static List<OrderInstallmentEntity> plan(TradeOrderEntity order, List<BigDecimal> rates, boolean save) {
        check(order.getOrderDate() != null, "分期计划需要采购填单日");
        var result = new ArrayList<OrderInstallmentEntity>();
        for (int index = 0; index < rates.size(); index++) {
            if (rates.get(index).signum() == 0) continue;
            var row = new OrderInstallmentEntity();
            row.setOrderId(order.getId());
            row.setPaymentTrigger(save ? "SAVE" : "APPROVE");
            row.setPeriod("第" + (index + 1) + "期");
            row.setPercentage(rates.get(index));
            row.setPayDate(order.getOrderDate());
            result.add(row);
        }
        check(!result.isEmpty(), "自动分期至少配置一期有效比例");
        check(!"单期".equals(order.getPaymentStages()) || result.size() == 1, "单期付款不能自动生成多期计划");
        OrderRules.checkInstallments(result, order.getTotalAmount());
        return result;
    }

    /** 生成行使用数据库稳定键。新增动态必填列没有合法值时整单回滚。 */
    private void generatePlan(TradeOrderEntity order, boolean creating, boolean save) {
        if (order.getTotalAmount() == null || order.getTotalAmount().signum() <= 0) return;
        if (installments.exists(Wrappers.lambdaQuery(OrderInstallmentEntity.class)
                .eq(OrderInstallmentEntity::getOrderId, order.getId()))) return;
        authorizePlan(order, creating, true);
        var rows = plan(order, RATES.stream().map(automation::get).toList(), save);
        RequestUtil.verifyCurrentSession();
        for (var row : rows) check(installments.insert(row) == 1, "自动生成采购分期失败");
        design.saveRows(current().resource, order.getId(), "installments",
                rows.stream().map(row -> new OrderInstallmentAddDTO()).toList(), Collections.nCopies(rows.size(), null),
                rows.stream().map(OrderInstallmentEntity::getId).toList(), creating);
        record(order, save ? "保存生成采购分期" : "审核生成采购分期", rows.size());
    }

    /** 审计只记动作和行数，采购和财务全链路提交成功后才投递，禁止记录付款金额、账号和客户信息。 */
    private void record(TradeOrderEntity order, String action, int count) {
        var via = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var changes = List.of(AuditFieldChange.builder().field("paymentRows").label("影响行数")
                .after(Integer.toString(count)).build());
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), order.getId(),
                DataChangeLogBusinessTypeEnum.TRADE_ORDER_VALUE, DataChangeLogActionEnum.UPDATE.getValue(), via.getValue(),
                null, action, null, null, null, null, action, changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                publisher.publish(event);
            }
        });
    }
}
