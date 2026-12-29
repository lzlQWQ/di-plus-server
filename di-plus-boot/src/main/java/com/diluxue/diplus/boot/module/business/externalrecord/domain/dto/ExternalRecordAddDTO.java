package com.diluxue.diplus.boot.module.business.externalrecord.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.deserializer.LongJsonDeserializer;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;
import static com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine.KEY;
import static com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine.TEXT;

/**
 * 外部已办记录首次接收内容。
 *
 * @author lzl
 * @since 2026/12/30
 */
@Data
@FieldResource(value = "externalRecordCreate", purpose = FieldResource.Purpose.CREATE)
public class ExternalRecordAddDTO {

    /** 来源记录唯一键。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(message = "外部记录键不能为空")
    @Size(max = 100, message = "外部记录键最多 100 个字符")
    @Pattern(regexp = KEY, message = "外部记录键不能含空格或不可见字符")
    private String externalId;

    /** 来源版本。 */
    @SerializeAsString
    @JsonDeserialize(using = LongJsonDeserializer.class)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull(message = "请填写来源版本，版本号必须是正整数")
    @Positive(message = "来源版本必须是正整数")
    private Long sourceVersion;

    /** 来源单号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(message = "来源单号不能为空")
    @Size(max = 100, message = "来源单号最多 100 个字符")
    @Pattern(regexp = TEXT, message = "来源单号不能含换行或控制字符")
    private String docNo;

    /** 来源标题。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(message = "来源标题不能为空")
    @Size(max = 120, message = "来源标题最多 120 个字符")
    @Pattern(regexp = TEXT, message = "来源标题不能含换行或控制字符")
    private String title;

    /** 来源办结时间。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull(message = "办结时间不能为空")
    @PastOrPresent(message = "办结时间不能晚于当前时间")
    private LocalDateTime completedAt;

    /** 关联单号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, message = "关联单号最多 100 个字符")
    @Pattern(regexp = TEXT, message = "关联单号不能含换行或控制字符")
    private String referenceNo;

    /** 来源项目明细。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    @Size(max = 100, message = "来源明细最多 100 行")
    private List<@NotNull(message = "来源明细中不能有空行") ExternalRecordLine> lines;
}
