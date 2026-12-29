package com.diluxue.diplus.boot.module.business.performance.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.diluxue.diplus.boot.module.business.performance.constant.PerformanceKind;
import com.diluxue.diplus.boot.module.business.performance.constant.PerformanceStatus;
import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import lombok.Data;

/** 岗位绩效与工龄奖授权导出。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "performanceRule", purpose = FieldResource.Purpose.EXPORT)
public class PerformanceRuleExcelVO {
    /** 规则类型，参见 {@link PerformanceKind}。 */
    @ExcelProperty("规则类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "kind")
    private String kind;
    /** 岗位。 */
    @ExcelProperty("岗位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "position")
    private String position;
    /** 绩效等级。 */
    @ExcelProperty("绩效等级")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "grade")
    private String grade;
    /** 工时起点。 */
    @ExcelProperty("工时起点")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "minHours")
    private BigDecimal minHours;
    /** 工时终点。 */
    @ExcelProperty("工时终点")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "maxHours")
    private BigDecimal maxHours;
    /** 绩效基数。 */
    @ExcelProperty("绩效基数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "baseAmount")
    private BigDecimal baseAmount;
    /** 满一年奖金。 */
    @ExcelProperty("满一年奖金")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "firstMoney")
    private BigDecimal firstMoney;
    /** 逐年增加。 */
    @ExcelProperty("逐年增加")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nextMoney")
    private BigDecimal nextMoney;
    /** 启用。 */
    @ExcelProperty("启用")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "enabled")
    private String enabled;
    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;
    /** 状态，参见 {@link PerformanceStatus}。 */
    @ExcelProperty("状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    private String status;
    /** 审核人。 */
    @ExcelProperty("审核人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "approvedBy")
    private String approvedByName;
    /** 审核时间。 */
    @ExcelProperty("审核时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "approvedAt")
    private LocalDateTime approvedAt;
    /** 创建人。 */
    @ExcelProperty("创建人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createTime")
    private LocalDateTime createTime;
    /** 更新人。 */
    @ExcelProperty("更新人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
    /** 更新时间。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    private LocalDateTime updateTime;
}
