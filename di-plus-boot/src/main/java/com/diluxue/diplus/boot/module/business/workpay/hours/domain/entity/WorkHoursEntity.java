package com.diluxue.diplus.boot.module.business.workpay.hours.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.business.workpay.hours.constant.WorkHoursStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 计时工单持久化记录。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("workpay_hours")
public class WorkHoursEntity extends BaseEntity {

    /** 计时工单主键。 */
    @TableId
    private Long id;

    /** 以实际建档人所属部门确定部门记录范围。 */
    private Long departmentId;

    /** 统一生成的 TW 计时单号。 */
    @DataChangeLogFieldLabel("计时单号")
    private String number;

    /** 业务状态，取 {@link WorkHoursStatus} 的常量名。 */
    @DataChangeLogFieldLabel("状态")
    private String status;

    /** 实际生产员工的业务档案主键。 */
    @DataChangeLogFieldLabel("计时员工")
    private Long employeeId;

    /** 计时归属日，按自然月计薪。 */
    @DataChangeLogFieldLabel("计时日期")
    private LocalDate workDate;

    /** 已签收派工的真实主键。 */
    @DataChangeLogFieldLabel("来源派工")
    private Long dispatchId;

    /** 有权限的实际裁剪计划主键。 */
    @DataChangeLogFieldLabel("裁剪计划")
    private Long planId;

    /** 该计划关联制单采用的工序主键。 */
    @DataChangeLogFieldLabel("生产工序")
    private Long operationId;

    /** 独立计时填写内容，关联时取已授权工序名称快照。 */
    @DataChangeLogFieldLabel("计时事项")
    private String taskName;

    /** 关联计划或派工的本次完成件数。 */
    @DataChangeLogFieldLabel("完成件数")
    private Integer quantity;

    /** 开始时间。 */
    @DataChangeLogFieldLabel("开始时间")
    private String startTime;

    /** 结束时间。 */
    @DataChangeLogFieldLabel("结束时间")
    private String endTime;

    /** 无起止时间时填写，按小时计。 */
    @DataChangeLogFieldLabel("手填小时")
    private BigDecimal manualHours;

    /** 正班小时，与另一分项一并登记。 */
    @DataChangeLogFieldLabel("正班小时")
    private BigDecimal regularHours;

    /** 加班小时，与另一分项一并登记。 */
    @DataChangeLogFieldLabel("加班小时")
    private BigDecimal overtimeHours;

    /** 由起止分钟或手填小时确定的工资数量。 */
    @DataChangeLogFieldLabel("核定工时")
    private BigDecimal hours;

    /** 按小时计价，不从员工档案推算。 */
    @DataChangeLogFieldLabel("计时单价")
    private BigDecimal price;

    /** 核定工时乘计时单价，按行四舍五入到分。 */
    @DataChangeLogFieldLabel("计时金额")
    private BigDecimal amount;

    /** 计时说明。 */
    @DataChangeLogFieldLabel("计时说明")
    private String remark;

    /** 裁剪计划号快照，与原单同权。 */
    private String planNumber;

    /** 派工单号快照，与原单同权。 */
    private String dispatchNumber;

    /** 乐观锁版本号。 */
    @Version
    @DataChangeLogFieldLabel("版本号")
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
