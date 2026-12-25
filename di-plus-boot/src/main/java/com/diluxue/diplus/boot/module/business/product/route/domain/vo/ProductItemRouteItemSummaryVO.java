package com.diluxue.diplus.boot.module.business.product.route.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 款工艺路线左侧款号摘要视图对象。
 *
 * <p>继承 {@code PRODUCT_ITEM} 数据范围，款号信息复用 {@code productItem} 与 {@code productCategory}
 * 查看权，审核状态复用 {@code productItemRoute.checkState} 查看权。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(purpose = FieldResource.Purpose.OUTPUT)
public class ProductItemRouteItemSummaryVO {

    /** 款号主键 ID（不单独受字段权限控制）。 */
    @Schema(description = "款号主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 款号编码（跨资源复用 {@code productItem.code} 查看权）。 */
    @Schema(description = "款号编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productItem", value = "code")
    private String code;

    /** 款名（跨资源复用 {@code productItem.name} 查看权）。 */
    @Schema(description = "款名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productItem", value = "name")
    private String name;

    /** 款号分类 ID（跨资源复用 {@code productItem.categoryId} 查看权）。 */
    @Schema(description = "款号分类 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productItem", value = "categoryId")
    private Long categoryId;

    /** 款号分类名称（跨资源复用 {@code productCategory.name} 查看权）。 */
    @Schema(description = "款号分类名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productCategory", value = "name")
    private String categoryName;

    /** 套装标记（跨资源复用 {@code productItem.setFlag} 查看权）。 */
    @Schema(description = "是否套装")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "productItem", value = "setFlag")
    private Boolean setFlag;

    /** 当前款号下有效工艺路线条数（聚合统计计数，不单独受控）。 */
    @Schema(description = "工艺路线条数")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer routeCount;

    /**
     * 当前款工艺路线审核状态（0 未审核、1 已审核；复用 {@code productItemRoute.checkState} 查看权）。
     *
     * @see ProductArchiveEnums.RouteCheckState
     */
    @Schema(description = "工艺路线审核状态：0未审核、1已审核")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = ProductArchiveEnums.RESOURCE_ITEM_ROUTE, value = "checkState")
    private Integer routeCheckState;
}
