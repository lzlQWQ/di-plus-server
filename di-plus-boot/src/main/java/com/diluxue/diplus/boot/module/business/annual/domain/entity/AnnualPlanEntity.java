package com.diluxue.diplus.boot.module.business.annual.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 年度企划。来源快照仅供事务内复核，不代替现行资料的字段授权。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("annual_plan")
public class AnnualPlanEntity extends BaseEntity implements PageDesignService.Row {
    /** 年度企划主键。 */
    @TableId
    private Long id;
    /** 建档部门。 */
    private Long departmentId;
    /** 单号。 */
    private String number;
    /** 状态，DRAFT 草稿，APPROVED 已审核，VOID 已作废。 */
    private String status;
    /** 审核时间。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime approvedTime;
    /** 企划名称。 */
    private String name;
    /** 年度。 */
    private Integer productYear;
    /** 季节。 */
    private Long seasonId;
    /** 品牌。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String brand;
    /** 备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    /** 季节名称快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String seasonLabel;
    /** 季节值快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String seasonValue;
    /** 并发版本。 */
    @Version
    private Integer version;
    /** 明细行，供公司必填校验。 */
    @TableField(exist = false)
    private List<AnnualQuotaEntity> lines;
    /** 公司扩展独立保存。 */
    @TableField(exist = false)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
}
