package com.diluxue.diplus.boot.module.business.annual.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 列表与导出共用的年度企划条件。关联名不允许绕过来源权限做表头查询。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "annualPlan", value = {
        "number", "status", "remark", "approvedTime", "createTime", "updateTime", "name", "productYear", "brand"})
public class AnnualPlanQueryDTO extends ExtensionQuery {
    /** 单号、可见名称或备注。 */
    @Size(max = 100) @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 单据状态。 */
    @Pattern(regexp = "DRAFT|APPROVED|VOID")
    private String status;
    /** 企划年度。 */
    @Min(1000) @Max(9999)
    private Integer productYear;
}
