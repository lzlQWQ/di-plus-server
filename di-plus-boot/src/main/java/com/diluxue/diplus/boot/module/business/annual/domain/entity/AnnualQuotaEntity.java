package com.diluxue.diplus.boot.module.business.annual.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 企划额度。来源快照仅供事务内复核，不代替现行资料的字段授权。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("annual_quota")
public class AnnualQuotaEntity extends BaseEntity implements DetailColumn {
    /** 企划额度主键。 */
    @TableId
    private Long id;
    /** 年度企划主键。 */
    private Long planId;
    /** 行序。 */
    private Integer seq;
    /** 系列。 */
    private Long seriesId;
    /** 中类。 */
    private Long middleId;
    /** 小类。 */
    private Long categoryId;
    /** 企划款数。 */
    private Integer quantity;
    /** 性别。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long genderId;
    /** 波段。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long waveId;
    /** 上市月份。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer listingMonth;
    /** 企划主题。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String theme;
    /** 吊牌价。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal tagPrice;
    /** 目标成本。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal targetCost;
    /** 明细备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String lineRemark;
    /** 系列名称快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String seriesLabel;
    /** 系列值快照。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String seriesValue;
    /** 中类版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer middleVersion;
    /** 小类版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer categoryVersion;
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
