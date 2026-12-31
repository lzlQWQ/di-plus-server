package com.diluxue.diplus.boot.module.business.order.service;

import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.*;
import com.diluxue.diplus.boot.module.business.order.domain.vo.*;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.service.*;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.*;
import java.util.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 采购与生产订单的独立流转和计价规则。 */
public final class OrderRules {
    private OrderRules() {}

    /** 仅接受服务端控制器固定的操作，禁止把前端文字写入审计摘要。 */
    public static String operation(String action) {
        return switch (action) {
            case "submit" -> "提交";
            case "withdraw" -> "撤回提交";
            case "recheck" -> "复审";
            case "unrecheck" -> "撤销复审";
            case "factoryFinance" -> "工厂财审";
            case "unfactoryFinance" -> "撤销工厂财审";
            case "approve" -> "审核";
            case "retryApproval" -> "重试审批审核";
            case "finance" -> "财审";
            case "unfinance" -> "反财审";
            case "unapprove" -> "反审核";
            case "reject" -> "拒绝";
            case "cancel" -> "作废";
            case "restore" -> "恢复";
            case "close" -> "结案";
            case "reopen" -> "反结案";
            default -> throw new IllegalArgumentException("未知单据操作");
        };
    }

    public static String next(String status, String action) {
        return switch (status + "/" + action) {
            case "DRAFT/approve", "FINANCED/unfinance" -> "APPROVED";
            case "APPROVED/finance", "CLOSED/reopen" -> "FINANCED";
            case "APPROVED/unapprove", "APPROVED/reject", "CANCELLED/restore", "DRAFT/reject" -> "DRAFT";
            case "FINANCED/close" -> "CLOSED";
            case "DRAFT/cancel" -> "CANCELLED";
            default -> throw new BusinessException(UserErrorCode.PARAM_ERROR, "当前状态不允许此操作，请刷新");
        };
    }

    /**
     * 申购审核生效后即可结案。闭环操作按原状态校验 -> 仅结案与反结案例外 -> 其余复用普通单据流转。
     *
     * @param kind 当前控制器对应的单据类型
     * @param status 已保存的原始状态
     * @param action 入口绑定的动作
     * @return 合法的目标状态，申购审核后可直接结案或经财审再结案
     */
    public static String next(OrderKind kind, String status, String action) {
        // 仅采购允许复审和工厂财审。两项签批分别保留时间并共同约束最终财审。
        if (kind == OrderKind.FABRIC_PURCHASE || kind == OrderKind.ACCESSORY_PURCHASE) {
            return switch (status + "/" + action) {
                case "DRAFT/submit" -> "SUBMITTED";
                case "SUBMITTED/withdraw", "SUBMITTED/reject" -> "DRAFT";
                case "SUBMITTED/approve", "APPROVED/recheck", "APPROVED/unrecheck",
                        "APPROVED/factoryFinance", "APPROVED/unfactoryFinance" -> "APPROVED";
                default -> next(status, action);
            };
        }
        // 未审核的申购不能直接结案，已结案反结案回到可继续采购的已审核状态。
        if (kind.requisition()) {
            if ("DRAFT".equals(status) && "submit".equals(action)) return "SUBMITTED";
            if ("SUBMITTED".equals(status) && Set.of("withdraw", "reject").contains(action)) return "DRAFT";
            if ("SUBMITTED".equals(status) && "approve".equals(action)) return "APPROVED";
            if ("APPROVED".equals(status) && "close".equals(action)) return "CLOSED";
            if ("CLOSED".equals(status) && "reopen".equals(action)) return "APPROVED";
        }
        // 保留生产与采购原有的前置状态限制。
        return next(status, action);
    }

    /**
     * 按入口检查申购类型 -> 剔除采购结算和生产专用项 -> 按类型逐行复核来源键。
     *
     * @param kind 实际入口
     * @param row 合并后的单头
     * @param lines 完整的申购明细，订单申购需有精确到 BOM 和生产行的来源
     */
    public static void checkRequest(OrderKind kind, TradeOrderEntity row, List<OrderLineEntity> lines) {
        check(kind.requisition() || lines.stream().noneMatch(line -> line.getSuggestedSupplierId() != null),
                "仅申购单允许录入行建议供应商");
        // 采购和生产订单不能伪装为补料绕过用量上限。
        if (!kind.requisition()) {
            check(row.getRequestType() == null, "非申购单不能指定申购类型");
            return;
        }
        // 申购支持收货、经办、币种与预估税率，合同及支付在转采购时录入。
        check(row.getOrderType() == null && row.getPayType() == null && row.getPaymentStages() == null
                && row.getSupplierAddressId() == null && row.getBankAccountId() == null
                && row.getActualTaxRate() == null && row.getInvoiceType() == null
                && row.getPayPeriod() == null && row.getPayDate() == null && row.getOnlineOrderNo() == null
                && row.getTerms() == null && row.getTermsTw() == null && row.getTermsEn() == null
                && row.getNotice() == null && row.getCovenantId() == null
                && row.getBrandId() == null && row.getStandardId() == null && row.getCustomerStyle() == null
                && (row.getInstallments() == null || row.getInstallments().isEmpty())
                && (row.getExpenses() == null || row.getExpenses().isEmpty()), "申购单不能填写采购结算或生产专用字段");
        // 额外补料可追溯生产单，独立申购只保留外部单号文字，均不占用订单用量。
        switch (Objects.toString(row.getRequestType(), "")) {
            case "ORDER" -> check(lines.stream().allMatch(line -> line.getSourceOrderId() != null
                    && line.getSourceOrderVersion() != null && line.getSourceBomId() != null
                    && line.getSourceLineIds() != null && !line.getSourceLineIds().isEmpty()),
                    "订单申购每行需选择已审核生产订单的用料和明细");
            case "INDEPENDENT" -> check(lines.stream().noneMatch(line -> line.getSourceOrderId() != null),
                    "独立申购不能绑定生产订单，请先解除来源或改为订单申购");
            case "SUPPLEMENT" -> { /* 来源可选，已关联部分仍由生产单服务复核。 */ }
            default -> check(false, "请选择订单申购、补料申购或独立申购");
        }
    }

    /** 两类采购共享扩展，生产订单独立；控制器类型决定接受哪些业务字段。 */
    public static void checkColumns(TradeOrderEntity row, List<OrderLineEntity> lines, boolean production) {
        if (production) {
            check(row.getPaymentStages() == null
                    && row.getOnlineOrderNo() == null
                    && row.getPurchaseSeason() == null
                    && row.getPurchaseWave() == null
                    && row.getNotice() == null && row.getCutDate() == null && row.getActualTaxRate() == null
                    && (row.getInstallments() == null || row.getInstallments().isEmpty())
                    && (row.getExpenses() == null || row.getExpenses().isEmpty())
                    && row.getDeliveryType() == null
                    && row.getInvoiceType() == null
                    && row.getPayDate() == null
                    && row.getPayPeriod() == null
                    && row.getTakeMan() == null
                    && row.getTakePhone() == null
                    && row.getTakeAddress() == null
                    && row.getShipPlace() == null
                    && row.getDestination() == null
                    && row.getTermsTw() == null
                    && row.getTermsEn() == null,
                    "生产订单不能填写采购专用字段");
        }
        else {
            check(row.getPaymentStages() == null || "单期".equals(row.getPaymentStages())
                    || "多期".equals(row.getPaymentStages()), "付款期数需为单期或多期");
            check(row.getOrderClass() == null
                    && row.getPlannedOfflineDate() == null
                    && row.getSizeUnit() == null
                    && row.getPeriodName() == null
                    && row.getExFactoryDate() == null
                    && row.getShipDate() == null
                    && row.getExtendedDate() == null
                    && row.getCycleDays() == null
                    && row.getDifficulty() == null
                    && row.getPriority() == null
                    && row.getWave() == null
                    && row.getSalesmanId() == null
                    && row.getMerchandiserId() == null
                    && row.getSeason() == null
                    && row.getYearName() == null
                    && row.getProductionRemark() == null
                    && row.getPackingRemark() == null,
                    "采购单不能填写生产专用字段");
        }
        for (var line : lines) {
            check(line.getPo() == null || line.getPo().length() <= (production ? 120 : 500),
                    production ? "生产 PO 不能超过 120 字" : "采购 PO 组合不能超过 500 字");
            if (production) {
                check(line.getOrderColorCode() == null
                        && line.getOrderColor() == null
                        && line.getOrderSize() == null
                        && line.getOrderQty() == null
                        && line.getSingleQty() == null
                        && line.getPlannedQty() == null
                        && line.getUsageUnit() == null
                        && line.getLineSeason() == null
                        && line.getLineWave() == null
                        && line.getSupplierColor() == null
                        && line.getPurpose() == null
                        && line.getMinQty() == null
                        && line.getPriceType() == null
                        && line.getMateSource() == null
                        && line.getSourceOrderId() == null
                        && line.getSourceOrderVersion() == null && line.getSourceBomId() == null
                        && line.getSourceLineIds() == null
                        && line.getSupplierColorCode() == null
                        && line.getSupplierItemCode() == null
                        && line.getBatchNo() == null
                        && line.getWeight() == null
                        && line.getWidth() == null
                        && line.getLossRate() == null
                        && line.getOverRate() == null
                        && line.getSupplierUnit() == null
                        && line.getUnitRate() == null
                        && line.getSupplierQty() == null
                        && line.getSupplierPrice() == null
                        && line.getPlannedDueDate() == null
                        && line.getPart() == null
                        && line.getPaperWeight() == null
                        && line.getTareWeight() == null
                        && line.getRollWeight() == null
                        && line.getMetersPerKg() == null
                        && line.getNetPrice() == null
                        && line.getProductionNo() == null
                        && line.getStyleCode() == null,
                        "生产订单不能填写采购专用字段");
            }
            else {
                check(line.getCustomerColorCode() == null
                        && line.getCustomerColor() == null
                        && line.getColorNameEn() == null
                        && line.getSkuId() == null && line.getSkuVersion() == null && line.getSkuBarcode() == null
                        && line.getCountryName() == null
                        && line.getLoadPort() == null
                        && line.getArrivalPort() == null
                        && line.getTransportName() == null
                        && line.getOriginalDueDate() == null
                        && line.getFactoryDueDate() == null
                        && line.getChannel() == null
                        && line.getMainMark() == null
                        && line.getSideMark() == null
                        && line.getCostPrice() == null
                        && line.getProcessingPrice() == null
                        && line.getCustomsPrice() == null
                        && line.getRatio() == null
                        && line.getRatioQty() == null,
                        "采购单不能填写生产专用字段");
            }
        }
    }

    /** 分期可按比例或金额录入。只填比例时按累计值计算差额，避免逐期舍入造成尾差。 */
    public static void checkInstallments(List<OrderInstallmentEntity> rows, BigDecimal total) {
        if (rows == null) return;
        check(rows.size() <= 100, "最多可录入 100 期");
        var percentage = BigDecimal.ZERO;
        var amount = BigDecimal.ZERO;
        var derived = BigDecimal.ZERO;
        var derivedPercentage = BigDecimal.ZERO;
        int position = 0;
        for (var row : rows) {
            row.setPositionNo(++position);
            var rate = row.getPercentage();
            var value = row.getAmount();
            check(rate != null || value != null, "每期请填写比例或金额");
            if (rate != null) {
                check(rate.signum() >= 0 && rate.scale() <= 8, "付款比例无效");
                percentage = percentage.add(rate);
                check(percentage.compareTo(BigDecimal.valueOf(100)) <= 0, "累计付款比例不能超过 100%");
            }
            if (value == null) {
                derivedPercentage = derivedPercentage.add(rate);
                var subtotal = total.multiply(derivedPercentage).movePointLeft(2).setScale(8, RoundingMode.HALF_UP);
                value = subtotal.subtract(derived);
                row.setAmount(value);
                derived = subtotal;
            }
            check(value.signum() >= 0 && value.scale() <= 8, "分期金额无效");
            amount = amount.add(value);
            check(amount.compareTo(total) <= 0, "分期金额合计超过采购金额，请先调整付款计划");
        }
    }

    /** 其他费用单独列示，金额由数量和单价计算，不重复计入货款。 */
    public static void checkExpenses(List<OrderExpenseEntity> rows) {
        if (rows == null) return;
        check(rows.size() <= 100, "最多可录入 100 项其他费用");
        int position = 0;
        for (var row : rows) {
            row.setPositionNo(++position);
            var count = row.getQuantity();
            var price = row.getPrice();
            check(row.getName() != null && !row.getName().isBlank(), "请填写费用名称");
            check(count != null && count.signum() > 0 && count.scale() <= 8
                    && count.precision() - count.scale() <= 12, "费用数量需为有效正数");
            check(price != null && price.signum() >= 0 && price.scale() <= 8
                    && price.precision() - price.scale() <= 12, "费用单价无效");
            row.setAmount(count.multiply(price).setScale(8, RoundingMode.HALF_UP));
        }
    }

    /** 按用量单位计量，不覆盖人工确认的实际采购量。 */
    public static BigDecimal plannedQuantity(BigDecimal orders, BigDecimal unit, BigDecimal lossRate) {
        if (orders == null || unit == null) return null;
        var loss = lossRate == null ? BigDecimal.ZERO : lossRate.movePointLeft(2);
        return orders.multiply(unit).multiply(BigDecimal.ONE.add(loss)).setScale(8, RoundingMode.HALF_UP);
    }

    public static void calculate(TradeOrderEntity row, List<OrderLineEntity> list, boolean production) {
        BigDecimal qty = BigDecimal.ZERO;
        BigDecimal amount = BigDecimal.ZERO;
        for (var l : list) {
            if (!production) {
                var planned = plannedQuantity(l.getOrderQty(), l.getSingleQty(), l.getLossRate());
                check(planned == null || planned.precision() - planned.scale() <= 12, "计划采购量过大");
                l.setPlannedQty(planned);
            }
            var count = l.getQuantity();
            check(count != null && count.signum() > 0 && count.scale() <= 8 && count.precision()-count.scale() <= 12, "数量需为有效正数");
            check(!production || count.stripTrailingZeros().scale() <= 0,"生产件数必须为整数");
            var price = l.getPrice();
            check(price == null || price.signum() >= 0 && price.scale() <= 8 && price.precision()-price.scale() <= 12,"单价无效");
            qty = qty.add(count);
            l.setAmount(price == null ? null : price.multiply(count).setScale(8,RoundingMode.HALF_UP));
            if (l.getAmount() != null) amount = amount.add(l.getAmount());
        }
        row.setTotalQty(qty);
        row.setTotalAmount(amount);
        var local = row.getExchangeRate() == null ? amount : amount.multiply(row.getExchangeRate()).setScale(8,RoundingMode.HALF_UP);
        check(local.precision()-local.scale() <= 26 && amount.precision()-amount.scale() <= 26,"金额过大");
        row.setLocalAmount(local);
    }
}
