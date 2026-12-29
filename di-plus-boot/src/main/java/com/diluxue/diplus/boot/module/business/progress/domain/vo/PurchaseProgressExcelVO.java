package com.diluxue.diplus.boot.module.business.progress.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/**
 * 进度导出排除技术键和事件日志，值来自权限裁剪后的同一行投影。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "purchaseProgress", purpose = FieldResource.Purpose.EXPORT)
public class PurchaseProgressExcelVO {
    /** 面辅类型。 */
    @ExcelProperty("面辅类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "accessoryFlag")
    private String accessoryFlag;

    /** 采购单号。 */
    @ExcelProperty("采购单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderNo")
    private String orderNo;

    /** 采购状态。 */
    @ExcelProperty("采购状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    private String status;

    /** 开单日期。 */
    @ExcelProperty("开单日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderDate")
    private String orderDate;

    /** 供应商。 */
    @ExcelProperty("供应商")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierName")
    private String supplierName;

    /** 物料编码。 */
    @ExcelProperty("物料编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemCode")
    private String itemCode;

    /** 物料名称。 */
    @ExcelProperty("物料名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemName")
    private String itemName;

    /** 规格。 */
    @ExcelProperty("规格")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "spec")
    private String spec;

    /** 颜色。 */
    @ExcelProperty("颜色")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "color")
    private String color;

    /** 单位。 */
    @ExcelProperty("单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "unitName")
    private String unitName;

    /** PO。 */
    @ExcelProperty("PO")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "po")
    private String po;

    /** 生产单号。 */
    @ExcelProperty("生产单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionNo")
    private String productionNo;

    /** 申购单号。 */
    @ExcelProperty("申购单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "requisitionNo")
    private String requisitionNo;

    /** 生产行分摊。 */
    @ExcelProperty("生产行分摊")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "shares")
    private String shares;

    /** 计划需求。 */
    @ExcelProperty("计划需求")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "plannedQty")
    private String plannedQty;

    /** 采购数量。 */
    @ExcelProperty("采购数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "quantity")
    private String quantity;

    /** 已送货。 */
    @ExcelProperty("已送货")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "deliveredQty")
    private String deliveredQty;

    /** 已收货。 */
    @ExcelProperty("已收货")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "receivedQty")
    private String receivedQty;

    /** 已检验。 */
    @ExcelProperty("已检验")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "inspectedQty")
    private String inspectedQty;

    /** 合格数。 */
    @ExcelProperty("合格数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "qualifiedQty")
    private String qualifiedQty;

    /** 不合格数。 */
    @ExcelProperty("不合格数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "rejectedQty")
    private String rejectedQty;

    /** 不良退货。 */
    @ExcelProperty("不良退货")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "rejectedReturnQty")
    private String rejectedReturnQty;

    /** 已入库。 */
    @ExcelProperty("已入库")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "stockInQty")
    private String stockInQty;

    /** 入库后退货。 */
    @ExcelProperty("入库后退货")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "returnedQty")
    private String returnedQty;

    /** 净入库。 */
    @ExcelProperty("净入库")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "netQty")
    private String netQty;

    /** 未收在途。 */
    @ExcelProperty("未收在途")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "transitQty")
    private String transitQty;

    /** 在途抵扣。 */
    @ExcelProperty("在途抵扣")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "reservedQty")
    private String reservedQty;

    /** 欠交数量。 */
    @ExcelProperty("欠交数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "pendingQty")
    private String pendingQty;

    /** 交货日期。 */
    @ExcelProperty("交货日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "dueDate")
    private String dueDate;

    /** 末次收货。 */
    @ExcelProperty("末次收货")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lastReceiptDate")
    private String lastReceiptDate;

    /** 交期差天数。 */
    @ExcelProperty("交期差天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "delayDays")
    private String delayDays;

    /** 已复核。 */
    @ExcelProperty("已复核")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "reviewed")
    private String reviewed;

    /** 复核人。 */
    @ExcelProperty("复核人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "reviewerName")
    private String reviewerName;

    /** 复核时间。 */
    @ExcelProperty("复核时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "reviewTime")
    private String reviewTime;

    /** 未交原因。 */
    @ExcelProperty("未交原因")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark1")
    private String remark1;

    /** 跟进措施。 */
    @ExcelProperty("跟进措施")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark2")
    private String remark2;

    /** 承诺交期说明。 */
    @ExcelProperty("承诺交期说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark3")
    private String remark3;

    /** 检验备注。 */
    @ExcelProperty("检验备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark4")
    private String remark4;

    /** 其他。 */
    @ExcelProperty("其他")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark5")
    private String remark5;
    /** 超时天数。 */
    @ExcelProperty("超时天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "replyOverDays")
    private String replyOverDays;

    /** 超时扣分。 */
    @ExcelProperty("超时扣分")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "replyPoints")
    private String replyPoints;

    /** 超时原因。 */
    @ExcelProperty("超时原因")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "replyReason")
    private String replyReason;

    /** 超时登记时间。 */
    @ExcelProperty("超时登记时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "replyRegisteredAt")
    private String replyRegisteredAt;

    /** 站内催复时间。 */
    @ExcelProperty("站内催复时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "replyRemindedAt")
    private String replyRemindedAt;
    /** 行结案时间。 */
    @ExcelProperty("行结案时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lineClosedAt")
    private String lineClosedAt;

    /** 行结案人。 */
    @ExcelProperty("行结案人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lineClosedBy")
    private String lineClosedBy;

    /** 行结案说明。 */
    @ExcelProperty("行结案说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lineCloseReason")
    private String lineCloseReason;



    /** 统一展示业务状态和时间，十进制数不经过浮点数。 */
    public static PurchaseProgressExcelVO from(PurchaseProgressVO row) {
        var out = new PurchaseProgressExcelVO();
        out.accessoryFlag = row.getAccessoryFlag() == null ? null : (row.getAccessoryFlag() ? "辅料" : "面料");
        out.orderNo = row.getOrderNo();
        out.status = row.getStatus() == null ? null : switch (row.getStatus()) {
            case "APPROVED" -> "已审核";
            case "FINANCED" -> "已财审";
            case "CLOSED" -> "已结案";
            default -> row.getStatus();
        };
        out.orderDate = row.getOrderDate() == null ? null : row.getOrderDate().toString().replace('T', ' ');
        out.supplierName = row.getSupplierName();
        out.itemCode = row.getItemCode();
        out.itemName = row.getItemName();
        out.spec = row.getSpec();
        out.color = row.getColor();
        out.unitName = row.getUnitName();
        out.po = row.getPo();
        out.productionNo = row.getProductionNo();
        out.requisitionNo = row.getRequisitionNo();
        out.shares = row.getShares();
        out.plannedQty = row.getPlannedQty();
        out.quantity = row.getQuantity();
        out.deliveredQty = row.getDeliveredQty();
        out.receivedQty = row.getReceivedQty();
        out.inspectedQty = row.getInspectedQty();
        out.qualifiedQty = row.getQualifiedQty();
        out.rejectedQty = row.getRejectedQty();
        out.rejectedReturnQty = row.getRejectedReturnQty();
        out.stockInQty = row.getStockInQty();
        out.returnedQty = row.getReturnedQty();
        out.netQty = row.getNetQty();
        out.transitQty = row.getTransitQty();
        out.reservedQty = row.getReservedQty();
        out.pendingQty = row.getPendingQty();
        out.dueDate = row.getDueDate() == null ? null : row.getDueDate().toString().replace('T', ' ');
        out.lastReceiptDate = row.getLastReceiptDate() == null ? null : row.getLastReceiptDate().toString().replace('T', ' ');
        out.delayDays = row.getDelayDays() == null ? null : row.getDelayDays().toString().replace('T', ' ');
        out.reviewed = row.getReviewed() == null ? null : (row.getReviewed() ? "已复核" : "未复核");
        out.reviewerName = row.getReviewerName();
        out.reviewTime = row.getReviewTime() == null ? null : row.getReviewTime().toString().replace('T', ' ');
        out.remark1 = row.getRemark1();
        out.remark2 = row.getRemark2();
        out.remark3 = row.getRemark3();
        out.remark4 = row.getRemark4();
        out.remark5 = row.getRemark5();
        out.replyOverDays = row.getReplyOverDays() == null ? null : row.getReplyOverDays().toString();
        out.replyPoints = row.getReplyPoints() == null ? null : row.getReplyPoints().toString();
        out.replyReason = row.getReplyReason() == null ? null : row.getReplyReason().toString();
        out.replyRegisteredAt = row.getReplyRegisteredAt() == null ? null : row.getReplyRegisteredAt().toString().replace('T', ' ');
        out.replyRemindedAt = row.getReplyRemindedAt() == null ? null : row.getReplyRemindedAt().toString().replace('T', ' ');
        out.lineClosedAt = row.getLineClosedAt() == null ? null : row.getLineClosedAt().toString().replace('T', ' ');
        out.lineClosedBy = row.getLineClosedBy() == null ? null : row.getLineClosedBy().toString();
        out.lineCloseReason = row.getLineCloseReason() == null ? null : row.getLineCloseReason().toString();
        return out;
    }
}
