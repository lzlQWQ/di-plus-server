package com.diluxue.diplus.boot.module.business.personnel.grade.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 职务等级持久化记录。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("personnel_grade")
public class PersonnelGradeEntity extends BaseEntity {

    /** 等级主键。 */
    @TableId
    private Long id;

    /** 以实际建档人所属部门确定部门记录范围。 */
    private Long departmentId;

    /** 编码。 */
    @DataChangeLogFieldLabel("编码")
    private String code;

    /** 名称。 */
    @DataChangeLogFieldLabel("名称")
    private String name;

    /** 是否可供员工新关联，停用后历史关联按原身份回读。 */
    @DataChangeLogFieldLabel("启用")
    private Boolean enabled;

    /** 最低薪资。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal salary;

    /** 编制人数。 */
    @DataChangeLogFieldLabel("编制人数")
    private Integer complement;

    /** 排序号。 */
    @DataChangeLogFieldLabel("排序号")
    private Integer sortOrder;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    private String remark;

    /** 乐观锁版本号。 */
    @Version
    @DataChangeLogFieldLabel("版本号")
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
