package com.diluxue.diplus.boot.module.business.workstation.plan.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 列表与导出共用的工位方案条件。关联名不允许绕过来源权限做表头查询。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "workstationPlan", value = {
        "number", "mode", "status", "remark", "approvedTime", "createTime", "updateTime"})
public class WorkstationPlanQueryDTO extends ExtensionQuery {
    /** 单号或可见备注。 */
    @Size(max = 100) @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 单据状态。 */
    @Pattern(regexp = "DRAFT|APPROVED|VOID")
    private String status;
    /** 方案类型。 */
    @Pattern(regexp = "PERSON|MACHINE")
    private String mode;
    /** 仅过滤有权查看的实际制单。 */
    @Positive @SerializeAsString
    private Long mpsId;
}
