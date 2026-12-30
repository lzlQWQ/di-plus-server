package com.diluxue.diplus.boot.module.business.externalrecord.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.deserializer.LongJsonDeserializer;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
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
import static com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine.TEXT;

/**
 * 管理端按本地记录和版本更正已办资料，来源身份、来源版本和撤回状态均由服务端读取。
 *
 * @author lzl
 * @since 2026/12/30
 */
@Data
@FieldResource(value = "externalRecord", purpose = FieldResource.Purpose.UPDATE)
public class ExternalRecordUpdateDTO {

    /** 当前模块内的本地已办记录主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @JsonDeserialize(using = LongJsonDeserializer.class)
    @NotNull(message = "请选择已办记录")
    @Positive(message = "已办记录主键无效")
    private Long id;

    /** 打开详情时的本地版本，首次接收为零。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请重新打开已办记录")
    @JsonDeserialize(using = ExternalRecordIntegerDeserializer.class)
    @PositiveOrZero(message = "已办记录版本无效")
    private Integer version;

    /** 来源单号，收款账户只允许使用回执编号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(groups = FieldAccess.Update.class, message = "来源单号不能为空")
    @Size(max = 100, groups = FieldAccess.Update.class, message = "来源单号最多 100 个字符")
    @Pattern(regexp = TEXT, groups = FieldAccess.Update.class, message = "来源单号不能含换行或控制字符")
    private String docNo;

    /** 来源标题，收款账户回执使用固定标题。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(groups = FieldAccess.Update.class, message = "来源标题不能为空")
    @Size(max = 120, groups = FieldAccess.Update.class, message = "来源标题最多 120 个字符")
    @Pattern(regexp = TEXT, groups = FieldAccess.Update.class, message = "来源标题不能含换行或控制字符")
    private String title;

    /** 办结时间必须为不晚于当前时刻的整秒。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull(groups = FieldAccess.Update.class, message = "办结时间不能为空")
    @PastOrPresent(groups = FieldAccess.Update.class, message = "办结时间不能晚于当前时间")
    private LocalDateTime completedAt;

    /** 显式空串清空关联单号，省略保留此前值。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull(groups = FieldAccess.Update.class, message = "清空关联单号请提交空字符串")
    @Size(max = 100, groups = FieldAccess.Update.class, message = "关联单号最多 100 个字符")
    @Pattern(regexp = TEXT, groups = FieldAccess.Update.class, message = "关联单号不能含换行或控制字符")
    private String referenceNo;

    /** 明细按组提交，行字段仍由原协议逐行校验。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    @NotNull(groups = FieldAccess.Update.class, message = "清空明细请提交空数组")
    @Size(max = 100, message = "来源明细最多 100 行")
    private List<@NotNull(message = "来源明细中不能有空行") ExternalRecordLine> lines;

    /** 已有行按实际列更正，不能与整组替换同时提交。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lines")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Valid
    @NotNull(groups = FieldAccess.Update.class, message = "请选择要修改的明细")
    @Size(min = 1, max = 100, message = "应更正 1 至 100 行明细")
    private List<@NotNull(message = "更正明细中不能有空行") ExternalRecordLinePatchDTO> linePatches;
}
