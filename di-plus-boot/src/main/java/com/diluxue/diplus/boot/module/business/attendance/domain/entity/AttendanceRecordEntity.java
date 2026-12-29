package com.diluxue.diplus.boot.module.business.attendance.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.attendance.constant.RecordKind;
import com.diluxue.diplus.boot.module.business.attendance.constant.RecordStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 考勤与人事持久化。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("attendance_record")
public class AttendanceRecordEntity extends BaseEntity {

    /** 内部主键。 */
    @TableId
    private Long id;

    /** 乐观锁版本。 */
    @Version
    private Integer version;

    /** 业务类型，{@link RecordKind}。 */
    private RecordKind kind;

    /** 员工。 */
    private Long employeeId;

    /** 考勤日期。 */
    private LocalDate day;

    /** 考勤规则。 */
    private Long ruleId;

    /** 排班工作日。 */
    private Integer weekMask;

    /** 起始分钟。 */
    private Integer startMinute;

    /** 结束分钟。 */
    private Integer endMinute;

    /** 到场。 */
    private Boolean present;

    /** 岗位或外出类别。 */
    private String position;

    /** 需求人数。 */
    private Integer headcount;

    /** 参保基数。 */
    private BigDecimal amount;

    /** 事由。 */
    private String remark;

    /** 单号。 */
    private String number;

    /** 审批状态，{@link RecordStatus}。 */
    private RecordStatus status;

    /** 建单部门。 */
    private Long departmentId;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
