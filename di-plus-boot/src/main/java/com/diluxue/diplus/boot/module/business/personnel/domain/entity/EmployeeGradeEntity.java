package com.diluxue.diplus.boot.module.business.personnel.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 员工职务等级变更。仅按员工版本追加，同一次员工更新最多一条。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("personnel_employee_grade")
public class EmployeeGradeEntity extends BaseEntity {
    /** 变更主键。 */
    @TableId
    private Long id;
    /** 所属业务员工，沿用员工范围。 */
    private Long employeeId;
    /** 本次变更后的员工版本。 */
    private Integer employeeVersion;
    /** 职务等级主键。 */
    private Long gradeId;
    /** 关联时的职务等级版本。 */
    private Integer gradeVersion;
    /** 冻结等级编码。 */
    private String gradeCode;
    /** 冻结等级名称。 */
    private String gradeName;
    /** 关联时的最低薪资，不参与结算或变更审计内容。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal salarySnapshot;
    /** 业务生效日，不接收未来日期。 */
    private LocalDate effectiveDate;
    /** 真为关联，假为解除。 */
    private Boolean assigned;
    /** 历史不执行删除。 */
    @TableLogic
    private Boolean deleted;
}
