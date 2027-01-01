package com.diluxue.diplus.boot.module.business.cutting.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 裁剪计划实际责任人。关联业务员工，姓名按当前原档授权回显。
 * @author DiPlus
 * @since 2027/01/01
 */
@Getter
@Setter
@TableName("cutting_crew")
public class CuttingCrewEntity extends BaseEntity {
    /** 登记行主键。 */
    @TableId
    private Long id;
    /** 裁剪计划，按主单锁和版本控制。 */
    private Long planId;
    /** 真实岗位，松布、拉布、裁剪或绑菲。 */
    private String duty;
    /** 同一岗位中的选择次序，从 1 开始。 */
    private Integer seq;
    /** 业务员工主键，不接受姓名、工号或系统账号。 */
    private Long employeeId;
}
