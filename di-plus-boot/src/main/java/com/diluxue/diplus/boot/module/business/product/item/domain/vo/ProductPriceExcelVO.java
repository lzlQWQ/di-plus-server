package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 价格管理导出列，复用页面查看授权。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "productPrice", purpose = FieldResource.Purpose.EXPORT)
public class ProductPriceExcelVO {

    /** 款号。 */
    @ExcelProperty("款号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemId")
    private String itemCode;

    /** 款名。 */
    @ExcelProperty("款名")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String itemName;

    /** 款色。 */
    @ExcelProperty("款色")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemColorId")
    private String colorName;

    /** 尺码。 */
    @ExcelProperty("尺码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemSizeId")
    private String sizeName;

    /** 品牌。 */
    @ExcelProperty("品牌")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemBrandId")
    private String brandName;

    /** 条码。 */
    @ExcelProperty("条码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String barcode;

    /** 子款号。 */
    @ExcelProperty("子款号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String subItemCode;

    /** 子款名。 */
    @ExcelProperty("子款名")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String subItemName;

    /** 品牌款号。 */
    @ExcelProperty("品牌款号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String brandItemCode;

    /** 原条码。 */
    @ExcelProperty("原条码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String oldBarcode;

    /** 外部码。 */
    @ExcelProperty("外部码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String externalBarcode;

    /** 条码审核。 */
    @ExcelProperty("条码审核")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String barcodeApprovedFlag;

    /** 条码停用。 */
    @ExcelProperty("条码停用")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String disabledFlag;

    /** 价格审核。 */
    @ExcelProperty("价格审核")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String priceApprovedFlag;

    /** 吊牌价。 */
    @ExcelProperty("吊牌价")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private BigDecimal tagPrice;

    /** 出货价。 */
    @ExcelProperty("出货价")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private BigDecimal outPrice;

    /** 成本价。 */
    @ExcelProperty("成本价")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private BigDecimal costPrice;

    /** 生效日期。 */
    @ExcelProperty("生效日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate effectiveFrom;

    /** 失效日期（含）。 */
    @ExcelProperty("失效日期（含）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate effectiveTo;

    /** 创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDateTime createTime;

    /** 更新时间。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDateTime updateTime;
}
