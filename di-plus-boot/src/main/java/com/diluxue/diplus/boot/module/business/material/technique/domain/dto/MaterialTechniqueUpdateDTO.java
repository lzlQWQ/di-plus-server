package com.diluxue.diplus.boot.module.business.material.technique.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 面料工艺目录增量编辑。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@FieldResource(value = "materialTechnique", purpose = FieldResource.Purpose.UPDATE)
public class MaterialTechniqueUpdateDTO {

    /** 目录主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @Positive
    private Long id;

    /** 操作前版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;

    /** 编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 50, groups = FieldAccess.Update.class)
    private String code;

    /** 名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 120, groups = FieldAccess.Update.class)
    private String name;

    /** 英文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, groups = FieldAccess.Update.class)
    private String nameEn;

    /** 通用名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, groups = FieldAccess.Update.class)
    private String commonName;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;

    /** 按发布版本提交的动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /**
     * 删除精确的单个版本，不允许混入修改字段。
     * @author Codex
     * @since 2026/12/31
     */
    @Data
    public static class Action {
        /** 目录主键。 */
        @SerializeAsString
        @NotNull
        @Positive
        private Long id;

        /** 操作前版本。 */
        @NotNull
        @PositiveOrZero
        private Integer version;
    }
}
