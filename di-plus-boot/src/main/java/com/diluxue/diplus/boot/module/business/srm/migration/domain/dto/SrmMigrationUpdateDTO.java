package com.diluxue.diplus.boot.module.business.srm.migration.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 迁移批次确认、复核和异常处理。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmMigration", purpose = FieldResource.Purpose.UPDATE)
public class SrmMigrationUpdateDTO {

    /** 批次主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @Positive
    private Long id;

    /** 预检版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;

    /** 指定异常行。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Positive
    private Long lineId;

    /** 跳过原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String reason;
}
