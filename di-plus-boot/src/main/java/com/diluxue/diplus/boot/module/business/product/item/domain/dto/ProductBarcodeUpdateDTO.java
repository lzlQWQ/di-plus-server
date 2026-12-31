package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 条码管理局部修改，仅合并实际提交的字段。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "productBarcode", purpose = FieldResource.Purpose.UPDATE)
public class ProductBarcodeUpdateDTO {

    /** 规格主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull
    @Positive
    private Long id;

    /** 规格版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer version;

    /** 款号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull
    @Positive
    private Long itemId;

    /** 款色。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull(groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    private Long itemColorId;

    /** 尺码。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull(groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    private Long itemSizeId;

    /** 品牌。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Positive(groups = FieldAccess.Update.class)
    private Long itemBrandId;

    /** 条码。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 150, groups = FieldAccess.Update.class)
    private String barcode;

    /** 子款号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String subItemCode;

    /** 子款名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 128, groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String subItemName;

    /** 品牌款号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String brandItemCode;

    /** 原条码。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String oldBarcode;

    /** 外部码。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, groups = FieldAccess.Update.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String externalBarcode;

    /** 启停不能夹带改码内容。 */
    @Data
    @Schema(name = "ProductBarcodeStatus")
    public static class Status {
        /** 规格主键。 */
        @SerializeAsString
        @NotNull
        @Positive
        private Long id;

        /** 规格版本。 */
        @NotNull
        @PositiveOrZero
        private Integer version;

        /** 款号。 */
        @SerializeAsString
        @NotNull
        @Positive
        private Long itemId;

        /** 条码停用。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @NotNull
        private Boolean disabledFlag;
    }

    /** 审码独立于启停和价格审核，仅接收目标及版本。 */
    @Data
    @Schema(name = "ProductBarcodeReview")
    public static class Review {
        /** 规格主键。 */
        @SerializeAsString
        @NotNull
        @Positive
        private Long id;

        /** 规格版本。 */
        @NotNull
        @PositiveOrZero
        private Integer version;

        /** 款号。 */
        @SerializeAsString
        @NotNull
        @Positive
        private Long itemId;
    }
}
