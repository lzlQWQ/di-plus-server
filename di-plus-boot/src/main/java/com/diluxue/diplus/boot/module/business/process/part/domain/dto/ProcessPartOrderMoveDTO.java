package com.diluxue.diplus.boot.module.business.process.part.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 部位档案同类型同级上下移调序请求参数（{@code PUT /admin/process/part/move-order}）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessPartOrderMoveDTO {

    /** 待调序部位主键 ID。 */
    @Schema(description = "部位主键 ID")
    @SerializeAsString
    @NotNull(message = "部位 ID 不能为空")
    @Positive(message = "部位 ID 必须为正数")
    private Long id;

    /** 乐观锁版本号。 */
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
}
