package com.diluxue.diplus.boot.module.business.product.category.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 款号分类编辑参数。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@FieldResource(value = "productCategory", purpose = FieldResource.Purpose.UPDATE)
public class ProductCategoryUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "主键 ID不能为空")
    @Positive(message = "主键 ID必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "乐观锁版本号不能为空")
    @PositiveOrZero(message = "乐观锁版本号不能小于零")
    private Integer version;

    /** 父分类 ID，根节点为空。 */
    @Schema(description = "父分类 ID，根节点为空")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "父分类 ID 必须为正数，根节点请留空", groups = FieldAccess.Update.class)
    private Long parentId;

    /** 分类编码。 */
    @Schema(description = "分类编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "分类编码不能为空", groups = FieldAccess.Update.class)
    @Size(max = 64, message = "分类编码最多 64 字符", groups = FieldAccess.Update.class)
    private String code;

    /** 分类名称。 */
    @Schema(description = "分类名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "分类名称不能为空", groups = FieldAccess.Update.class)
    @Size(max = 160, message = "分类名称最多 160 字符", groups = FieldAccess.Update.class)
    private String name;

    /** 英文简称。 */
    @Schema(description = "英文简称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "英文简称最多 50 字符", groups = FieldAccess.Update.class)
    private String nameEnAbbr;

    /** 行业编码。 */
    @Schema(description = "行业编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 20, message = "行业编码最多 20 字符", groups = FieldAccess.Update.class)
    private String industryCode;

    /** 执行标准。 */
    @Schema(description = "执行标准")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "执行标准最多 50 字符", groups = FieldAccess.Update.class)
    private String standard;

    /** 是否定制。 */
    @Schema(description = "是否定制")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private Boolean customized;

    /** 英文名。 */
    @Schema(description = "英文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "英文名最多 200 字符", groups = FieldAccess.Update.class)
    private String nameEn;

    /** 繁体中文名。 */
    @Schema(description = "繁体中文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "繁体中文名最多 200 字符", groups = FieldAccess.Update.class)
    private String nameTw;

    /** 越南语名。 */
    @Schema(description = "越南语名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "越南语名最多 200 字符", groups = FieldAccess.Update.class)
    private String nameVi;

    /** 日文名。 */
    @Schema(description = "日文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "日文名最多 200 字符", groups = FieldAccess.Update.class)
    private String nameJa;

    /** 排序号。 */
    @Schema(description = "排序号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "排序号不能为空", groups = FieldAccess.Update.class)
    @PositiveOrZero(message = "排序号不能小于零", groups = FieldAccess.Update.class)
    private Integer sortOrder;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 1000, message = "备注最多 1000 字符", groups = FieldAccess.Update.class)
    private String remark;

    /**
     * 款号分类方向专用请求，禁止混入普通编辑字段。
     *
     * @author Codex
     * @since 2026/12/22
     */
    @Data
    @Schema(name = "ProductCategoryPosition")
    public static class Position {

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

        /** 方向。 */
        @Schema(description = "方向")
        @NotBlank(message = "方向不能为空")
        @Pattern(regexp = "up|down", message = "方向仅支持 up 或 down")
        private String direction;
    }
}
