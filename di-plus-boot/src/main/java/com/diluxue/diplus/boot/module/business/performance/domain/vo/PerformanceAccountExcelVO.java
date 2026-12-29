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

/** 绩效与额外奖励授权导出。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "performanceAccount", purpose = FieldResource.Purpose.EXPORT)
public class PerformanceAccountExcelVO {
    /** 核算单号。 */
    @ExcelProperty("核算单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
    private String number;
    /** 核算类型，参见 {@link PerformanceKind}。 */
    @ExcelProperty("核算类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "kind")
    private String kind;
    /** 来源任务。 */
    @ExcelProperty("来源任务")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "taskId")
    private String taskNumber;
    /** 生产单号。 */
    @ExcelProperty("生产单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productionNo")
    private String productionNo;
    /** 完成时间。 */
    @ExcelProperty("完成时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "completedAt")
    private LocalDateTime completedAt;
    /** 员工。 */
    @ExcelProperty("员工")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "employeeId")
    private String employeeName;
    /** 岗位。 */
    @ExcelProperty("岗位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "position")
    private String position;
    /** 核算月份。 */
    @ExcelProperty("核算月份")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "period")
    private String period;
    /** 同一月份内的奖励期次，节点绩效不填。 */
    @ExcelProperty("奖励期次")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bonusTerm")
    private Integer bonusTerm;
    /** 款号工时。 */
    @ExcelProperty("款号工时")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "hours")
    private BigDecimal hours;
    /** 绩效等级。 */
    @ExcelProperty("绩效等级")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "grade")
    private String grade;
    /** 绩效基数。 */
    @ExcelProperty("绩效基数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "baseAmount")
    private BigDecimal baseAmount;
    /** 订单类别比例。 */
    @ExcelProperty("订单类别比例")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "classRate")
    private BigDecimal classRate;
    /** 调整比例。 */
    @ExcelProperty("调整比例")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "adjustRate")
    private BigDecimal adjustRate;
    /** 关单原因。 */
    @ExcelProperty("关单原因")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "closeReason")
    private String closeReason;
    /** 计入工龄奖。 */
    @ExcelProperty("计入工龄奖")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "includeTenure")
    private String includeTenure;
    /** 整年工龄。 */
    @ExcelProperty("整年工龄")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "tenureYears")
    private Integer tenureYears;
    /** 工龄奖。 */
    @ExcelProperty("工龄奖")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "tenureAmount")
    private BigDecimal tenureAmount;
    /** 培训天数。 */
    @ExcelProperty("培训天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "trainingBonusDays")
    private Integer trainingBonusDays;
    /** 夜班天数。 */
    @ExcelProperty("夜班天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nightSubsidyDays")
    private Integer nightSubsidyDays;
    /** 报餐次数。 */
    @ExcelProperty("报餐次数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "mealOrders")
    private Integer mealOrders;
    /** 用餐次数。 */
    @ExcelProperty("用餐次数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "mealUses")
    private Integer mealUses;
    /** E级技术奖。 */
    @ExcelProperty("E级技术奖")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "technicalAward")
    private BigDecimal technicalAward;
    /** 责任奖金。 */
    @ExcelProperty("责任奖金")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "responsibilityBonus")
    private BigDecimal responsibilityBonus;
    /** 绩效奖金。 */
    @ExcelProperty("绩效奖金")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "performanceBonus")
    private BigDecimal performanceBonus;
    /** 水电费。 */
    @ExcelProperty("水电费")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "waterElec")
    private BigDecimal waterElec;
    /** 特殊加款。 */
    @ExcelProperty("特殊加款")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "otherAddPrice")
    private BigDecimal otherAddPrice;
    /** 加款说明。 */
    @ExcelProperty("加款说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "otherAddDesc")
    private String otherAddDesc;
    /** 特殊减款。 */
    @ExcelProperty("特殊减款")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "otherReducePrice")
    private BigDecimal otherReducePrice;
    /** 减款说明。 */
    @ExcelProperty("减款说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "otherReduceDesc")
    private String otherReduceDesc;
    /** 社保。 */
    @ExcelProperty("社保")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "socialSecurity")
    private BigDecimal socialSecurity;
    /** 实得金额。 */
    @ExcelProperty("实得金额")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "actualAmount")
    private BigDecimal actualAmount;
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
