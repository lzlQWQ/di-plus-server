package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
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
            generate(supply, kind, SupplyKind.Receipt, Map.of(
                    "bizDate", source.bizDate.toString(), "sourceId", source.id.toString(),
                    "purchaseId", source.purchaseId.toString(), "quantity", source.quantity.toPlainString(),
                    "batch", source.batch, "warehouseId", warehouse.toString()),
                    automation.get(DeliveryPolicies.RECEIPT_APPROVE), false);
        } else if (kind.quality() && InspectionSource.receipt(source.sourceType)
                && automation.get(DeliveryPolicies.INBOUND)) {
            // 仅针对送货转收货。前检、复检、直收和全数不合格不得产生入库额度。
            var good = source.quantity.subtract(source.rejected == null ? BigDecimal.ZERO : source.rejected);
            if (good.signum() <= 0 || !supply.verifyDeliveredReceipt(source)) return;
            visible(kind, "number", "bizDate", "sourceId", "quantity", "rejected", "warehouseId");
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
                && Objects.equals(child.sourceId, source.id) && Objects.equals(child.purchaseId, source.purchaseId)
                && Objects.equals(child.materialId, source.materialId) && Objects.equals(child.batch, source.batch)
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
