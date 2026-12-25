package com.diluxue.diplus.boot.module.business.product.route.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 款工艺路线审核与撤消审核请求参数。
 *
 * <p>携带所属款号 ID 与期望审核头乐观锁版本号，供服务端执行条件状态流转防重。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
public class ProductItemRouteAuditDTO {

    /** 所属款号主键 ID。 */
    @Schema(description = "所属款号 ID")
    @SerializeAsString
    @NotNull(message = "所属款号 ID 不能为空")
    @Positive(message = "所属款号 ID 必须为正数")
    private Long itemId;

    /** 期望的审核头乐观锁版本号。 */
    @Schema(description = "审核头乐观锁版本号")
    @NotNull(message = "审核头版本号不能为空")
    @PositiveOrZero(message = "审核头版本号不能小于 0")
    private Integer headerVersion;
}
