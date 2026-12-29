package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.DeliveryBatchDTO;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Lazy;
import java.util.List;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums.ControlType;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums.SuperNumberType;
import com.diluxue.diplus.boot.module.business.material.control.domain.entity.MaterialOverageControlEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.check;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.require;

/** 在采购行与来源锁内衔接送货、收货、质检和库存。仅在原单事务内调用。 */
@Service
@RequiredArgsConstructor
public class DeliveryAutomationService {
    private final AutomationService automation;
    private final SupplyDao dao;
    private final FieldAccess fields;
    @Lazy
    @Resource
    private StockService stock;
    @Lazy
    @Resource
    private CooperationService cooperation;

    /** 根据原送货类型选择加工领料入口 -> 不允许跨面辅料切换类别。 */
    private static CooperationKind issueKind(SupplyKind kind) {
        // 调用方已校验仅允许两种送货入口。
        return kind == SupplyKind.FabricDelivery ? CooperationKind.fabricissue : CooperationKind.accessoryissue;
    }

    /** 复核签收目的地 -> 普通签收按公司配置转调拨，代工直送转加工领料 -> 均只生成待审草稿。 */
    void dispatch(SupplyKind kind, SupplyRecord row, SupplyRecord lot, DeliveryBatchDTO.Signature input) {
        // 两种发出业务共用实物批次，一次不能重复占用。
        if (input.processId() != null || input.processLineId() != null) {
            check(input.processId() != null && input.processLineId() != null
                    && input.targetWarehouseId() == null && input.targetBinId() == null, "代工直送请选择加工单和原料明细，不可同时调拨");
            // 通过送货独立发料权与目的单据新增、转单、仓库和来源行权限。
            require(SupplyService.allowed(kind.permission + "dispatch"));
            var target = issueKind(kind);
            RequestUtil.requireOpenRoute("POST /openapi/cooperation/" + target.name());
            // 工厂从有权的加工单实时取得，禁止另传加工厂覆盖。
            cooperation.require(CooperationKind.material, "query");
            require(cooperation.authorized(CooperationKind.material, "factoryId")
                    && cooperation.detail(CooperationKind.material, input.processId()).get("factoryId") != null);
            var draft = new CooperationUpdateDTO();
            draft.put("date", DateUtil.today().toString());
            draft.put("sourceId", input.processId().toString());
            draft.put("warehouseId", lot.warehouseId.toString());
            // 规格由真实入库批次带入，保存时加工服务核对原料行归属和可领量。
            var item = new CooperationUpdateDTO.Item();
            item.put("lineType", "OUTPUT");
            item.put("sourceLineId", input.processLineId().toString());
            item.put("materialId", lot.materialId.toString());
            if (lot.spec != null) {
                visible(SupplyKind.Inbound, "spec");
                item.put("spec", lot.spec);
            }
            item.put("stockId", lot.id.toString());
            item.put("quantity", lot.quantity.stripTrailingZeros().toPlainString());
            draft.setLines(List.of(item));
            row.signedIssueId = Long.valueOf(cooperation.save(target, draft, true));
        } else if (automation.get(DeliveryPolicies.SIGN_TRANSFER)) {
            // 调拨必须指向真实的另一仓及该仓库位，不能依赖占位参数。
            check(input.targetWarehouseId() != null && input.targetBinId() != null
                    && !input.targetWarehouseId().equals(lot.warehouseId), "签收联动调拨，请选择不同的调入仓和库位");
            RequestUtil.requireOpenRoute("POST /openapi/stock/transfer");
            var draft = new StockUpdateDTO();
            draft.put("date", DateUtil.today().toString());
            draft.put("warehouseId", lot.warehouseId.toString());
            draft.put("targetWarehouseId", input.targetWarehouseId().toString());
            // 服务端读取全部实际入库量，库存服务复核可用量和历史预占。
            var item = new StockUpdateDTO.Item();
            item.put("lotId", lot.id.toString());
            item.put("targetBinId", input.targetBinId().toString());
            item.put("quantity", lot.quantity.stripTrailingZeros().toPlainString());
            draft.setLines(List.of(item));
            row.signedTransferId = Long.valueOf(stock.save(StockKind.transfer, draft, true));
        } else {
            check(input.targetWarehouseId() == null && input.targetBinId() == null, "尚未启用签收自动调拨，请核对公司配置");
        }
        // 业务状态与下游主键在送货事务内一次持久化。
        row.signedLotId = lot.id;
    }

    /** 按保存的真实目标撤回 -> 只作废第零版草稿，已修改的目标必须由原业务独立处理。 */
    void withdraw(SupplyKind kind, SupplyRecord row) {
        // 拒绝缺少原批次或同时挂有两种目标的异常签收，避免只处理一份目标即清除关联。
        check(row.signedLotId != null && (row.signedIssueId == null || row.signedTransferId == null),
                "签收关联异常，请核对原入库批次和下游单据");
        if (row.signedIssueId != null) {
            // 直送撤销同样要求发料授权，不能靠撤签操作删除无权目标。
            require(SupplyService.allowed(kind.permission + "dispatch"));
            var target = issueKind(kind);
            RequestUtil.requireOpenRoute("POST /openapi/cooperation/" + target.name() + "/transitions/void");
            cooperation.require(target, "query");
            // 下游已自行作废无需再次操作，其他版本变更一律由目标服务拒绝。
            if (!"VOID".equals(cooperation.detail(target, row.signedIssueId).get("status"))) {
                cooperation.transition(target, "void", new CooperationUpdateDTO.Transition(row.signedIssueId, 0));
            }
            row.signedIssueId = null;
        } else if (row.signedTransferId != null) {
            // 按原关联撤销，不因当前开关关闭而遗留占用。
            RequestUtil.requireOpenRoute("POST /openapi/stock/transfer/transitions/void");
            stock.require(StockKind.transfer, "query");
            if (!"VOID".equals(stock.detail(StockKind.transfer, row.signedTransferId).get("status"))) {
                stock.transition(StockKind.transfer, "void", new StockUpdateDTO.Transition(row.signedTransferId, 0));
            }
            row.signedTransferId = null;
        }
        row.signedLotId = null;
    }

    /** 检查公司开关 -> 关闭时不读取规则或改变原业务授权条件。 */
    boolean overageEnabled() {
        return automation.get(DeliveryPolicies.OVERAGE);
    }

    /** 采购单已锁 -> 匹配入库规则 -> 按组分摊固定值和封顶量，返回含超量的采购行上限。 */
    BigDecimal limit(OrderLineEntity line, String lineResource) {
        var rule = dao.deliveryRule(line.getId());
        if (rule == null) return line.getQuantity();
        var mode = SuperNumberType.fromValue(rule.getSuperNumberType());
        var control = ControlType.fromValue(rule.getControlType());
        check(mode != null && control != null, "请核对已审核的入库超数规则");
        if (control == ControlType.ORDER_QTY) require(fields.canView(lineResource, "orderQty"));
        // 只读同色、同单位的内部总量，不返回其他行的数量或规则内容。
        var group = mode == SuperNumberType.BY_DETAIL_QTY ? line.getQuantity()
                : dao.deliveryGroupQuantity(line.getId(), mode == SuperNumberType.BY_CATEGORY_TOTAL);
        return line.getQuantity().add(allowance(rule, line.getQuantity(), group));
    }

    /** 订单数量仅用于选择阶梯。两类百分比均按本行采购数计算，固定值与上限按采购数量占比分配。 */
    static BigDecimal allowance(MaterialOverageControlEntity rule, BigDecimal purchased, BigDecimal group) {
        check(purchased.signum() > 0 && group != null && group.compareTo(purchased) >= 0, "采购行超数分摊基数不正确");
        // 旧入库按四位小数计算比例，合计额度分摊向下取整以免多行累积超出上限。
        var extra = ControlType.fromValue(rule.getControlType()).usesOverQty()
                ? portion(rule.getOverQty(), purchased, group)
                : purchased.multiply(rule.getOverRate()).movePointLeft(2).setScale(4, RoundingMode.HALF_UP);
        check(extra.signum() >= 0, "入库超数规则异常");
        return rule.getOverLimit() == null ? extra : extra.min(portion(rule.getOverLimit(), purchased, group));
    }

    /** 保留采购收货可承载的十位小数，避免分摊后净增额度。 */
    private static BigDecimal portion(BigDecimal amount, BigDecimal purchased, BigDecimal group) {
        return amount.multiply(purchased).divide(group, 10, RoundingMode.DOWN);
    }

    /** 来源审核成功后 -> 仅在当前事务调用原写入入口 -> 任一步失败向上抛出，连同来源和事件回滚。 */
    void afterApproval(SupplyKind kind, SupplyRecord source, SupplyService supply) {
        if (kind.delivery() && automation.get(DeliveryPolicies.RECEIPT)) {
            // 送货审核先生成收货，不能未经质检直接增加库存。
            visible(kind, "number", "bizDate", "quantity", "purchaseId", "materialId", "batch");
            var warehouse = automation.get(DeliveryPolicies.WAREHOUSE);
            check(warehouse != null, "请先设置送货转收货仓库");
            var values = new LinkedHashMap<>(Map.of(
                    "bizDate", source.bizDate.toString(), "sourceId", source.id.toString(),
                    "purchaseId", source.purchaseId.toString(), "quantity", source.quantity.toPlainString(),
                    "batch", source.batch, "warehouseId", warehouse.toString()));
            // 只对已绑定的送货行传递实际用料，收货新增权限和配码分摊由目标入口再次校验。
            if (source.bomId != null) {
                visible(kind, "demand");
                check(source.orderId != null && source.styleLineId != null, "请复核送货单的订单用料");
                values.put("demand", DeliveryClaims.demandKey(source));
            }
            generate(supply, kind, SupplyKind.Receipt, values,
                    automation.get(DeliveryPolicies.RECEIPT_APPROVE), false);
        } else if (kind.quality() && InspectionSource.receipt(source.sourceType)
                && automation.get(DeliveryPolicies.INBOUND)) {
            // 仅针对送货转收货。前检、复检、直收和全数不合格不得产生入库额度。
            var good = source.quantity.subtract(source.rejected == null ? BigDecimal.ZERO : source.rejected);
            if (good.signum() <= 0 || !supply.verifyDeliveredReceipt(source)) return;
            // 质检带入的采购、物料和批次同时构成入库来源，草稿也要先逐项确认可见。
            visible(kind, "number", "bizDate", "sourceId", "quantity", "rejected", "warehouseId",
                    "purchaseId", "materialId", "batch");
            if (kind.inspection()) visible(kind, "sourceType", "accepted");
            var bin = automation.get(DeliveryPolicies.BIN);
            check(bin != null, "请先设置送货入库库位");
            generate(supply, kind, SupplyKind.Inbound, Map.of(
                    "bizDate", source.bizDate.toString(), "sourceId", source.id.toString(),
                    "quantity", good.toPlainString(), "binId", bin.toString()),
                    automation.get(DeliveryPolicies.INBOUND_APPROVE), automation.get(DeliveryPolicies.INBOUND_POST));
        }
    }

    /** 每项带入字段均要求来源可见，目标字段随后由统一写入入口逐项核验。 */
    private void visible(SupplyKind kind, String... keys) {
        for (var key : keys) require(fields.canView(kind.resource, key));
    }

    /**
     * 核对采购头行及供应商 -> 核对物料和批次。生成及冲销统一以原始业务身份为准。
     * @param source 已加锁的上游单据
     * @param child 待验证的下游单据
     * @return 两张单据的采购批次是否相同且完整
     */
    static boolean samePurchaseBatch(SupplyRecord source, SupplyRecord child) {
        // 送货单没有仓库，质检与入库的仓库继承由调用入口另行检查。
        return source.purchaseOrderId != null && source.purchaseOrderId.equals(child.purchaseOrderId)
                && source.purchaseId != null && source.purchaseId.equals(child.purchaseId)
                && source.materialId != null && source.materialId.equals(child.materialId)
                && source.partyId != null && source.partyId.equals(child.partyId)
                && source.batch != null && !source.batch.isBlank() && source.batch.equals(child.batch);
    }

    /** 只有自动生成的原值、原状态链可随来源冲销。人工编辑即使改回相同内容也会出现额外版本。 */
    static boolean unchanged(SupplyRecord source, SupplyRecord child, SupplyKind target) {
        var quantity = target == SupplyKind.Receipt ? source.quantity
                : source.quantity.subtract(source.rejected == null ? BigDecimal.ZERO : source.rejected);
        int expectedVersion = switch (child.status) {
            case "DRAFT" -> 0;
            case "APPROVED" -> 1;
            case "POSTED" -> target.posting ? 2 : -1;
            default -> -1;
        };
        return expectedVersion >= 0 && Objects.equals(child.version, expectedVersion)
                && Objects.equals(child.sourceId, source.id) && samePurchaseBatch(source, child)
                && Objects.equals(child.bizDate, source.bizDate) && child.quantity.compareTo(quantity) == 0
                && (target == SupplyKind.Receipt || Objects.equals(child.warehouseId, source.warehouseId));
    }

    /** 开放应用须逐步具备目标白名单。新单版本从 0 开始，审核后仅允许版本 1 过账。 */
    private void generate(SupplyService supply, SupplyKind source, SupplyKind target, Map<String, String> values,
                          boolean approve, boolean post) {
        check(!post || approve, "请先开启入库自动审核");
        String route = "POST /openapi/supply/" + target.name();
        RequestUtil.requireOpenRoute(route);
        var id = Long.valueOf(supply.createFromDelivery(source, target, new SupplyService.Command(null, null, values, null)));
        if (approve) {
            RequestUtil.requireOpenRoute(route + "/transitions/approve");
            supply.execute(target, "approve", new SupplyService.Command(id, 0, null, null));
        }
        if (post) {
            RequestUtil.requireOpenRoute(route + "/transitions/post");
            supply.execute(target, "post", new SupplyService.Command(id, 1, null, null));
        }
    }
}
