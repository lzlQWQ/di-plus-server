package com.diluxue.diplus.boot.module.business.srm.score.domain.dto;

import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreCenter;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 评分送审输入，项目标准由服务端确定。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmScoreCreate", purpose = FieldResource.Purpose.CREATE)
public class SrmScoreAddDTO {
    /** 供货组合。 */
    @NotNull @Positive
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long relationId;

    /** 版本。 */
    @NotNull @PositiveOrZero
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;

    /** 规则版本。 */
    @NotNull @Positive
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long ruleId;

    /** 评分中心，见 {@link SrmScoreCenter}。 */
    @NotNull @Pattern(regexp = "DEV|SUPPLY")
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String center;

    /** 评价备注。 */
    @Size(max = 1000)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;

    /** 评分项目。 */
    @NotNull @Size(min = 1, max = 6) @Valid
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull SrmScoreItemAddDTO> items;

    /** 主表扩展。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
}
