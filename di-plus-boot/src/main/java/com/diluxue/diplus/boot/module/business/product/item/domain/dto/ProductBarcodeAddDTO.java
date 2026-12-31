package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.Map;
import java.util.List;
import lombok.Data;

/**
 * 条码管理新增输入，单独核验首次填写权限。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "productBarcodeCreate", purpose = FieldResource.Purpose.CREATE)
public class ProductBarcodeAddDTO implements DetailColumn {

    /** 款号内货品规格动态列，与条码和价格固定字段分开授权。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> rowExtensions;

    /** 款号版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer itemVersion;

    /** 款号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull
    @Positive
    private Long itemId;

    /** 款色。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull
    @Positive
    private Long itemColorId;

    /** 尺码。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @NotNull
    @Positive
    private Long itemSizeId;

    /** 品牌。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Positive
    private Long itemBrandId;

    /** 条码。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotBlank
    @Size(max = 150)
    private String barcode;

    /** 子款号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String subItemCode;

    /** 子款名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 128)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String subItemName;

    /** 品牌款号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String brandItemCode;

    /** 原条码。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String oldBarcode;

    /** 外部码。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String externalBarcode;
}
