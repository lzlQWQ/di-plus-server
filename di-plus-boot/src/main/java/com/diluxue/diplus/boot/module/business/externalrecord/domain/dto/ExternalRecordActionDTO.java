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
import jakarta.validation.constraints.PositiveOrZero;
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
    @NotBlank(message = "外部记录键不能为空")
    @Size(max = 100, message = "外部记录键最多 100 个字符")
    @Pattern(regexp = KEY, message = "外部记录键不能含空格或不可见字符")
    private String externalId;

    /** 来源版本。 */
    @SerializeAsString
    @JsonDeserialize(using = LongJsonDeserializer.class)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull(message = "请填写来源版本，版本号必须是正整数")
    @Positive(message = "来源版本必须是正整数")
    private Long sourceVersion;

    /** 详情中的本地版本，有本地更正时须回读后传入，来源版本仍独立递增。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @JsonDeserialize(using = ExternalRecordIntegerDeserializer.class)
    @PositiveOrZero(message = "已办记录版本无效")
    private Integer version;

    /** 最近一次撤销或恢复原因。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(message = "撤销或恢复原因不能为空")
    @Size(max = 200, message = "撤销或恢复原因最多 200 个字符")
    @Pattern(regexp = TEXT, message = "撤销或恢复原因不能含换行或控制字符")
    private String reason;
}
