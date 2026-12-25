package com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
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
 * 套装部位档案带版本批量定位请求参数（供单条或批量删除使用）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductSuitPartBatchVersionDTO {

    /** 待操作记录定位项列表（单批 1–200 条）。 */
    @Schema(description = "带版本的记录定位列表")
    @Valid
    @NotEmpty(message = "请至少选择一条套装部位记录")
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

        /** 套装部位主键 ID。 */
        @Schema(description = "主键 ID")
        @SerializeAsString
        @NotNull(message = "套装部位 ID 不能为空")
        @Positive(message = "套装部位 ID 必须为正数")
        private Long id;

        /** 期望乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "版本号不能为空")
        @PositiveOrZero(message = "版本号不能小于 0")
        private Integer version;
    }
}
