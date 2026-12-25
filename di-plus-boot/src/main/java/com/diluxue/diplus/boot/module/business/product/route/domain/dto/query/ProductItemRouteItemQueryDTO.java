package com.diluxue.diplus.boot.module.business.product.route.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 款工艺路线左侧款号摘要列表分页查询参数。
 *
 * <p>表头筛选与排序复用 {@code productItem} 资源查看权，并在服务层额外校验跨资源
 * {@code productCategory.name} 查看权，同时继承 {@code PRODUCT_ITEM} 数据权限范围。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(
        resource = "productItem",
        value = {
                "code",
                "name",
                "categoryName:categoryId",
                "setFlag"
        }
)
public class ProductItemRouteItemQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 款号编码模糊筛选。 */
    @Schema(description = "款号编码")
    @Size(max = 100, message = "款号编码最多 100 字符")
    private String code;

    /** 款名模糊筛选。 */
    @Schema(description = "款名")
    @Size(max = 200, message = "款名最多 200 字符")
    private String name;

    /** 款号分类 ID 精确筛选。 */
    @Schema(description = "款号分类 ID")
    @SerializeAsString
    @Positive(message = "款号分类 ID 必须为正数")
    private Long categoryId;

    /** 是否仅筛选存在未设工价路线的款号。 */
    @Schema(description = "仅看未设工价路线款号")
    private Boolean noPriceOnly;
}
