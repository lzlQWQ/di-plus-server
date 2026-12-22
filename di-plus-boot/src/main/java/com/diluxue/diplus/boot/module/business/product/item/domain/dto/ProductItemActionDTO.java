package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import lombok.Data;

/**
 * 款号及规格的独立动作，隔离可编辑资料以防批量覆盖。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
public class ProductItemActionDTO {

    /** 所属款号 ID。 */
    @NotNull
    @Positive
    @SerializeAsString
    private Long id;

    /** 操作时页面持有的主档版本。 */
    @NotNull
    @PositiveOrZero
    private Integer version;

    /** 内建子款的套装归属。 */
    @Positive
    @SerializeAsString
    private Long ownerSetId;

    /** 当前操作的本款 SKU。 */
    @Positive
    @SerializeAsString
    private Long skuId;

    /** 目标停用状态。 */
    private Boolean disabledFlag;

    /** 目标审价状态。 */
    private Boolean priceApprovedFlag;

    /** 按组合登记的外部条码。 */
    @Valid
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull ProductSkuAddDTO> barcodes;

    /** 当前套装 SKU 的全部拆件对照。 */
    @Valid
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull ProductSetSkuUpdateDTO> mappings;
}
