package com.diluxue.diplus.boot.module.business.product.sizepart.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 尺寸部位单分类动态尺码矩阵视图对象。
 *
 * <p>聚合返回分类配置（含尺码组、基准尺码、明细跳码开关与正背面图）、
 * 有序启用尺码列定义（跨资源沿用 {@code productSize} 查看权）以及该分类下的尺寸部位行与尺码明细。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductSizePartMatrixVO {

    /** 当前选中尺寸部位分类详情与配置。 */
    @Schema(description = "分类配置信息")
    private ProductSizePartCategoryVO category;

    /** 所属尺码组下的有序启用尺码列定义列表。 */
    @Schema(description = "有序启用尺码列列表")
    private List<SizeColumnVO> sizes;

    /** 当前分类下的尺寸部位行列表（按 sort_order ASC, create_time DESC, id DESC 排序）。 */
    @Schema(description = "尺寸部位矩阵行列表")
    private List<ProductSizePartVO> rows;

    /**
     * 动态矩阵尺码列定义视图（跨资源复用 {@code productSize} 查看权）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    @FieldResource(value = "productSize", purpose = FieldResource.Purpose.OUTPUT)
    public static class SizeColumnVO {

        /** 尺码主键 ID。 */
        @Schema(description = "尺码 ID")
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long sizeId;

        /** 尺码编码（沿用 {@code productSize.code} 查看权）。 */
        @Schema(description = "尺码编码")
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String code;

        /** 尺码名称（沿用 {@code productSize.name} 查看权）。 */
        @Schema(description = "尺码名称")
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String name;

        /** 尺码排序号（沿用 {@code productSize.sortOrder} 查看权）。 */
        @Schema(description = "尺码排序号")
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private Integer sortOrder;
    }
}
