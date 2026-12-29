package com.diluxue.diplus.boot.module.business.attendance.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.attendance.constant.RuleKind;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 考勤规则持久化。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("attendance_rule")
public class AttendanceRuleEntity extends BaseEntity {

    /** 内部主键。 */
    @TableId
    private Long id;

    /** 乐观锁版本。 */
    @Version
    private Integer version;

    /** 规则类型，{@link RuleKind}。 */
    private RuleKind kind;

    /** 规则名称。 */
    private String name;

    /** 开始分钟。 */
    private Integer startMinute;

    /** 结束分钟。 */
    private Integer endMinute;

    /** 第二段开始分钟。 */
    private Integer secondStartMinute;

    /** 第二段结束分钟。 */
    private Integer secondEndMinute;

    /** 第三段开始分钟。 */
    private Integer thirdStartMinute;

    /** 第三段结束分钟。 */
    private Integer thirdEndMinute;

    /** 休息分钟。 */
    private Integer breakMinutes;

    /** 迟到宽限分钟。 */
    private Integer tolerance;

    /** 带薪。 */
    private Boolean paid;

    /** 停用。 */
    private Boolean disabledFlag;

    /** 备注。 */
    private String remark;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
