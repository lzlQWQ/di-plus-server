package com.diluxue.diplus.boot.module.business.order.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 已保存的生产草稿导入 BOM，单号和版本只作目标校验，不作为新编号写入。 */
@Data
public class ProductionBomImportDTO {
    /** 生产单号。 */
    @NotBlank
    @Size(max = 100)
    private String orderNo;

    /** 单据版本。 */
    @NotBlank
    @Size(max = 10)
    private String version;

    /** 款号。 */
    @NotBlank
    @Size(max = 160)
    private String itemCode;

    /** 物料类型。 */
    @NotBlank
    @Size(max = 2)
    private String kind;

    /** 物料编码。 */
    @NotBlank
    @Size(max = 160)
    private String materialCode;

    /** 单耗。 */
    @NotBlank
    @Size(max = 21)
    private String quantity;

    /** 部位。 */
    @Size(max = 120)
    private String usageName;

    /** 适用 PO。 */
    @Size(max = 120)
    private String po;

    /** 款色。 */
    @Size(max = 160)
    private String styleColor;

    /** 款码。 */
    @Size(max = 100)
    private String styleSize;

    /** 物料规格。 */
    @Size(max = 160)
    private String specName;

    /** 物料颜色。 */
    @Size(max = 160)
    private String colorNumber;

    /** 用量单位。 */
    @Size(max = 100)
    private String unitName;

    /** 损耗率（%）。 */
    @Size(max = 21)
    private String lossRate;

    /** 单价。 */
    @Size(max = 21)
    private String price;

    /** 备注。 */
    @Size(max = 500)
    private String remark;

    /** 冻结来源，影响后续物料计划自动抵扣。 */
    @Size(max = 2)
    @Pattern(regexp = "采购|加工|客供|厂供|库存|代购|包料", message = "请核对物料来源")
    private String mateSource;

    /** 备料属性以中文原文导入。 */
    @Size(max = 1)
    @Pattern(regexp = "是|否", message = "是否备料填是或否")
    private String spareFlag;

    /** 四项同时填写才请求自动补建物料，不根据编码猜测名称或单位。 */
    @Size(max = 160)
    private String newMaterialName;

    /** 新料分类编码。 */
    @Size(max = 100)
    private String newCategoryCode;

    /** 新料采购单位。 */
    @Size(max = 100)
    private String newPurchaseUnit;

    /** 新料工艺单位。 */
    @Size(max = 100)
    private String newProcessUnit;
}
