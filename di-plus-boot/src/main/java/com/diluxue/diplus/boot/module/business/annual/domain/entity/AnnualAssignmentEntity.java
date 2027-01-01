package com.diluxue.diplus.boot.module.business.annual.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 设计师分配。来源快照仅供事务内复核，不代替现行资料的字段授权。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("annual_assignment")
public class AnnualAssignmentEntity extends BaseEntity implements DetailColumn {
    /** 设计师分配主键。 */
    @TableId
    private Long id;
    /** 企划分配主键。 */
    private Long allocationId;
    /** 行序。 */
    private Integer seq;
    /** 企划额度行。 */
    private Long quotaId;
    /** 设计师。 */
    private Long designerId;
    /** 企划款名。 */
    private String itemName;
    /** 项目名称。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String projectName;
    /** 明细备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String lineRemark;
    /** 分配时设计师部门。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long designerDepartmentId;
    /** 分配时设计师姓名快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String designerName;
    /** 生成款号。 */
    private Long styleId;
    /** 并发版本。 */
    @Version
    private Integer version;
    /** 删除标志，0 保留，1 删除。 */
    @TableLogic
    private Boolean deleted;
    /** 公司扩展独立保存。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> rowExtensions;
}
