package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.Map;
import lombok.Data;

/**
 * 款号及规格的独立动作，隔离可编辑资料以防批量覆盖。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
public class ProductItemActionDTO implements DetailColumn {

    /** 仅供生成缺失规格使用的批次初始值，原规格保持不变。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> rowExtensions;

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

    /** 分品牌补发时指定本款品牌关系主键，省略则按全部有效品牌补齐。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonSetter(nulls = Nulls.FAIL, contentNulls = Nulls.FAIL)
    @Size(min = 1)
    private List<@NotNull @Positive Long> itemBrandIds;

    /** 精确限定待补发的缺失原款组合。旧调用省略时仍按品牌范围补齐，显式空值不回退。 */
    @Valid
    @Size(min = 1)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonSetter(nulls = Nulls.FAIL, contentNulls = Nulls.FAIL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull SkuCombination> skuCombinations;

    /** 生成范围只含款内关系键，自动发号行也可选择，外码仍通过 barcodes 独立校验。 */
    public record SkuCombination(@NotNull @Positive @SerializeAsString Long itemColorId,
                                 @NotNull @Positive @SerializeAsString Long itemSizeId,
                                 @Positive @SerializeAsString Long itemBrandId) {}

    /** 精确限定按默认价刷新的规格及其原版本。旧调用省略时保留整款范围。 */
    @Valid
    @Size(min = 1)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonSetter(nulls = Nulls.FAIL, contentNulls = Nulls.FAIL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull PriceTarget> priceTargets;

    /** 调价只接收已有规格身份与版本，不接受调用方传入价格或状态。 */
    public record PriceTarget(@NotNull @Positive @SerializeAsString Long id,
                              @NotNull @PositiveOrZero Integer version) {}

    /** 当前套装 SKU 的全部拆件对照。 */
    @Valid
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull ProductSetSkuUpdateDTO> mappings;
}
