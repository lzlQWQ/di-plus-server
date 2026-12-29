package com.diluxue.diplus.boot.module.business.srm.profile.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 按原档身份分页，状态单独筛选。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@PageParam.Headers(resource = "srmProfile", value = {"code:", "name:", "shortName:", "status:", "invoiceAbility", "supplyType"})
public class ProfileQueryDTO extends ExtensionQuery {
    /** 档案身份。 */
    @NotNull
    private Integer archiveType;
    /** 编码名称或简称。 */
    @Size(max = 160)
    private String keyword;
    /** 信用代码。 */
    @Size(max = 64)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String creditCode;
    /** 开票能力。 */
    @Size(max = 8)
    private String invoiceAbility;
    /** 启停状态。 */
    private Integer status;
    /** 是否准入。 */
    private Boolean admitted;
}
