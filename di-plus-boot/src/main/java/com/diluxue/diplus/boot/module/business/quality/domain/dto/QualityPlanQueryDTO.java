package com.diluxue.diplus.boot.module.business.quality.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.Getter;
import lombok.Setter;

/**
 * 共享方案的分页与导出采用同一查询口径。
 * @author Codex
 * @since 2026/12/28
 */
@Getter
@Setter
@PageParam.Headers(resource = "qualityPlan", value = {"name", "kind", "effectiveDate", "published"})
public class QualityPlanQueryDTO extends ExtensionQuery {
    /** 方案名称关键字。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 80, groups = {Default.class, PageParam.Filter.class})
    private String keyword;
    /** 适用类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Pattern(regexp = "FABRIC|ACCESSORY|FINISHED|AQL", groups = {Default.class, PageParam.Filter.class})
    private String kind;
    /** 发布状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean published;
    /** 指定客户。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long customerId;
    /** 适用品牌。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long brandId;
    /** 款号分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long categoryId;
    /** 适用物料分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long materialCategoryId;
}
