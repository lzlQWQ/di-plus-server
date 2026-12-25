package com.diluxue.diplus.boot.module.business.product.route.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 款工艺路线整款详情聚合视图对象。
 *
 * <p>同时服务于独立菜单右侧维护区与款号档案详情「款工艺路线」页签，
 * 聚合款号基础展示信息、审核头、路线明细行以及按 {@code productItem.parts} 与 {@code productItem.colors}
 * 授权裁剪后的本款子款候选与本款款色候选。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(purpose = FieldResource.Purpose.OUTPUT)
public class ProductItemRouteDetailVO {

    /** 所属款号主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "所属款号 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long itemId;

    /** 款号编码（跨资源复用 {@code productItem.code} 查看权）。 */
    @Schema(description = "款号编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productItem", value = "code")
    private String itemCode;

    /** 款名（跨资源复用 {@code productItem.name} 查看权）。 */
    @Schema(description = "款名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productItem", value = "name")
    private String itemName;

    /** 套装标记（跨资源复用 {@code productItem.setFlag} 查看权）。 */
    @Schema(description = "是否套装")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productItem", value = "setFlag")
    private Boolean setFlag;

    /** 款工艺路线聚合审核头视图（内部属性按 {@code productItemRoute} 独立过滤）。 */
    @Schema(description = "审核头信息")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private ProductItemRouteHeaderVO header;

    /** 款工艺路线明细行有序列表（元素内部属性按 {@code productItemRoute} 独立过滤）。 */
    @Schema(description = "工艺路线明细列表")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private List<ProductItemRouteVO> routes;

    /** 本款有效子款候选（按 {@code productItem.parts}、{@code productItemRoute.subItemId} 与父子款范围裁剪）。 */
    @Schema(description = "本款子款候选列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productItem", value = "parts")
    private List<SubItemOptionVO> subItemOptions;

    /** 本款有效款色候选（按 {@code productItem.colors} 与 {@code productItemRoute.colorIds} 裁剪，不依赖 {@code productColor}）。 */
    @Schema(description = "本款成衣颜色候选列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productItem", value = "colors")
    private List<ColorOptionVO> colorOptions;

    /**
     * 本款套装子款候选项（编码与名称沿用 {@code productItem} 查看权）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    @FieldResource(value = "productItem", purpose = FieldResource.Purpose.OUTPUT)
    public static class SubItemOptionVO {

        /** 子款号主键 ID。 */
        @Schema(description = "子款号 ID")
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Long id;

        /** 子款号编码（沿用 {@code productItem.code} 查看权）。 */
        @Schema(description = "子款号编码")
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String code;

        /** 子款号名称（沿用 {@code productItem.name} 查看权）。 */
        @Schema(description = "子款号名称")
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        private String name;
    }

    /**
     * 本款成衣颜色候选项（映射 {@code product_item_color}，整表受 {@code productItem.colors} 控制）。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class ColorOptionVO {

        /** 本款款色主键 ID（{@code product_item_color.id}）。 */
        @Schema(description = "款色 ID")
        @SerializeAsString
        private Long id;

        /** 本款色号（{@code product_item_color.code}）。 */
        @Schema(description = "本款色号")
        private String code;

        /** 本款色名（{@code product_item_color.name}）。 */
        @Schema(description = "本款色名")
        private String name;
    }
}
