package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.Map;
import java.util.List;
import lombok.Data;

/**
 * 套装规格对照整组保存时的行数据。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
public class ProductSetSkuUpdateDTO implements DetailColumn {

    /** 套装规格对照动态列，按对照行主键存取。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> rowExtensions;

    /** 主键 ID。 */
    @Positive
    @SerializeAsString
    private Long id;

    /** 套装组成行 ID。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Positive
    @SerializeAsString
    private Long partId;

    /** 实际子 SKU 的 ID。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Positive
    @SerializeAsString
    private Long childSkuId;

    /** 乐观锁版本号。 */
    @PositiveOrZero
    private Integer version;
}
