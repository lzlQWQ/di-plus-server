package com.diluxue.diplus.boot.module.business.personnel.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 业务员工在某道工序的评定，部门和本人范围沿用员工主档。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("personnel_employee_operation")
public class EmployeeOperationEntity extends BaseEntity {

    /** 明细主键，同一行变更等级时保留，用作动态值行键。 */
    @TableId
    private Long id;

    /** 所属业务员工，不能指向平台登录用户。 */
    private Long employeeId;

    /** 工序主键，保存后不可换绑。 */
    private Long operationId;

    /** 工序评定档位，零分仍有评定。 */
    private Integer operationLevel;

    /** 防止覆盖同一明细的并发修改。 */
    @Version
    private Integer version;

    /** 逻辑删除后允许重新登记该工序。 */
    @TableLogic
    private Integer deleted;
}
