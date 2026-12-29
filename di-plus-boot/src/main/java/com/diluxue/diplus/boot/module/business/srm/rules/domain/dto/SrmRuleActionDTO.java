package com.diluxue.diplus.boot.module.business.srm.rules.domain.dto;

import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.util.Map;
import java.math.BigDecimal;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 试算、发布或重跑的定位与审批信息。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmRules", purpose = FieldResource.Purpose.UPDATE)
public class SrmRuleActionDTO {
    /** 规则标识。 */
    @Schema(description = "规则标识")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull
    private Long id;

    /** 并发版本。 */
    @Schema(description = "并发版本")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    private Integer version;

    /** 审批依据或停用原因。 */
    @Schema(description = "审批依据或停用原因")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank @Size(max = 500)
    private String reason;

    /** 试算输入。 */
    @Schema(description = "试算输入")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 10)
    private Map<String, BigDecimal> scores;
}
