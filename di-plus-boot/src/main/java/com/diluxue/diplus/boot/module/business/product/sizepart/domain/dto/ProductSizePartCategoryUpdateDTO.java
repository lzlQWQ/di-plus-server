package com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 尺寸部位分类编辑请求参数。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, purpose = FieldResource.Purpose.UPDATE)
public class ProductSizePartCategoryUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 分类主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "尺寸部位分类 ID 不能为空")
    @Positive(message = "尺寸部位分类 ID 必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /** 上级分类 ID（0 表示顶级）。 */
    @Schema(description = "上级分类 ID（0 为顶级）")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(groups = FieldAccess.Update.class, message = "上级分类 ID 不能小于 0")
    private Long parentId;

    /** 分类编码（按字段权限修改，不可清空）。 */
    @Schema(description = "分类编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "分类编码不能为空")
    @Size(groups = FieldAccess.Update.class, max = 50, message = "分类编码最多 50 字符")
    private String code;

    /** 分类名称（同上级唯一）。 */
    @Schema(description = "分类名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class, message = "分类名称不能为空")
    @Size(groups = FieldAccess.Update.class, max = 100, message = "分类名称最多 100 字符")
    private String name;

    /** 关联尺码组 ID（更换或清空将触发 D01 权限校验与尺码明细清空）。 */
    @Schema(description = "关联尺码组 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "尺码组 ID 必须为正数")
    private Long sizeGroupId;

    /** 基准尺码 ID。 */
    @Schema(description = "基准尺码 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "基准尺码 ID 必须为正数")
    private Long baseSizeId;

    /**
     * 是否开启明细跳码（0 否、1 是）。
     *
     * @see ProductArchiveEnums#FLAG_NO
     * @see ProductArchiveEnums#FLAG_YES
     */
    @Schema(description = "是否开启明细跳码：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "是否开启明细跳码取值不合法")
    @Max(groups = FieldAccess.Update.class, value = 1, message = "是否开启明细跳码取值不合法")
    private Integer detailSkipFlag;

    /** 正面测量示意图受保护文件 ID。 */
    @Schema(description = "正面测量示意图文件 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "正面测量示意图文件 ID 必须为正数")
    private Long frontImageFileId;

    /** 背面测量示意图受保护文件 ID。 */
    @Schema(description = "背面测量示意图文件 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class, message = "背面测量示意图文件 ID 必须为正数")
    private Long backImageFileId;

    /** 同级排序号。 */
    @Schema(description = "排序号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(groups = FieldAccess.Update.class, value = 0, message = "排序号不能小于 0")
    private Integer sortOrder;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(groups = FieldAccess.Update.class, max = 500, message = "备注最多 500 字符")
    private String remark;
}
