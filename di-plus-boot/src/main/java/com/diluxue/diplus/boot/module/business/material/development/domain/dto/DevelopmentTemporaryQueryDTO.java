package com.diluxue.diplus.boot.module.business.material.development.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 临时码和品名查询，表头条件复核对应面料列权限。
 * @author Codex
 * @since 2026/12/30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "materialItem", value = {"name", "composition", "gramWeight", "fabricWidth", "costPrice"})
public class DevelopmentTemporaryQueryDTO extends PageParam {
    /** 按临时码或品名包含查询。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160)
    private String keyword;
    /** 维护人员可选择一并查看已转单原件。选料时不传。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean includeTransferred;
}
