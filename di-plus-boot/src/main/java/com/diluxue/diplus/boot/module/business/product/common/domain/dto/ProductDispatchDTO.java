package com.diluxue.diplus.boot.module.business.product.common.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 模拟同步或发送只接受档案版本及模拟目标名称，不接受外部地址和载荷。
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class ProductDispatchDTO {
    /** 需要模拟发送或同步的原档案。 */
    @NotNull @Positive @SerializeAsString
    private Long id;

    /** 预览对应的业务版本。 */
    @NotNull @PositiveOrZero
    private Integer version;

    /** 仅模拟发送需要填写的接收方标签，不参与任何真实路由。 */
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    @Size(max=100)
    private String target;
}
