package com.diluxue.diplus.boot.module.business.material.gallery.category.domain.dto;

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
 * 材质分类增量编辑。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@FieldResource(value = "materialGalleryCategory", purpose = FieldResource.Purpose.UPDATE)
public class MaterialGalleryCategoryUpdateDTO {

    /** 档案主键。 */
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

    /** 上级分类的真实主键。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class)
    private Long parentId;

    /** 分类编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 50, groups = FieldAccess.Update.class)
    private String code;

    /** 分类名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 120, groups = FieldAccess.Update.class)
    private String name;

    /** 排序。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(groups = FieldAccess.Update.class)
    private Integer sortOrder;

    /** 本次上传的受保护图片主键。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class)
    private Long picture;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;

    /** 选择或更换上级分类时，提交对应分类的原版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @PositiveOrZero
    private Integer parentVersion;

    /** 按发布版本提交的动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /**
     * 按精确版本执行操作，不允许混入修改字段。
     * @author Codex
     * @since 2026/12/31
     */
    @Data
    public static class Action {
        /** 档案主键。 */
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
