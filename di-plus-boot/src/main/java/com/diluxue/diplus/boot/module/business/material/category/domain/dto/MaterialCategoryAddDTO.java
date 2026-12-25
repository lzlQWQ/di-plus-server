package com.diluxue.diplus.boot.module.business.material.category.domain.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 物料分类新增输入。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "materialCategory", purpose = FieldResource.Purpose.CREATE)
public class MaterialCategoryAddDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 分类编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 32, message = "请检查分类编码")
    private String code;

    /** 分类名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "请检查分类名称")
    @Size(max = 100, message = "请检查分类名称")
    private String name;

    /** 英文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "英文名最多 500 字符")
    private String nameEn;

    /** 繁体中文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "繁体中文名最多 500 字符")
    private String nameTw;

    /** 越南语名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "越南语名最多 500 字符")
    private String nameVi;

    /** 日文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "日文名最多 500 字符")
    private String nameJa;

    /** 分类合格线。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "分类合格线不能小于零")
    private Integer qualifiedLine;

    /** 织法类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 1, message = "织法类型无效")
    @Max(value = 2, message = "织法类型无效")
    private Integer weaveType;

    /** 检验时间（分钟）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "检验时间（分钟）不能小于零")
    private Integer inspectionMinutes;

    /** 需要备料。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean readyMaterials;

    /** 按季度管理。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean seasonal;

    /** 异型钻。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean fancyShape;

    /** 分码规则。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "分码规则无效")
    @Max(value = 3, message = "分码规则无效")
    private Integer sizeRuleType;

    /** 上级分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查上级分类")
    private Long parentId;

    /** 物料类型。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请检查物料类型")
    @Positive(message = "请检查物料类型")
    private Long kindId;

    /** 排序号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查排序号")
    private Integer sortOrder;

    /** 免检。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean inspectionFree;

    /** 保质期（天）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查保质期（天）")
    private Integer shelfLife;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 1000, message = "请检查备注")
    private String remark;
}
