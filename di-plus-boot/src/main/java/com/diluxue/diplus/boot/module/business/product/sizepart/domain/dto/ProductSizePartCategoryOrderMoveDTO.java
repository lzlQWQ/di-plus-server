package com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 尺寸部位分类同级调序请求参数。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductSizePartCategoryOrderMoveDTO {

    /** 分类主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @NotNull(message = "尺寸部位分类 ID 不能为空")
    @Positive(message = "尺寸部位分类 ID 必须为正数")
    private Long id;

    /** 调序方向（UP 上移，DOWN 下移）。 */
    @Schema(description = "移动方向：UP 或 DOWN")
    @NotBlank(message = "移动方向不能为空")
    private String direction;

    /** 期望乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;
}
