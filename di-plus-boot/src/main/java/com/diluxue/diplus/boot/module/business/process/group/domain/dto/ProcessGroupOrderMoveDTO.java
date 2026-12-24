package com.diluxue.diplus.boot.module.business.process.group.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.query.ProcessGroupQueryDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 工序组同级上下移调序请求参数（{@code PUT /admin/process/group/move-order}）。
 *
 * <p>仅在默认排序（无自定义表头排序、无筛选条件）下开放；支持携带当前行与可选相邻行版本号校验。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessGroupOrderMoveDTO {

    /** 当前执行上下移的工序组主键 ID。 */
    @Schema(description = "工序组主键 ID")
    @SerializeAsString
    @NotNull(message = "工序组 ID 不能为空")
    @Positive(message = "工序组 ID 必须为正数")
    private Long id;

    /** 当前工序组乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @NotNull(message = "版本号不能为空")
    @PositiveOrZero(message = "版本号不能小于 0")
    private Integer version;

    /**
     * 移动方向（{@code UP} 上移，{@code DOWN} 下移）。
     *
     * @see ProcessEnums#DIRECTION_UP
     * @see ProcessEnums#DIRECTION_DOWN
     */
    @Schema(description = "移动方向：UP上移、DOWN下移")
    @NotBlank(message = "移动方向不能为空")
    private String direction;

    /** 可选相邻工序组主键 ID（提供时服务端同步校验相邻性）。 */
    @Schema(description = "相邻工序组 ID（可选）")
    @SerializeAsString
    @Positive(message = "相邻工序组 ID 必须为正数")
    private Long adjacentId;

    /** 可选相邻工序组乐观锁版本号（与 {@code adjacentId} 配套使用）。 */
    @Schema(description = "相邻工序组版本号（可选）")
    @PositiveOrZero(message = "相邻版本号不能小于 0")
    private Integer adjacentVersion;

    /** 可选当前前端视图查询参数（用于校验是否处于默认排序与未过滤视图）。 */
    @Schema(description = "当前视图查询条件（可选）")
    @Valid
    private ProcessGroupQueryDTO query;
}
