package com.diluxue.diplus.boot.module.business.material.item.domain.dto;

import lombok.Data;

/** 面辅料整档工作表。明细每行一项，标识和金额均以文本保存。 */
@Data
public class MaterialItemImportDTO {
    /** 编码。 */
    private String code;
    /** 名称。 */
    private String name;
    /** 分类编码。 */
    private String parentCode;
    /** 计量单位。 */
    private String unit;
    /** 工艺单位。 */
    private String processUnit;
    /** 规格明细。 */
    private String specs;
    /** 颜色色号。 */
    private String colors;
    /** 辅助单位。 */
    private String units;
    /** 年份季节。 */
    private String seasons;
    /** 成分摘要。 */
    private String composition;
    /** 成分明细。 */
    private String elements;
    /** 克重（g/㎡）。 */
    private String gramWeight;
    /** 幅宽（cm）。 */
    private String fabricWidth;
    /** 经缩率（%）。 */
    private String shrinkWarp;
    /** 纬缩率（%）。 */
    private String shrinkWeft;
    /** 损耗率（%）。 */
    private String lossRate;
    /** 供应商。 */
    private String supplierName;
    /** 供应商料号。 */
    private String supplierCode;
    /** 成本价。 */
    private String costPrice;
    /** 含税采购价。 */
    private String purchasePrice;
    /** 未税采购价。 */
    private String netPrice;
    /** 起订量。 */
    private String minOrder;
    /** 采购周期（天）。 */
    private String leadDays;
    /** 安全库存。 */
    private String safetyStock;
    /** 扩展属性。 */
    private String attributes;
    /** 风险评估。 */
    private String risks;
    /** 物料图片。 */
    private String imageIds;
    /** 附件。 */
    private String attachmentIds;
    /** 备注。 */
    private String remark;
    /** 状态。 */
    private String disabledFlag;
    /** 关联供应商，旧模板不要求。 */
    private String supplierId;
    /** 凭证科目。 */
    private String voucherSubjectCode;

    /** 绑定款号。 */
    private String bindItemCode;

    /** 成衣分类。 */
    private String clothingCategoryCode;

    /** 适用客户。 */
    private String customerCodes;

}
