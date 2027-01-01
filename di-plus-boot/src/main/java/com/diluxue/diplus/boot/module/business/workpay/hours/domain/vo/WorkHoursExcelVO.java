package com.diluxue.diplus.boot.module.business.workpay.hours.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import java.util.List;
import lombok.Data;

/**
 * 计时工单授权导出，关联值只导出名称。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "workHours", purpose = FieldResource.Purpose.EXPORT)
public class WorkHoursExcelVO {
    /** 计时单号。 */
    @ExcelProperty("计时单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
    private String number;

    /** 状态。 */
    @ExcelProperty("状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    private String status;

    /** 计时员工。 */
    @ExcelProperty("计时员工")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "employeeId")
    private String employeeName;

    /** 计时日期。 */
    @ExcelProperty("计时日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "workDate")
    private String workDate;

    /** 来源派工。 */
    @ExcelProperty("来源派工")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "dispatchId")
    private String dispatchNumber;

    /** 裁剪计划。 */
    @ExcelProperty("裁剪计划")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "planId")
    private String planNumber;

    /** 生产工序。 */
    @ExcelProperty("生产工序")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "operationId")
    private String operationName;

    /** 计时事项。 */
    @ExcelProperty("计时事项")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "taskName")
    private String taskName;

    /** 完成件数。 */
    @ExcelProperty("完成件数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "quantity")
    private String quantity;

    /** 开始时间。 */
    @ExcelProperty("开始时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "startTime")
    private String startTime;

    /** 结束时间。 */
    @ExcelProperty("结束时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "endTime")
    private String endTime;

    /** 手填小时。 */
    @ExcelProperty("手填小时")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "manualHours")
    private String manualHours;

    /** 正班小时。 */
    @ExcelProperty("正班小时")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "regularHours")
    private String regularHours;

    /** 加班小时。 */
    @ExcelProperty("加班小时")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "overtimeHours")
    private String overtimeHours;

    /** 核定工时。 */
    @ExcelProperty("核定工时")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "hours")
    private String hours;

    /** 计时单价。 */
    @ExcelProperty("计时单价")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "price")
    private String price;

    /** 计时金额。 */
    @ExcelProperty("计时金额")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "amount")
    private String amount;

    /** 计时说明。 */
    @ExcelProperty("计时说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;

    /** 创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createTime")
    private String createTime;

    /** 更新时间。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    private String updateTime;
    /** 创建人展示姓名，沿用创建人查看权。 */
    @ExcelProperty("创建人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 更新人展示姓名，沿用更新人查看权。 */
    @ExcelProperty("更新人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 同一次授权查询的固定行和动态列，按原始结果顺序对齐。 */
    public record Sheet(List<WorkHoursExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}
}
