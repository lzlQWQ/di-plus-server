package com.diluxue.diplus.boot.module.business.process.operation.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.query.ProcessOperationQueryDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 工序档案同分类上下移调序请求参数（{@code PUT /admin/process/operation/move-order}）。
 *
 * <p>仅在选中明确工序分类且处于默认排序下开放，遇已审核记录拒绝。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProcessOperationOrderMoveDTO {

    /** 所属工序分类 ID（必填，同分类内调序）。 */
    @Schema(description = "所属工序分类 ID")
    @SerializeAsString
    @NotNull(message = "所属工序分类 ID 不能为空")
    @Positive(message = "所属工序分类 ID 必须为正数")
    private Long categoryId;

    /** 当前执行上下移的工序主键 ID。 */
    @Schema(description = "工序主键 ID")
    @SerializeAsString
    @NotNull(message = "工序 ID 不能为空")
    @Positive(message = "工序 ID 必须为正数")
    private Long id;

    /** 当前工序乐观锁版本号。 */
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

    /** 可选相邻工序主键 ID。 */
    @Schema(description = "相邻工序 ID（可选）")
    @SerializeAsString
    @Positive(message = "相邻工序 ID 必须为正数")
    private Long adjacentId;

    /** 可选相邻工序乐观锁版本号。 */
    @Schema(description = "相邻工序版本号（可选）")
    @PositiveOrZero(message = "相邻版本号不能小于 0")
    private Integer adjacentVersion;

    /** 可选前端视图查询条件（存在自定义排序或筛选时拒绝）。 */
    @Schema(description = "当前视图查询条件（可选）")
    @Valid
    private ProcessOperationQueryDTO query;
}
