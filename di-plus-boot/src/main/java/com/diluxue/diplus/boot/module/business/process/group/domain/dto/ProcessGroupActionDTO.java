package com.diluxue.diplus.boot.module.business.process.group.domain.dto;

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
 * 工序组批量删除请求参数（{@code DELETE /admin/process/group}）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessGroupActionDTO {

    /** 待删除工序组定位与乐观锁版本号列表（1–200 条，批内主键不可重复）。 */
    @Schema(description = "目标工序组定位列表")
    @NotEmpty(message = "请选择要删除的工序组")
    @Size(max = ProcessEnums.MAX_BATCH_SIZE, message = "单次最多删除 200 条工序组")
    @Valid
    private List<@NotNull(message = "目标工序组定位不能为空") Item> items;

    /**
     * 单条工序组定位与版本号。
     *
     * @author lzl
     * @since 2026/12/24
     */
    @Data
    public static class Item {

        /** 工序组主键 ID。 */
        @Schema(description = "工序组主键 ID")
        @SerializeAsString
        @NotNull(message = "工序组 ID 不能为空")
        @Positive(message = "工序组 ID 必须为正数")
        private Long id;

        /** 工序组乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "版本号不能为空")
        @PositiveOrZero(message = "版本号不能小于 0")
        private Integer version;
    }
}
