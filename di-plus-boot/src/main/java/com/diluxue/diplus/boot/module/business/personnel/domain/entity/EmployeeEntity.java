package com.diluxue.diplus.boot.module.business.personnel.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 业务员工持久记录。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("personnel_employee")
public class EmployeeEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    private Long id;

    /** 建档部门。 */
    private Long departmentId;

    /** 工号。 */
    private String code;

    /** 姓名。 */
    private String name;

    /** 班组。 */
    private Long teamId;

    /** 岗位。 */
    private String positionName;

    /** 入职日期。 */
    private LocalDate hireDate;

    /** 离职日期。 */
    private LocalDate leaveDate;

    /** 员工等级。 */
    private String grade;

    /** 擅长技能。 */
    private String skills;

    /** 质量评分。 */
    private Integer qualityScore;

    /** 效率评分。 */
    private Integer speedScore;

    /** 技能评分。 */
    private Integer skillScore;

    /** 综合分。 */
    private Integer totalScore;

    /** 备注。 */
    private String remark;

    /** 版本。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
