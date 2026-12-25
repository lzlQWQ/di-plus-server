package com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 尺寸部位分类新增请求参数。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProductArchiveEnums.RESOURCE_SIZE_PART_CATEGORY, purpose = FieldResource.Purpose.CREATE)
public class ProductSizePartCategoryAddDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 上级分类 ID（0 或留空建顶级）。 */
    @Schema(description = "上级分类 ID（0 为顶级）")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "上级分类 ID 不能小于 0")
    private Long parentId;

    /** 分类编码（留空自动发 ZC 码）。 */
    @Schema(description = "分类编码（留空自动生成 ZC 编号）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "分类编码最多 50 字符")
    private String code;

    /** 分类名称（同上级唯一必填）。 */
    @Schema(description = "分类名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "分类名称不能为空")
    @Size(max = 100, message = "分类名称最多 100 字符")
    private String name;

    /** 关联尺码组 ID（可选，新建须为启用态）。 */
    @Schema(description = "关联尺码组 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "尺码组 ID 必须为正数")
    private Long sizeGroupId;

    /** 基准尺码 ID（可选，须归属所绑尺码组且为启用态）。 */
    @Schema(description = "基准尺码 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "基准尺码 ID 必须为正数")
    private Long baseSizeId;

    /**
     * 是否开启明细跳码（0 否、1 是，默认 0）。
     *
     * @see ProductArchiveEnums#FLAG_NO
     * @see ProductArchiveEnums#FLAG_YES
     */
    @Schema(description = "是否开启明细跳码：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "是否开启明细跳码取值不合法")
    @Max(value = 1, message = "是否开启明细跳码取值不合法")
    private Integer detailSkipFlag;

    /** 正面测量示意图受保护文件 ID。 */
    @Schema(description = "正面测量示意图文件 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "正面测量示意图文件 ID 必须为正数")
    private Long frontImageFileId;

    /** 背面测量示意图受保护文件 ID。 */
    @Schema(description = "背面测量示意图文件 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "背面测量示意图文件 ID 必须为正数")
    private Long backImageFileId;

    /** 同级排序号（留空取同级最大加 1）。 */
    @Schema(description = "排序号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Min(value = 0, message = "排序号不能小于 0")
    private Integer sortOrder;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "备注最多 500 字符")
    private String remark;
}
