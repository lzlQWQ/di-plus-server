package com.diluxue.diplus.boot.module.business.material.item.domain.vo;

import lombok.Data;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/** 面辅料整档工作表。明细每行一项，标识和金额均以文本保存。 */
@Data
@FieldResource(value = "materialItem", purpose = FieldResource.Purpose.EXPORT)
public class MaterialItemExcelVO {
    /** 编码。 */
    @ExcelProperty("编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private String code;
    /** 名称。 */
    @ExcelProperty("名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;
    /** 分类编码。 */
    @ExcelProperty("分类编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    private String parentCode;
    /** 计量单位。 */
    @ExcelProperty("计量单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "purchaseUnitId")
    private String unit;
    /** 工艺单位。 */
    @ExcelProperty("工艺单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "processUnitId")
    private String processUnit;
    /** 规格明细。 */
    @ExcelProperty("规格明细")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "specifications")
    private String specs;
    /** 颜色色号。 */
    @ExcelProperty("颜色色号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "colors")
    private String colors;
    /** 辅助单位。 */
    @ExcelProperty("辅助单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "units")
    private String units;
    /** 年份季节。 */
    @ExcelProperty("年份季节")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "seasons")
    private String seasons;
    /** 成分摘要。 */
    @ExcelProperty("成分摘要")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "composition")
    private String composition;
    /** 成分明细。 */
    @ExcelProperty("成分明细")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "composition")
    private String elements;
    /** 克重（g/㎡）。 */
    @ExcelProperty("克重（g/㎡）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "gramWeight")
    private String gramWeight;
    /** 幅宽（cm）。 */
    @ExcelProperty("幅宽（cm）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "fabricWidth")
    private String fabricWidth;
    /** 经缩率（%）。 */
    @ExcelProperty("经缩率（%）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "shrinkWarp")
    private String shrinkWarp;
    /** 纬缩率（%）。 */
    @ExcelProperty("纬缩率（%）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "shrinkWeft")
    private String shrinkWeft;
    /** 损耗率（%）。 */
    @ExcelProperty("损耗率（%）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lossRate")
    private String lossRate;
    /** 供应商。 */
    @ExcelProperty("供应商")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierName")
    private String supplierName;
    /** 供应商料号。 */
    @ExcelProperty("供应商料号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierCode")
    private String supplierCode;
    /** 成本价。 */
    @ExcelProperty("成本价")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "costPrice")
    private String costPrice;
    /** 含税采购价。 */
    @ExcelProperty("含税采购价")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "purchasePrice")
    private String purchasePrice;
    /** 未税采购价。 */
    @ExcelProperty("未税采购价")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "netPrice")
    private String netPrice;
    /** 起订量。 */
    @ExcelProperty("起订量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "minOrder")
    private String minOrder;
    /** 采购周期（天）。 */
    @ExcelProperty("采购周期（天）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "leadDays")
    private String leadDays;
    /** 安全库存。 */
    @ExcelProperty("安全库存")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "safetyStock")
    private String safetyStock;
    /** 扩展属性。 */
    @ExcelProperty("扩展属性")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attributes")
    private String attributes;
    /** 风险评估。 */
    @ExcelProperty("风险评估")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "risks")
    private String risks;
    /** 物料图片。 */
    @ExcelProperty("物料图片")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageIds")
    private String imageIds;
    /** 附件。 */
    @ExcelProperty("附件")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "attachmentIds")
    private String attachmentIds;
    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;
    /** 状态。 */
    @ExcelProperty("状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "disabledFlag")
    private String disabledFlag;
    /** 仅导出经过授权的去重名称。 */
    @ExcelProperty("货位")
    @FieldProperty(value = "locations")
    private String locationNames;

    /** 关联供应商，旧模板不要求。 */
    @ExcelProperty("供应商档案ID")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierName")
    private String supplierId;
    /** 凭证科目。 */
    @ExcelProperty("凭证科目编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "voucherSubjectId")
    private String voucherSubjectCode;

    /** 绑定款号。 */
    @ExcelProperty("绑定款号编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bindItemId")
    private String bindItemCode;

    /** 成衣分类。 */
    @ExcelProperty("成衣分类编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "clothingCategoryId")
    private String clothingCategoryCode;

    /** 适用客户。 */
    @ExcelProperty("适用客户编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "customerIds")
    private String customerCodes;

}
