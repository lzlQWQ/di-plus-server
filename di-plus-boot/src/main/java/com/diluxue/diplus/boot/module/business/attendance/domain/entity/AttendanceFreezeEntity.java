package com.diluxue.diplus.boot.module.business.attendance.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 员工日月冻结闸门，解冻时保留原行防止旧版本重放。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("attendance_freeze")
public class AttendanceFreezeEntity extends BaseEntity {
    /** 内部主键。 */
    @TableId
    private Long id;

    /** 汇总对应的业务员工。 */
    private Long employeeId;

    /** 自然月或考勤日。 */
    private String period;

    /** 为真时阻止影响当期结果的审核及撤审。 */
    private Boolean frozen;

    /** 冻结与解除的乐观锁版本。 */
    @Version
    private Integer version;
}
