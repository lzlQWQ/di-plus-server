package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

/**
 * 款号加工厂整组保存时的行数据。
 *
 * @author Codex
 * @since 2026/12/23
 */
@Data
public class ProductItemFactoryUpdateDTO {

    /** 加工厂 ID。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Positive
    @SerializeAsString
    private Long factoryId;

    /** 工厂款号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @jakarta.validation.constraints.Size(max = 64)
    private String factoryItemCode;

}
