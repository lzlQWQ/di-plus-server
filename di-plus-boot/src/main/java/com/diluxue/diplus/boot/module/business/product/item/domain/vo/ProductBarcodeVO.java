package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 条码管理读模型，按款号归属和来源授权裁剪。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "productBarcode", purpose = FieldResource.Purpose.OUTPUT, name = "条码管理")
public class ProductBarcodeVO {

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
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色", editable = true, order = 7)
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
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 9)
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
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌", editable = true, order = 11)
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
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码", editable = true, order = 13)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String barcode;

    /** 子款号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "子款号", editable = true, order = 31)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String subItemCode;

    /** 子款名。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "子款名", editable = true, order = 32)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String subItemName;

    /** 品牌款号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌款号", editable = true, order = 33)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String brandItemCode;

    /** 原条码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原条码", editable = true, order = 34)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String oldBarcode;

    /** 外部码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部码", editable = true, order = 35)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String externalBarcode;

    /** 条码审核。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码审核", editable = true, order = 36)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean barcodeApprovedFlag;

    /** 条码审核人。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码审核人", editable = false, order = 37)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String barcodeApproverName;

    /** 条码审核时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码审核时间", editable = false, order = 38)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime barcodeApproveTime;

    /** 条码停用。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码停用", editable = true, order = 14)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean disabledFlag;

    /** 价格审核。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "价格审核", editable = false, order = 15)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean priceApprovedFlag;

    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 16)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime createTime;

    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 17)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime updateTime;

    /** 详情按本规格定价、启停和套装占用计算，不能替代写入授权。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "允许调整组合", editable = false, order = 18)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean combinationEditable;

    /** 来源款号只读动态字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 首次填写权限与存档后的修改权限分别登记。 */
    @FieldResource(value = "productBarcodeCreate", purpose = FieldResource.Purpose.OUTPUT, name = "条码管理·新增")
    public static class Create {
        /** 款号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 101)
        private Boolean itemId;

        /** 款色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色", editable = true, order = 102)
        private Boolean itemColorId;

        /** 尺码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 103)
        private Boolean itemSizeId;

        /** 品牌。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌", editable = true, order = 104)
        private Boolean itemBrandId;

        /** 条码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码", editable = true, order = 105)
        private Boolean barcode;

        /** 子款号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "子款号", editable = true, order = 106)
        private Boolean subItemCode;

        /** 子款名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "子款名", editable = true, order = 107)
        private Boolean subItemName;

        /** 品牌款号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌款号", editable = true, order = 108)
        private Boolean brandItemCode;

        /** 原条码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原条码", editable = true, order = 109)
        private Boolean oldBarcode;

        /** 外部码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部码", editable = true, order = 110)
        private Boolean externalBarcode;
    }
}
