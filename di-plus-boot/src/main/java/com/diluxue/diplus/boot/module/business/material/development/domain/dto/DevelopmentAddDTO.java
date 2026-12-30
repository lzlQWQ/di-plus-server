package com.diluxue.diplus.boot.module.business.material.development.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import java.time.LocalDate;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.util.List;
import java.util.Map;
import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

/**
 * 面料开发单新增。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "materialDevelopmentCreate", purpose = FieldResource.Purpose.CREATE)
public class DevelopmentAddDTO {
    /** 开发面料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name", requiredOnCreate = true)
    @NotBlank
    @Size(max = 120)
    private String name;
    /** 开单日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "fillDate", requiredOnCreate = true)
    @NotNull
    private LocalDate fillDate;
    /** 关联面料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    @SerializeAsString
    @Positive
    private Long materialId;
    /** 仅用于核对刚预览的面料版本，未选择带入时兼容历史调用。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @PositiveOrZero
    private Integer materialVersion;
    /** 显式勾选的待开发临时料，省略沿用手工单头。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(min = 1, max = 100)
    private List<@NotNull @Valid DevelopmentLineAddDTO> lines;
    /** 材质成分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "composition")
    @Size(max = 200)
    private String composition;
    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "spec")
    @Size(max = 100)
    private String spec;
    /** 纱支。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "yarnCount")
    @Size(max = 80)
    private String yarnCount;
    /** 密度。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "density")
    @Size(max = 80)
    private String density;
    /** 克重说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "weight")
    @Size(max = 80)
    private String weight;
    /** 工艺要求。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "technique")
    @Size(max = 500)
    private String technique;
    /** 开发需求。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "demand")
    @Size(max = 500)
    private String demand;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    @Size(max = 500)
    private String remark;
    /** 授权扩展字段值。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;
}
