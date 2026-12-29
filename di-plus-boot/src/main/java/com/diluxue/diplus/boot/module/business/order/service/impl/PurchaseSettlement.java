package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.boot.module.business.order.service.OrderRules;
import com.diluxue.diplus.boot.module.business.order.dao.OrderExpenseDao;
import com.diluxue.diplus.boot.module.business.order.dao.OrderInstallmentDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.*;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.domain.vo.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 采购单内部组件。仅在校验单头范围后读取，写入必须先成功锁定单头版本。 */
@Component
@RequiredArgsConstructor
class PurchaseSettlement {
    private final OrderInstallmentDao installments;
    private final OrderExpenseDao expenses;
    private final FieldAccess fields;

    void detail(TradeOrderVO row) {
        if (fields.canView("fabricPurchase", "installments"))
            row.setInstallments(BeanUtil.copyList(loadInstallments(row.getId()), OrderInstallmentVO.class));
        if (fields.canView("fabricPurchase", "expenses"))
            row.setExpenses(BeanUtil.copyList(loadExpenses(row.getId()), OrderExpenseVO.class));
    }

    void create(TradeOrderEntity row, TradeOrderAddDTO input, boolean rejectSettlement) {
        row.setInstallments(null);
        row.setExpenses(null);
        if (input.getInstallments() != null && !input.getInstallments().isEmpty()) {
            check(!rejectSettlement, "仅采购单可填写分期付款");
            fields.requireEdit("fabricPurchaseCreate", "installments");
            row.setInstallments(input.getInstallments().stream().map(this::newInstallment).toList());
        }
        if (input.getExpenses() != null && !input.getExpenses().isEmpty()) {
            check(!rejectSettlement, "仅采购单可填写其他费用");
            fields.requireEdit("fabricPurchaseCreate", "expenses");
            row.setExpenses(input.getExpenses().stream().map(this::newExpense).toList());
        }
    }

    void update(TradeOrderEntity row, TradeOrderEntity old, TradeOrderUpdateDTO input, boolean rejectSettlement) {
        row.setInstallments(null);
        row.setExpenses(null);
        if (fields.submitted(input, "installments") && fields.canEdit("fabricPurchase", "installments")) {
            var submitted = input.getInstallments();
            check(submitted != null, "分期付款应提交列表");
            check(!rejectSettlement || submitted.isEmpty(), "仅采购单可填写分期付款");
            if (!rejectSettlement) {
                old.setInstallments(loadInstallments(old.getId()));
                row.setInstallments(merge(submitted, old.getInstallments(), OrderInstallmentEntity::getId,
                        OrderInstallmentUpdateDTO::getId, v -> newInstallment(BeanUtil.copy(v, OrderInstallmentAddDTO.class)),
                        OrderInstallmentEntity.class, OrderInstallmentUpdateDTO.class, () -> {
                            fields.requireEdit("fabricPurchaseInstallment", "percentage");
                            fields.requireEdit("fabricPurchaseInstallment", "amount");
                        }));
            }
        }
        if (fields.submitted(input, "expenses") && fields.canEdit("fabricPurchase", "expenses")) {
            var submitted = input.getExpenses();
            check(submitted != null, "其他费用应提交列表");
            check(!rejectSettlement || submitted.isEmpty(), "仅采购单可填写其他费用");
            if (!rejectSettlement) {
                old.setExpenses(loadExpenses(old.getId()));
                row.setExpenses(merge(submitted, old.getExpenses(), OrderExpenseEntity::getId,
                        OrderExpenseUpdateDTO::getId, v -> newExpense(BeanUtil.copy(v, OrderExpenseAddDTO.class)),
                        OrderExpenseEntity.class, OrderExpenseUpdateDTO.class,
                        () -> fields.requireEdit("fabricPurchaseExpense", "quantity")));
            }
        }
    }

    /** 未提交不改，清空或省略已有行需要子表修改权。有 ID 必须来自本单且只能出现一次，无 ID 复核新增权。 */
    private <E, D> List<E> merge(List<D> submitted, List<E> existing, Function<E, Long> key,
                                 Function<D, Long> inputKey, Function<D, E> create, Class<E> entity, Class<D> dto, Runnable authorizeRemoval) {
        var remaining = existing.stream().collect(Collectors.toMap(key, Function.identity()));
        var rows = new ArrayList<E>();
        for (var patch : submitted) {
            Long id = inputKey.apply(patch);
            if (id == null) {
                rows.add(create.apply(patch));
                continue;
            }
            var prior = remaining.remove(id);
            check(prior != null, "付款或费用明细重复或不属于此单据");
            var merged = fields.merge(BeanUtil.copy(prior, dto), patch);
            var copy = BeanUtil.copy(prior, entity);
            BeanUtil.copyProperties(merged, copy);
            rows.add(copy);
        }
        if (!remaining.isEmpty()) authorizeRemoval.run();
        return rows;
    }

    void validate(TradeOrderEntity row, TradeOrderEntity old) {
        // 只改物料行也必须校验原分期计划，但不可借此覆写未提交或无权编辑的分期。
        if (old != null && row.getInstallments() == null
                && (old.getTotalAmount() == null || row.getTotalAmount().compareTo(old.getTotalAmount()) < 0)) {
            OrderRules.checkInstallments(loadInstallments(old.getId()), row.getTotalAmount());
        }
        if ("单期".equals(row.getPaymentStages())) {
            var plan = row.getInstallments();
            if (plan == null && old != null) plan = loadInstallments(old.getId());
            check(plan == null || plan.size() <= 1, "单期付款只能保留一期，请先调整付款计划");
        }
        OrderRules.checkInstallments(row.getInstallments(), row.getTotalAmount());
        OrderRules.checkExpenses(row.getExpenses());
    }

    void save(TradeOrderEntity row, TradeOrderEntity old) {
        if (row.getInstallments() != null)
            saveInstallments(row.getId(), row.getInstallments(), old == null ? List.of() : old.getInstallments());
        if (row.getExpenses() != null)
            saveExpenses(row.getId(), row.getExpenses(), old == null ? List.of() : old.getExpenses());
    }

    void delete(Long id) {
        installments.delete(Wrappers.lambdaQuery(OrderInstallmentEntity.class).eq(OrderInstallmentEntity::getOrderId, id));
        expenses.delete(Wrappers.lambdaQuery(OrderExpenseEntity.class).eq(OrderExpenseEntity::getOrderId, id));
    }

    /** 执行流程：核实已保存分期 -> 避免改价导致付款依据与已签分期金额不一致。 */
    void guardPrice(Long id) {
        // 业务明细随锁定的原单范围，不暴露分期金额。
        check(!installments.exists(Wrappers.lambdaQuery(OrderInstallmentEntity.class)
                .eq(OrderInstallmentEntity::getOrderId, id)), "存在付款分期，请先撤审并核对分期金额");
    }

    private List<OrderInstallmentEntity> loadInstallments(Long id) {
        return installments.selectList(Wrappers.lambdaQuery(OrderInstallmentEntity.class)
                .eq(OrderInstallmentEntity::getOrderId, id).orderByAsc(OrderInstallmentEntity::getPositionNo));
    }

    private OrderInstallmentEntity newInstallment(OrderInstallmentAddDTO input) {
        var row = BeanUtil.copy(input, OrderInstallmentEntity.class);
        if (!fields.canEdit("fabricPurchaseInstallmentCreate", "period")) row.setPeriod(null);
        if (!fields.canEdit("fabricPurchaseInstallmentCreate", "percentage")) row.setPercentage(null);
        if (!fields.canEdit("fabricPurchaseInstallmentCreate", "payDate")) row.setPayDate(null);
        if (!fields.canEdit("fabricPurchaseInstallmentCreate", "amount")) row.setAmount(null);
        if (!fields.canEdit("fabricPurchaseInstallmentCreate", "remark")) row.setRemark(null);
        return row;
    }

    private void saveInstallments(Long id, List<OrderInstallmentEntity> rows, List<OrderInstallmentEntity> existing) {
        var previous = existing.stream().collect(Collectors.toMap(OrderInstallmentEntity::getId, Function.identity()));
        for (var row : rows) {
            row.setOrderId(id);
            if (row.getId() == null) {
                check(installments.insert(row) == 1, "新增分期付款失败");
            } else if (!row.equals(previous.remove(row.getId()))) {
                row.setUpdateBy(null);
                row.setUpdateTime(null);
                check(installments.update(row, Wrappers.lambdaUpdate(OrderInstallmentEntity.class)
                        .eq(OrderInstallmentEntity::getOrderId, id).eq(OrderInstallmentEntity::getId, row.getId())) == 1, "分期付款已变更");
            }
        }
        if (!previous.isEmpty()) {
            check(installments.delete(Wrappers.lambdaQuery(OrderInstallmentEntity.class)
                    .eq(OrderInstallmentEntity::getOrderId, id).in(OrderInstallmentEntity::getId, previous.keySet())) == previous.size(),
                    "分期付款已变更，请刷新");
        }
    }

    private List<OrderExpenseEntity> loadExpenses(Long id) {
        return expenses.selectList(Wrappers.lambdaQuery(OrderExpenseEntity.class)
                .eq(OrderExpenseEntity::getOrderId, id).orderByAsc(OrderExpenseEntity::getPositionNo));
    }

    private OrderExpenseEntity newExpense(OrderExpenseAddDTO input) {
        var row = BeanUtil.copy(input, OrderExpenseEntity.class);
        fields.requireEdit("fabricPurchaseExpenseCreate", "name");
        fields.requireEdit("fabricPurchaseExpenseCreate", "quantity");
        fields.requireEdit("fabricPurchaseExpenseCreate", "price");
        if (!fields.canEdit("fabricPurchaseExpenseCreate", "remark")) row.setRemark(null);
        return row;
    }

    private void saveExpenses(Long id, List<OrderExpenseEntity> rows, List<OrderExpenseEntity> existing) {
        var previous = existing.stream().collect(Collectors.toMap(OrderExpenseEntity::getId, Function.identity()));
        for (var row : rows) {
            row.setOrderId(id);
            if (row.getId() == null) {
                check(expenses.insert(row) == 1, "新增其他费用失败");
            } else if (!row.equals(previous.remove(row.getId()))) {
                row.setUpdateBy(null);
                row.setUpdateTime(null);
                check(expenses.update(row, Wrappers.lambdaUpdate(OrderExpenseEntity.class)
                        .eq(OrderExpenseEntity::getOrderId, id).eq(OrderExpenseEntity::getId, row.getId())) == 1, "其他费用已变更");
            }
        }
        if (!previous.isEmpty()) {
            check(expenses.delete(Wrappers.lambdaQuery(OrderExpenseEntity.class)
                    .eq(OrderExpenseEntity::getOrderId, id).in(OrderExpenseEntity::getId, previous.keySet())) == previous.size(),
                    "其他费用已变更，请刷新");
        }
    }
}
