package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 按组合指定外部固定条码，不提交则由服务端分配。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
public class ProductSkuAddDTO {

    /** 款色 ID。 */
    @Positive
    @NotNull
    @SerializeAsString
    private Long itemColorId;

    /** 款码 ID。 */
    @Positive
    @NotNull
    @SerializeAsString
    private Long itemSizeId;

    /** 款号品牌关系 ID。 */
    @Positive
    @SerializeAsString
    private Long itemBrandId;

    /** 外部条码，保留原有编码规则。 */
    @NotBlank
    @Size(max = 150)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String barcode;
}
