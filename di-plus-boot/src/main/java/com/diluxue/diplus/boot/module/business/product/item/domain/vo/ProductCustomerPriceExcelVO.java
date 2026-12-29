package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 客户授权价及等级价导出，按所属规格及客户复核权限。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@FieldResource(value = "productCustomerPrice", purpose = FieldResource.Purpose.EXPORT)
public class ProductCustomerPriceExcelVO {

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
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String colorName;

    /** 尺码。 */
    @ExcelProperty("尺码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String sizeName;

    /** 品牌。 */
    @ExcelProperty("品牌")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String brandName;

    /** 子款号。 */
    @ExcelProperty("子款号")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String subItemCode;

    /** 条码。 */
    @ExcelProperty("条码")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String barcode;

    /** 客户。 */
    @ExcelProperty("客户")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "customerId")
    private String customerName;

    /** 价格类型。 */
    @ExcelProperty("价格类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String priceType;

    /** 沿用销售明细 PO 权限，限定客户价适用范围。 */
    @ExcelProperty("销售 PO")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "salesOrder")
    private String po;

    /** 单价（元）。 */
    @ExcelProperty("单价（元）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private BigDecimal price;

    /** 生效日期。 */
    @ExcelProperty("生效日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate effectiveFrom;

    /** 截止日期（含）。 */
    @ExcelProperty("截止日期（含）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDate effectiveTo;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String remark;

    /** 审核状态。 */
    @ExcelProperty("审核状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String approvedFlag;

    /** 审核时间。 */
    @ExcelProperty("审核时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDateTime approveTime;

    /** 创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDateTime createTime;

    /** 更新时间。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private LocalDateTime updateTime;
}
