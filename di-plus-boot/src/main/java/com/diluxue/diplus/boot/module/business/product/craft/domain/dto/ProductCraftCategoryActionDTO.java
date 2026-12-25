package com.diluxue.diplus.boot.module.business.product.craft.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 工艺说明分类跨级移动与单条删除请求参数。
 *
 * <p>主类承载单条带版本定位（用于单条删除），静态内部类 {@link Move} 承载跨级移动参数。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductCraftCategoryActionDTO {

    /** 分类主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @NotNull(message = "工艺说明分类 ID 不能为空")
    @Positive(message = "工艺说明分类 ID 必须为正数")
    private Long id;

    /** 期望乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /**
     * 工艺说明分类跨级移动请求参数。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class Move {

        /** 分类主键 ID。 */
        @Schema(description = "主键 ID")
        @SerializeAsString
        @NotNull(message = "工艺说明分类 ID 不能为空")
        @Positive(message = "工艺说明分类 ID 必须为正数")
        private Long id;

        /** 目标上级分类 ID（0 或留空表示移至顶级）。 */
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
