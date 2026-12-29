package com.diluxue.diplus.boot.module.business.track.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import java.util.Objects;
import lombok.Data;

/**
 * 生产订单进度按单或按款色码行导出，不携带业务主键。
 * @author DiPlus
 * @since 2026/12/28
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "orderTrack", purpose = FieldResource.Purpose.EXPORT)
public class OrderTrackExcelVO {
    /** 生产单号。 */
    @ExcelProperty("生产单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String orderNo;

    /** 外部单号。 */
    @ExcelProperty("外部单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String externalNo;

    /** 生产订单状态。 */
    @ExcelProperty("生产订单状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String status;

    /** 开单日期。 */
    @ExcelProperty("开单日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String orderDate;

    /** 交货日期。 */
    @ExcelProperty("交货日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String dueDate;

    /** 指定加工厂。 */
    @ExcelProperty("指定加工厂")
    @FieldProperty(resource = "productionOrder", value = "factoryId")
    private String factoryName;

    /** 工厂交期。 */
    @ExcelProperty("工厂交期")
    @FieldProperty(resource = "productionOrderLine", value = "factoryDueDate")
    private String factoryDueDate;

    /** 指定的跟踪节点，未指定时取当前节点。 */
    @ExcelProperty("跟踪节点")
    @FieldProperty(resource = "productionOrderMilestone", value = "nodeName")
    private String nodeName;

    /** 节点计划日期。 */
    @ExcelProperty("节点计划日期")
    @FieldProperty(resource = "productionOrderMilestone", value = "plannedDate")
    private String plannedDate;

    /** 节点完成日期。 */
    @ExcelProperty("节点完成日期")
    @FieldProperty(resource = "productionOrderMilestone", value = "actualDate")
    private String actualDate;

    /** 节点进度。 */
    @ExcelProperty("节点进度")
    @FieldProperty(resource = "productionOrderMilestone", value = "actualDate")
    private String nodeState;

    /** 节点跟单备注。 */
    @ExcelProperty("节点跟单备注")
    @FieldProperty(resource = "productionOrderMilestone", value = "remark")
    private String nodeRemark;

    /** 款号。 */
    @ExcelProperty("款号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String itemCode;

    /** 款名。 */
    @ExcelProperty("款名")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String itemName;

    /** PO。 */
    @ExcelProperty("PO")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String po;

    /** 颜色。 */
    @ExcelProperty("颜色")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String color;

    /** 尺码。 */
    @ExcelProperty("尺码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String size;

    /** 订单数量。 */
    @ExcelProperty("订单数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String quantity;

    /** 下达数量。 */
    @ExcelProperty("下达数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String issuedQty;

    /** 已经审核的排产数量。 */
    @ExcelProperty("已审排产量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String scheduledQty;

    /** 末次有效排产的工作日。 */
    @ExcelProperty("末次排产日")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String lastScheduledDate;

    /** 报工合格数。 */
    @ExcelProperty("报工合格数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String reportedQty;

    /** 外协净收数量。 */
    @ExcelProperty("外协净收数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String outsourcedQty;

    /** 成品净入库。 */
    @ExcelProperty("成品净入库")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String stockInQty;

    /** 待完工数量。 */
    @ExcelProperty("待完工数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String pendingQty;

    /** 完工率（%）。 */
    @ExcelProperty("完工率（%）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String completionRate;

    /** 已完工。 */
    @ExcelProperty("已完工")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String completed;

    /** 交期逾期未完。 */
    @ExcelProperty("交期逾期未完")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String overdue;

    /** 用料项数。 */
    @ExcelProperty("用料项数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String materialCount;

    /** 齐料项数。 */
    @ExcelProperty("齐料项数")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String readyCount;

    /** 已齐料。 */
    @ExcelProperty("已齐料")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String ready;

    /** 读取授权标识 -> 区分未知、否和是。 */
    private static String label(Boolean value) {
        return value == null ? null : value ? "是" : "否";
    }

    /** 取已裁剪的列表行 -> 转换为可读日期和状态 -> 返回不含技术标识的导出行。 */
    public static OrderTrackExcelVO from(OrderTrackVO row) {
        // 建立独立导出行，避免修改原投影。
        var out = new OrderTrackExcelVO();
        // 生产单号沿用已裁剪的页面结果。
        out.orderNo = row.getOrderNo();
        // 外部单号沿用已裁剪的页面结果。
        out.externalNo = row.getExternalNo();
        // 生产订单状态沿用已裁剪的页面结果。
        out.status = row.getStatus() == null ? null : OrderTrackVO.Status.valueOf(row.getStatus()).getDesc();
        // 开单日期沿用已裁剪的页面结果。
        out.orderDate = Objects.toString(row.getOrderDate(), null);
        // 交货日期沿用已裁剪的页面结果。
        out.dueDate = Objects.toString(row.getDueDate(), null);
        // 仅复制已复核订单、工厂及节点快照权限的展示列。
        out.factoryName = row.getFactoryName();
        out.factoryDueDate = Objects.toString(row.getFactoryDueDate(), null);
        out.nodeName = row.getNodeName();
        out.plannedDate = Objects.toString(row.getPlannedDate(), null);
        out.actualDate = Objects.toString(row.getActualDate(), null);
        out.nodeState = row.getNodeState();
        out.nodeRemark = row.getNodeRemark();
        // 款号沿用已裁剪的页面结果。
        out.itemCode = row.getItemCode();
        // 款名沿用已裁剪的页面结果。
        out.itemName = row.getItemName();
        // PO沿用已裁剪的页面结果。
        out.po = row.getPo();
        // 颜色沿用已裁剪的页面结果。
        out.color = row.getColor();
        // 尺码沿用已裁剪的页面结果。
        out.size = row.getSize();
        // 订单数量沿用已裁剪的页面结果。
        out.quantity = row.getQuantity();
        // 下达数量沿用已裁剪的页面结果。
        out.issuedQty = row.getIssuedQty();
        // 草稿与已审数量分离，只输出已审排产的累计量与最后日期。
        out.scheduledQty = row.getScheduledQty();
        out.lastScheduledDate = Objects.toString(row.getLastScheduledDate(), null);
        // 报工合格数沿用已裁剪的页面结果。
        out.reportedQty = row.getReportedQty();
        // 外协净收数量沿用已裁剪的页面结果。
        out.outsourcedQty = row.getOutsourcedQty();
        // 成品净入库沿用已裁剪的页面结果。
        out.stockInQty = row.getStockInQty();
        // 待完工数量沿用已裁剪的页面结果。
        out.pendingQty = row.getPendingQty();
        // 完工率（%）沿用已裁剪的页面结果。
        out.completionRate = row.getCompletionRate();
        // 已完工沿用已裁剪的页面结果。
        out.completed = label(row.getCompleted());
        // 交期逾期未完沿用已裁剪的页面结果。
        out.overdue = label(row.getOverdue());
        // 用料项数沿用已裁剪的页面结果。
        out.materialCount = Objects.toString(row.getMaterialCount(), null);
        // 齐料项数沿用已裁剪的页面结果。
        out.readyCount = Objects.toString(row.getReadyCount(), null);
        // 已齐料沿用已裁剪的页面结果。
        out.ready = label(row.getReady());
        return out;
    }
}
