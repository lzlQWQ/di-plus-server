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
 * 共享检验参数的分页与导出采用同一查询口径。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers(resource = "qualityCriterion", value = {"name", "kind", "sortOrder", "disabledFlag", "nameEn",
        "accepted", "remark", "physicalType", "physicalMin", "physicalMax"})
public class QualityCriterionQueryDTO extends ExtensionQuery {
    /** 名称关键字。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 64, groups = {Default.class, PageParam.Filter.class})
    private String keyword;
    /** 适用类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Pattern(regexp = "CATEGORY|ITEM|LEVEL|CRAFT|CONTENT|BAD", groups = {Default.class, PageParam.Filter.class})
    private String kind;
    /** 上级反查下级。 */
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long parentId;
    /** 停用筛选。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean disabledFlag;
}
