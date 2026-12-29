package com.diluxue.diplus.boot.module.business.material.category.domain.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 物料分类编辑输入。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "materialCategory", purpose = FieldResource.Purpose.UPDATE)
public class MaterialCategoryUpdateDTO {
    /** 仅接收当前节点、版本和相对移动方向。 */
    @Data
    public static class Position {
        /** 节点标识。 */
        @SerializeAsString @NotNull @Positive
        private Long id;
        /** 打开时版本。 */
        @NotNull @jakarta.validation.constraints.PositiveOrZero
        private Integer version;
        /** 上移或下移一位。 */
        @NotNull @jakarta.validation.constraints.Pattern(regexp = "UP|DOWN")
        private String direction;
    }
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查主键")
    @Positive(message = "请检查主键")
    private Long id;

    /** 分类编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查分类编码", groups = FieldAccess.Update.class)
    @Size(max = 32, message = "请检查分类编码", groups = FieldAccess.Update.class)
    private String code;

    /** 分类名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查分类名称", groups = FieldAccess.Update.class)
    @Size(max = 100, message = "请检查分类名称", groups = FieldAccess.Update.class)
    private String name;

    /** 英文名。 */
    @Schema(description = "英文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "英文名最多 500 字符", groups = FieldAccess.Update.class)
    private String nameEn;

    /** 繁体中文名。 */
    @Schema(description = "繁体中文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "繁体中文名最多 500 字符", groups = FieldAccess.Update.class)
    private String nameTw;

    /** 越南语名。 */
    @Schema(description = "越南语名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "越南语名最多 500 字符", groups = FieldAccess.Update.class)
    private String nameVi;

    /** 日文名。 */
    @Schema(description = "日文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "日文名最多 500 字符", groups = FieldAccess.Update.class)
    private String nameJa;

    /** 分类合格线。 */
    @Schema(description = "分类合格线")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "分类合格线不能小于零", groups = FieldAccess.Update.class)
    private Integer qualifiedLine;

    /** 织法类型。 */
    @Schema(description = "织法类型")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 1, message = "织法类型无效", groups = FieldAccess.Update.class)
    @Max(value = 2, message = "织法类型无效", groups = FieldAccess.Update.class)
    private Integer weaveType;

    /** 检验时间（分钟）。 */
    @Schema(description = "检验时间（分钟）")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "检验时间（分钟）不能小于零", groups = FieldAccess.Update.class)
    private Integer inspectionMinutes;

    /** 需要备料。 */
    @Schema(description = "需要备料")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean readyMaterials;

    /** 按季度管理。 */
    @Schema(description = "按季度管理")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean seasonal;

    /** 异型钻。 */
    @Schema(description = "异型钻")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean fancyShape;

    /** 分码规则。 */
    @Schema(description = "分码规则")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "分码规则无效", groups = FieldAccess.Update.class)
    @Max(value = 3, message = "分码规则无效", groups = FieldAccess.Update.class)
    private Integer sizeRuleType;

    /** 上级分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查上级分类", groups = FieldAccess.Update.class)
    private Long parentId;

    /** 物料类型。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查物料类型", groups = FieldAccess.Update.class)
    @Positive(message = "请检查物料类型", groups = FieldAccess.Update.class)
    private Long kindId;

    /** 排序号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查排序号", groups = FieldAccess.Update.class)
    @PositiveOrZero(message = "请检查排序号", groups = FieldAccess.Update.class)
    private Integer sortOrder;

    /** 免检。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查免检", groups = FieldAccess.Update.class)
    private Boolean inspectionFree;

    /** 保质期（天）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查保质期（天）", groups = FieldAccess.Update.class)
    private Integer shelfLife;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 1000, message = "请检查备注", groups = FieldAccess.Update.class)
    private String remark;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查版本号")
    @PositiveOrZero(message = "请检查版本号")
    private Integer version;

    /**
     * 物料分类停用状态专用请求，禁止混入普通编辑字段。
     *
     * @author Codex
     * @since 2026/12/23
     */
    @Data
    @Schema(name = "MaterialCategoryStatus")
    public static class Status {

        /** 主键 ID。 */
        @Schema(description = "主键 ID")
        @SerializeAsString
        @NotNull(message = "主键 ID不能为空")
        @Positive(message = "主键 ID必须为正数")
        private Long id;

        /** 乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "乐观锁版本号不能为空")
        @PositiveOrZero(message = "乐观锁版本号不能小于零")
        private Integer version;

        /** 停用状态。 */
        @Schema(description = "停用状态")
        @NotNull(message = "目标状态不能为空")
        private Boolean disabledFlag;
    }
}
