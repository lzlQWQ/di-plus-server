package com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 尺寸部位分类单条删除与跨级移动请求参数。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductSizePartCategoryActionDTO {

    /** 分类主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @NotNull(message = "尺寸部位分类 ID 不能为空")
    @Positive(message = "尺寸部位分类 ID 必须为正数")
    private Long id;

    /** 期望乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /**
     * 尺寸部位分类跨级移动请求参数。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class Move {

        /** 分类主键 ID。 */
        @Schema(description = "主键 ID")
        @SerializeAsString
        @NotNull(message = "尺寸部位分类 ID 不能为空")
        @Positive(message = "尺寸部位分类 ID 必须为正数")
        private Long id;

        /** 目标上级分类 ID（0 或留空移至顶级）。 */
        @Schema(description = "目标上级分类 ID（0 为顶级）")
        @SerializeAsString
        @PositiveOrZero(message = "目标上级分类 ID 不能小于 0")
        private Long targetParentId;

        /** 期望乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "版本号不能为空")
        @PositiveOrZero(message = "版本号不能小于 0")
        private Integer version;
    }
}
