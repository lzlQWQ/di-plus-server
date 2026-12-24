package com.diluxue.diplus.boot.module.business.process.part.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 部位档案同类型跨级移动请求参数（{@code PUT /admin/process/part/move}）。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessPartMoveDTO {

    /** 待移动部位主键 ID。 */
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

    /** 目标上级部位 ID（0 或留空移至顶级，非 0 时必须与当前部位同部位类型）。 */
    @Schema(description = "目标上级部位 ID（0 或留空为顶级）")
    @SerializeAsString
    @JsonAlias("parentId")
    @PositiveOrZero(message = "目标上级部位 ID 不能为负数")
    private Long targetParentId;
}
