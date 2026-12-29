package com.diluxue.diplus.boot.module.business.task.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 任务导出投影，名称与原始关联字段共享授权。
 * @author DiPlus
 * @since 2026/12/28
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "orderTask", purpose = FieldResource.Purpose.EXPORT)
public class OrderTaskExcelVO {
    /** 任务单号。 */
    @ExcelProperty("任务单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
    private String number;
    /** 生产单号。 */
    @ExcelProperty("生产单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionId")
    private String productionNo;
    /** 仅导出任务和仓库档案都允许查看的仓库。 */
    @ExcelProperty("办理仓库")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseId")
    private String warehouseName;
    /** 节点名称。 */
    @ExcelProperty("节点名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "milestoneId")
    private String nodeName;
    /** 任务名称。 */
    @ExcelProperty("任务名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "title")
    private String title;
    /** 责任人姓名。 */
    @ExcelProperty("责任人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "assigneeId")
    private String assigneeName;
    /** 截止日期。 */
    @ExcelProperty("截止日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "dueDate")
    private LocalDate dueDate;
    /** 任务说明。 */
    @ExcelProperty("任务说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;
    /** 任务状态。 */
    @ExcelProperty("任务状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    private String status;
    /** 是否逾期。 */
    @ExcelProperty("是否逾期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "overdue")
    private String overdue;
    /** 接收时间。 */
    @ExcelProperty("接收时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "receivedAt")
    private LocalDateTime receivedAt;
    /** 完成时间。 */
    @ExcelProperty("完成时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "completedAt")
    private LocalDateTime completedAt;
    /** 完成说明。 */
    @ExcelProperty("完成说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "result")
    private String result;
    /** 撤销原因。 */
    @ExcelProperty("撤销原因")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "cancelReason")
    private String cancelReason;
    /** 撤销时间。 */
    @ExcelProperty("撤销时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "cancelledAt")
    private LocalDateTime cancelledAt;
    /** 催办次数。 */
    @ExcelProperty("催办次数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remindCount")
    private Integer remindCount;
    /** 最后催办时间。 */
    @ExcelProperty("最后催办时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lastRemindAt")
    private LocalDateTime lastRemindAt;
    /** 创建人姓名。 */
    @ExcelProperty("创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createTime")
    private LocalDateTime createTime;
    /** 修改人姓名。 */
    @ExcelProperty("修改人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
    /** 修改时间。 */
    @ExcelProperty("修改时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    private LocalDateTime updateTime;
}
