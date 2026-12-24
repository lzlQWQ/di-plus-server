package com.diluxue.diplus.boot.module.business.customer.domain.dto;

import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.query.CustomerArchiveQueryDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 客户档案列表上下移调序请求参数（{@code PUT /admin/customer/order}）。
 *
 * <p>同时携带当前行与相邻行定位版本号、移动方向以及前端当前列表筛选与分页视图参数，
 * 供服务端在默认排序下重查本页、锁后复核真实相邻性并安全调整序号。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class CustomerOrderDTO {

    /** 当前执行上下移的客户行定位与版本。 */
    @Schema(description = "当前客户定位")
    @NotNull(message = "当前客户定位不能为空")
    @Valid
    private CustomerActionDTO.Target currentTarget;

    /** 与当前行相邻的对换客户行定位与版本。 */
    @Schema(description = "相邻客户定位")
    @NotNull(message = "相邻客户定位不能为空")
    @Valid
    private CustomerActionDTO.Target adjacentTarget;

    /**
     * 移动方向（{@code UP} 上移，{@code DOWN} 下移）。
     *
     * @see CustomerStatusEnum#DIRECTION_UP
     * @see CustomerStatusEnum#DIRECTION_DOWN
     */
    @Schema(description = "移动方向：UP上移、DOWN下移")
    @NotBlank(message = "移动方向不能为空")
    private String direction;

    /** 前端当前列表筛选与分页参数（仅允许默认排序，存在表头自定义排序时服务端拒绝）。 */
    @Schema(description = "当前列表筛选与分页条件")
    @NotNull(message = "列表查询条件不能为空")
    @Valid
    private CustomerArchiveQueryDTO query;
}
