package com.diluxue.diplus.boot.module.business.aps.node.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.query.ApsNodeQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 排产档案生产节点专用动作请求参数，分别承载批量删除（{@code DELETE /admin/aps/node}）
 * 与相邻调序（{@code PUT /admin/aps/node/sequence}）。
 *
 * <p>通过 {@link Delete} 与 {@link Sequence} 校验分组隔离两类动作入参，防止动作接口越界覆盖无关业务属性。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
public class ApsNodeActionDTO {

    /** 批量删除校验分组标记接口。 */
    public interface Delete {
    }

    /** 相邻上下移调序校验分组标记接口。 */
    public interface Sequence {
    }

    /** 待删除生产节点定位与乐观锁版本号列表（1～200 条，批内主键不可重复）。 */
    @Schema(description = "待删除生产节点定位列表")
    @NotEmpty(groups = Delete.class, message = "请选择要删除的生产节点")
    @Size(groups = Delete.class, max = ApsNodeEntity.MAX_BATCH_SIZE, message = "单次最多删除 200 条生产节点")
    @Valid
    private List<@NotNull(groups = Delete.class, message = "生产节点定位不能为空") Item> items;

    /** 调序目标生产节点主键 ID。 */
    @Schema(description = "调序节点 ID")
    @SerializeAsString
    @NotNull(groups = Sequence.class, message = "生产节点 ID 不能为空")
    @Positive(groups = Sequence.class, message = "生产节点 ID 必须为正数")
    private Long id;

    /** 调序目标生产节点乐观锁版本号。 */
    @Schema(description = "调序节点版本号")
    @NotNull(groups = Sequence.class, message = "版本号不能为空")
    @PositiveOrZero(groups = Sequence.class, message = "版本号不能小于 0")
    private Integer version;

    /**
     * 移动方向（{@code UP} 上移、{@code DOWN} 下移）。
     *
     * @see ApsNodeEntity#DIRECTION_UP
     * @see ApsNodeEntity#DIRECTION_DOWN
     */
    @Schema(description = "移动方向：UP上移、DOWN下移")
    @NotBlank(groups = Sequence.class, message = "移动方向不能为空")
    private String direction;

    /** 相邻生产节点主键 ID（与全序锁读结果严格核对，不可跳过隐藏行）。 */
    @Schema(description = "相邻节点 ID")
    @SerializeAsString
    @NotNull(groups = Sequence.class, message = "相邻生产节点 ID 不能为空")
    @Positive(groups = Sequence.class, message = "相邻生产节点 ID 必须为正数")
    private Long adjacentId;

    /** 相邻生产节点乐观锁版本号。 */
    @Schema(description = "相邻节点版本号")
    @NotNull(groups = Sequence.class, message = "相邻版本号不能为空")
    @PositiveOrZero(groups = Sequence.class, message = "相邻版本号不能小于 0")
    private Integer adjacentVersion;

    /** 可选当前列表视图查询参数（存在自定义筛选或排序时拒绝调序）。 */
    @Schema(description = "当前视图查询条件（可选）")
    @Valid
    private ApsNodeQueryDTO query;

    /**
     * 单条生产节点主键与乐观锁版本号配对项。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    public static class Item {

        /** 生产节点主键 ID。 */
        @Schema(description = "生产节点 ID")
        @SerializeAsString
        @NotNull(groups = Delete.class, message = "生产节点 ID 不能为空")
        @Positive(groups = Delete.class, message = "生产节点 ID 必须为正数")
        private Long id;

        /** 生产节点乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(groups = Delete.class, message = "版本号不能为空")
        @PositiveOrZero(groups = Delete.class, message = "版本号不能小于 0")
        private Integer version;
    }
}
