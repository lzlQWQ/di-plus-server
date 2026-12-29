package com.diluxue.diplus.boot.module.business.material.pricing.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 阶梯损耗与采购价导出列。
 * @author Codex
 * @since 2026/12/28
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "materialPricing", purpose = FieldResource.Purpose.EXPORT)
public class MaterialPricingExcelVO {
    /** 物料编码。 */
    @ExcelProperty("物料编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    private String materialCode;
    /** 物料名称。 */
    @ExcelProperty("物料名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "materialId")
    private String materialName;
    /** 供应商名称。 */
    @ExcelProperty("供应商名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierId")
    private String supplierName;
    /** 币种名称。 */
    @ExcelProperty("币种名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    private String currencyName;
    /** 计量单位。 */
    @ExcelProperty("计量单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "unitName")
    private String unitName;
    /** 规格。 */
    @ExcelProperty("规格")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "spec")
    private String spec;
    /** 色号。 */
    @ExcelProperty("色号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "colorCode")
    private String colorCode;
    /** 供应商色号。 */
    @ExcelProperty("供应商色号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierColorCode")
    private String supplierColorCode;
    /** 供应商颜色。 */
    @ExcelProperty("供应商颜色")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierColor")
    private String supplierColor;
    /** 最小适用量。 */
    @ExcelProperty("最小适用量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "minQty")
    private BigDecimal minQty;
    /** 适用分类。 */
    @ExcelProperty("适用分类")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    private String categoryName;
    /** 最大适用量。 */
    @ExcelProperty("最大适用量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "maxQty")
    private BigDecimal maxQty;
    /** 固定损耗量。 */
    @ExcelProperty("固定损耗量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "fixedLoss")
    private BigDecimal fixedLoss;
    /** 损耗率（%）。 */
    @ExcelProperty("损耗率（%）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lossRate")
    private BigDecimal lossRate;
    /** 采购单价。 */
    @ExcelProperty("采购单价")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "price")
    private BigDecimal price;
    /** 生效日期。 */
    @ExcelProperty("生效日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "validFrom")
    private LocalDate validFrom;
    /** 截止日期。 */
    @ExcelProperty("截止日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "validTo")
    private LocalDate validTo;
    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;
    /** 状态。 */
    @ExcelProperty("状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    private String status;
    /** 创建人姓名。 */
    @ExcelProperty("创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createTime")
    private LocalDateTime createTime;
    /** 更新人姓名。 */
    @ExcelProperty("更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
    /** 更新时间。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    private LocalDateTime updateTime;
}
