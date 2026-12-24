package com.diluxue.diplus.boot.module.business.customer.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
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
 * 客户档案专用批量动作请求参数，供启停（{@code PUT /status}）、业务审核（{@code PUT /approval}）
 * 与财务审核（{@code PUT /finance-approval}）三个端点复用。
 *
 * <p>各端点在服务层按动作白名单严格核验载荷并拒绝无关字段，按动作方向执行二次精确操作鉴权。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class CustomerActionDTO {

    /** 目标客户定位与乐观锁版本号列表（1–200 条，批内主键不可重复）。 */
    @Schema(description = "目标客户定位列表")
    @NotEmpty(message = "请选择要操作的客户")
    @Size(max = CustomerStatusEnum.MAX_BATCH_SIZE, message = "单次最多操作 200 条客户")
    @Valid
    private List<@NotNull(message = "目标客户定位不能为空") Target> targets;

    /**
     * 目标启停状态（0 停用、1 启用），仅 {@code PUT /status} 端点使用。
     *
     * @see CustomerStatusEnum
     */
    @Schema(description = "目标启停状态：0停用、1启用（仅启停端点使用）")
    private Integer status;

    /** 目标审核动作标记（{@code true} 审核/财审，{@code false} 撤审/撤财审），仅审核与财审端点使用。 */
    @Schema(description = "审核动作：true审核、false撤审（仅审核与财审端点使用）")
    private Boolean approved;

    /**
     * 客户档案乐观锁定位参数。
     *
     * @author lzl
     * @since 2026/12/23
     */
    @Data
    public static class Target {

        /** 客户档案主键 ID。 */
        @Schema(description = "客户档案主键 ID")
        @SerializeAsString
        @NotNull(message = "客户 ID 不能为空")
        @Positive(message = "客户 ID 必须为正数")
        private Long id;

        /** 客户档案乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "版本号不能为空")
        @PositiveOrZero(message = "版本号不能小于 0")
        private Integer version;
    }
}
