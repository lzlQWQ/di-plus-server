package com.diluxue.diplus.boot.module.business.material.development.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.domain.PageParam;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.EqualsAndHashCode;

/**
 * 面料开发单列表和导出共用授权筛选。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "materialDevelopment", value = {"name", "fillDate", "composition", "spec", "yarnCount", "density", "weight", "technique", "demand", "remark", "number", "createTime", "updateTime"})
public class DevelopmentQueryDTO extends PageParam {
    /** 开发面料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 120, groups = {Default.class, PageParam.Filter.class})
    private String name;
    /** 反查关联档案。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Positive(groups = {Default.class, PageParam.Filter.class})
    private Long materialId;
    /** 单据状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 12, groups = {Default.class, PageParam.Filter.class})
    private String status;
    /** 动态条件。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 6000, groups = {Default.class, PageParam.Filter.class})
    private String extensionFilter;
}
