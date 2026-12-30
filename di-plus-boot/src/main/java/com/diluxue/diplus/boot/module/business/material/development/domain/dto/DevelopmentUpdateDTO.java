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
import com.diluxue.diplus.base.common.permission.FieldAccess;

/**
 * 面料开发单编辑。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "materialDevelopment", purpose = FieldResource.Purpose.UPDATE)
public class DevelopmentUpdateDTO {
    /** 开发单主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull
    @Positive
    private Long id;
    /** 原单版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;
    /** 开发面料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 120, groups = FieldAccess.Update.class)
    private String name;
    /** 开单日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "fillDate")
    @NotNull(groups = FieldAccess.Update.class)
    private LocalDate fillDate;
    /** 关联面料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    @SerializeAsString
    @Positive(groups = FieldAccess.Update.class)
    private Long materialId;
    /** 预览时读取的面料版本，提交时再以受控档案锁复核。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @PositiveOrZero
    private Integer materialVersion;
    /** 仅支持草稿原行动态值，省略保留全部明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty
    @Size(min = 1, max = 100)
    private List<@NotNull @Valid DevelopmentLineUpdateDTO> lines;
    /** 材质成分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "composition")
    @Size(max = 200, groups = FieldAccess.Update.class)
    private String composition;
    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "spec")
    @Size(max = 100, groups = FieldAccess.Update.class)
    private String spec;
    /** 纱支。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "yarnCount")
    @Size(max = 80, groups = FieldAccess.Update.class)
    private String yarnCount;
    /** 密度。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "density")
    @Size(max = 80, groups = FieldAccess.Update.class)
    private String density;
    /** 克重说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "weight")
    @Size(max = 80, groups = FieldAccess.Update.class)
    private String weight;
    /** 工艺要求。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "technique")
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String technique;
    /** 开发需求。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "demand")
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String demand;
    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;
    /** 授权扩展字段值。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;
}
