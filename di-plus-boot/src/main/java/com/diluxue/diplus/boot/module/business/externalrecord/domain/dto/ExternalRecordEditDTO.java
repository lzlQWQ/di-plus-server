package com.diluxue.diplus.boot.module.business.externalrecord.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.deserializer.LongJsonDeserializer;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;
import static com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine.KEY;
import static com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine.TEXT;

/**
 * 更正来源单据信息。回传匹配的本地版本后可以仅传有权限的改动列。
 *
 * @author lzl
 * @since 2026/12/30
 */
@Data
@FieldResource(value = "externalRecord", purpose = FieldResource.Purpose.UPDATE)
public class ExternalRecordEditDTO {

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

    /** 来源单号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSetter(nulls = Nulls.FAIL)
    @Size(max = 100, message = "来源单号最多 100 个字符")
    @Pattern(regexp = TEXT, message = "来源单号不能含换行或控制字符")
    private String docNo;

    /** 来源标题。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSetter(nulls = Nulls.FAIL)
    @Size(max = 120, message = "来源标题最多 120 个字符")
    @Pattern(regexp = TEXT, message = "来源标题不能含换行或控制字符")
    private String title;

    /** 来源办结时间。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSetter(nulls = Nulls.FAIL)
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

    /** 回传本地版本后按原下标更正已有列，不能与整组替换同时提交。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lines")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSetter(nulls = Nulls.FAIL)
    @Valid
    @Size(min = 1, max = 100, message = "应更正 1 至 100 行明细")
    private List<@NotNull(message = "更正明细中不能有空行") ExternalRecordLinePatchDTO> linePatches;
}
