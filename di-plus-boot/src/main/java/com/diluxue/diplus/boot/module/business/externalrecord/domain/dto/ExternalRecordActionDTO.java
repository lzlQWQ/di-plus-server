package com.diluxue.diplus.boot.module.business.externalrecord.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.deserializer.LongJsonDeserializer;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import static com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine.KEY;
import static com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine.TEXT;

/**
 * 外部已办记录撤销或恢复参数。
 *
 * @author lzl
 * @since 2026/12/30
 */
@Data
@FieldResource(value = "externalRecord", purpose = FieldResource.Purpose.UPDATE)
public class ExternalRecordActionDTO {

    /** 来源记录唯一键。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank
    @Size(max = 100)
    @Pattern(regexp = KEY)
    private String externalId;

    /** 来源版本。 */
    @SerializeAsString
    @JsonDeserialize(using = LongJsonDeserializer.class)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Positive
    private Long sourceVersion;

    /** 最近一次撤销或恢复原因。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank
    @Size(max = 200)
    @Pattern(regexp = TEXT)
    private String reason;
}
