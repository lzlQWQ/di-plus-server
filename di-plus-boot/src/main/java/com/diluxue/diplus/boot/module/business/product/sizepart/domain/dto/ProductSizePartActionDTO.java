package com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 尺寸部位档案带版本批量动作请求参数（承载汇总独立删除、批量启停与跨分类移动）。
 *
 * <p>主类承载带版本批量删除；静态内部类 {@link Status} 承载批量启停；{@link Move} 承载跨分类移动。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductSizePartActionDTO {

    /** 待操作尺寸部位定位项列表（1–200 条）。 */
    @Schema(description = "带版本的记录定位列表")
    @Valid
    @NotEmpty(message = "请至少选择一条尺寸部位记录")
    @Size(max = ProductArchiveEnums.MAX_BATCH_SIZE, message = "单次批量操作最多支持 200 条记录")
    private List<Item> items;

    /**
     * 单条带版本定位项。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class Item {

        /** 尺寸部位主键 ID。 */
        @Schema(description = "主键 ID")
        @SerializeAsString
        @NotNull(message = "尺寸部位 ID 不能为空")
        @Positive(message = "尺寸部位 ID 必须为正数")
        private Long id;

        /** 期望乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "版本号不能为空")
        @PositiveOrZero(message = "版本号不能小于 0")
        private Integer version;
    }

    /**
     * 尺寸部位批量启停请求参数。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class Status {

        /** 待启停尺寸部位定位项列表（1–200 条）。 */
        @Schema(description = "带版本的记录定位列表")
        @Valid
        @NotEmpty(message = "请至少选择一条尺寸部位记录")
        @Size(max = ProductArchiveEnums.MAX_BATCH_SIZE, message = "单次批量操作最多支持 200 条记录")
        private List<Item> items;

        /**
         * 目标启停状态（0 停用、1 启用）。
         *
         * @see ProductArchiveEnums.EnableStatus
         */
        @Schema(description = "目标状态：0停用、1启用")
        @NotNull(message = "目标状态不能为空")
        @CheckEnum(value = ProductArchiveEnums.EnableStatus.class, message = "启用状态取值不合法")
        private Integer status;
    }

    /**
     * 尺寸部位带版本批量跨分类移动请求参数。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class Move {

        /** 待移动尺寸部位定位项列表（1–200 条）。 */
        @Schema(description = "带版本的记录定位列表")
        @Valid
        @NotEmpty(message = "请至少选择一条尺寸部位记录")
        @Size(max = ProductArchiveEnums.MAX_BATCH_SIZE, message = "单次批量操作最多支持 200 条记录")
        private List<Item> items;

        /** 目标尺寸部位分类 ID。 */
        @Schema(description = "目标尺寸部位分类 ID")
        @SerializeAsString
        @NotNull(message = "目标分类不能为空")
        @Positive(message = "目标分类 ID 必须为正数")
        private Long targetCategoryId;
    }
}
