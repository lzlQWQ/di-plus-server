package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 价格管理读模型，按款号归属和来源授权裁剪。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "productPrice", purpose = FieldResource.Purpose.OUTPUT, name = "价格管理")
public class ProductPriceVO {

    /** 规格主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 规格版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 款号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = false, order = 3)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long itemId;

    /** 款号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String itemCode;

    /** 款号版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer itemVersion;

    /** 款名。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款名", editable = false, order = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String itemName;

    /** 款色。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色", editable = false, order = 7)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long itemColorId;

    /** 款色。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemColorId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String colorName;

    /** 标准颜色的只读来源键，未绑定、无权或失效不返回。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemColorId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(hidden = true)
    private Long colorId;

    /** 尺码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 9)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long itemSizeId;

    /** 尺码。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemSizeId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sizeName;

    /** 标准尺码的只读来源键，未绑定、无权或失效不返回。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemSizeId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(hidden = true)
    private Long sizeId;

    /** 品牌。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌", editable = false, order = 11)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long itemBrandId;

    /** 品牌。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemBrandId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String brandName;

    /** 品牌档案的只读来源键，未绑定、无权或失效不返回。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemBrandId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(hidden = true)
    private Long brandId;

    /** 条码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码", editable = false, order = 13)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String barcode;

    /** 子款号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "子款号", editable = false, order = 31)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String subItemCode;

    /** 子款名。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "子款名", editable = false, order = 32)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String subItemName;

    /** 品牌款号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌款号", editable = false, order = 33)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String brandItemCode;

    /** 原条码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原条码", editable = false, order = 34)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String oldBarcode;

    /** 外部码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部码", editable = false, order = 35)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String externalBarcode;

    /** 条码审核。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码审核", editable = false, order = 36)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean barcodeApprovedFlag;

    /** 条码停用。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码停用", editable = false, order = 14)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean disabledFlag;

    /** 价格审核。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "价格审核", editable = true, order = 15)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean priceApprovedFlag;

    /** 吊牌价。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "吊牌价", editable = true, order = 16)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal tagPrice;

    /** 出货价。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出货价", editable = true, order = 17)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal outPrice;

    /** 成本价。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成本价", editable = true, order = 18)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal costPrice;

    /** 生效日期。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日期", editable = true, order = 19)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate effectiveFrom;

    /** 失效日期（含）。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "失效日期（含）", editable = true, order = 20)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate effectiveTo;

    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 21)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime createTime;

    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 22)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime updateTime;

    /** 来源款号只读动态字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 只在授权详情返回最近的改价前原值，不适用于历史回填。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<Previous> previousPrices;

    /** 历史按实际列复用当前价格授权，读取时再次裁剪。 */
    @Data
    @FieldResource(value = "productPrice", purpose = FieldResource.Purpose.OUTPUT)
    public static class Previous {
        /** 吊牌价，元。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal tagPrice;

        /** 出货价，元。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal outPrice;

        /** 成本价，元。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal costPrice;

        /** 原生效日期。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private LocalDate effectiveFrom;

        /** 原失效日期。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private LocalDate effectiveTo;

        /** 实际改价时间。 */
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private LocalDateTime changeTime;
    }

    /** 首次填写权限与存档后的修改权限分别登记。 */
    @FieldResource(value = "productPriceCreate", purpose = FieldResource.Purpose.OUTPUT, name = "价格管理·新增")
    public static class Create {
        /** 吊牌价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "吊牌价", editable = true, order = 101)
        private Boolean tagPrice;

        /** 出货价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出货价", editable = true, order = 102)
        private Boolean outPrice;

        /** 成本价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成本价", editable = true, order = 103)
        private Boolean costPrice;

        /** 生效日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日期", editable = true, order = 104)
        private Boolean effectiveFrom;

        /** 失效日期（含）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "失效日期（含）", editable = true, order = 105)
        private Boolean effectiveTo;
    }
}
