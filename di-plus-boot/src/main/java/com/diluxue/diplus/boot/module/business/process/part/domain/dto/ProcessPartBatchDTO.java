package com.diluxue.diplus.boot.module.business.process.part.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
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
 * 部位档案批量启停与批量删除共用定位参数。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessPartBatchDTO {

    /** 目标部位定位与版本号列表（1–200 条，批内主键不可重复）。 */
    @Schema(description = "目标部位定位列表")
    @NotEmpty(message = "请选择要操作的部位")
    @Size(max = ProcessEnums.MAX_BATCH_SIZE, message = "单次最多操作 200 条部位")
    @Valid
    private List<@NotNull(message = "目标部位定位不能为空") Item> items;

    /**
     * 单条部位乐观锁定位项。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class Item {

        /** 部位主键 ID。 */
        @Schema(description = "部位主键 ID")
        @SerializeAsString
        @NotNull(message = "部位 ID 不能为空")
        @Positive(message = "部位 ID 必须为正数")
        private Long id;

        /** 部位乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "版本号不能为空")
        @PositiveOrZero(message = "版本号不能小于 0")
        private Integer version;
    }
}
