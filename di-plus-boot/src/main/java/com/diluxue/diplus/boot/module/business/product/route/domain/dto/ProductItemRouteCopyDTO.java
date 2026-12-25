package com.diluxue.diplus.boot.module.business.product.route.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 复制工艺路线请求参数（{@code POST /admin/product/item-route/copy}）。
 *
 * <p>支持从源款号向目标款号执行追加复制或覆盖复制；源款与目标款均须在当前用户
 * {@code PRODUCT_ITEM} 数据范围内。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductItemRouteCopyDTO {

    /** 来源款号主键 ID。 */
    @Schema(description = "源款号 ID")
    @SerializeAsString
    @NotNull(message = "源款号 ID 不能为空")
    @Positive(message = "源款号 ID 必须为正数")
    private Long sourceItemId;

    /** 目标款号主键 ID。 */
    @Schema(description = "目标款号 ID")
    @SerializeAsString
    @NotNull(message = "目标款号 ID 不能为空")
    @Positive(message = "目标款号 ID 必须为正数")
    private Long targetItemId;

    /** 目标款工艺路线审核头期望乐观锁版本号（尚未建头时为 0）。 */
    @Schema(description = "目标款审核头乐观锁版本号")
    @NotNull(message = "目标款审核头版本号不能为空")
    @PositiveOrZero(message = "目标款审核头版本号不能小于 0")
    private Integer targetHeaderVersion;

    /** 是否覆盖目标款既有工艺路线（true 覆盖、false 追加）。 */
    @Schema(description = "是否覆盖目标款既有路线")
    @NotNull(message = "复制模式不能为空")
    private Boolean coverFlag;
}
