package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/** 技术资料明细分别授权。新增填写与已有行编辑分离，新增行也须拥有原字段查看权。 */
public final class ProductItemTechFields {
    private ProductItemTechFields() {}

    /** 款号包装模板与箱规查看与修改。 */
    @FieldResource(value = "productItemTechBox", name = "款号包装模板与箱规", purpose = FieldResource.Purpose.OUTPUT)
    public static class Box {
        /** 模板名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "模板名称", editable = true, order = 1)
        private Boolean schemeName;
        /** 箱型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱型", editable = true, order = 2)
        private Boolean name;
        /** 款码编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款码编码", editable = true, order = 3)
        private Boolean styleSize;
        /** 每箱件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每箱件数", editable = true, order = 4)
        private Boolean pieces;
        /** 箱长（厘米）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱长（厘米）", editable = true, order = 5)
        private Boolean boxLength;
        /** 箱宽（厘米）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱宽（厘米）", editable = true, order = 6)
        private Boolean boxWidth;
        /** 箱高（厘米）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱高（厘米）", editable = true, order = 7)
        private Boolean boxHeight;
        /** 空箱重量（千克）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "空箱重量（千克）", editable = true, order = 8)
        private Boolean boxWeight;
        /** 箱内净重（千克）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱内净重（千克）", editable = true, order = 9)
        private Boolean netWeight;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
        private Boolean remark;
        /** 体积（立方米）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "体积（立方米）", editable = false, order = 11)
        private Boolean volume;
        /** 审核状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核状态", editable = false, order = 12)
        private Boolean approvedFlag;
    }

    /** 款号包装模板与箱规新增填写。 */
    @FieldResource(value = "productItemTechBoxCreate", name = "款号包装模板与箱规·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class BoxCreate {
        /** 模板名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "模板名称", editable = true, order = 1)
        private Boolean schemeName;
        /** 箱型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱型", editable = true, order = 2)
        private Boolean name;
        /** 款码编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款码编码", editable = true, order = 3)
        private Boolean styleSize;
        /** 每箱件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每箱件数", editable = true, order = 4)
        private Boolean pieces;
        /** 箱长（厘米）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱长（厘米）", editable = true, order = 5)
        private Boolean boxLength;
        /** 箱宽（厘米）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱宽（厘米）", editable = true, order = 6)
        private Boolean boxWidth;
        /** 箱高（厘米）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱高（厘米）", editable = true, order = 7)
        private Boolean boxHeight;
        /** 空箱重量（千克）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "空箱重量（千克）", editable = true, order = 8)
        private Boolean boxWeight;
        /** 箱内净重（千克）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱内净重（千克）", editable = true, order = 9)
        private Boolean netWeight;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
        private Boolean remark;
    }


    /** 款号配色分码查看与修改。 */
    @FieldResource(value = "productItemTechConsumption", name = "款号配色分码", purpose = FieldResource.Purpose.OUTPUT)
    public static class Consumption {
        /** 配色方案。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配色方案", editable = true, order = 1)
        private Boolean schemeName;
        /** 款号用料行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号用料行", editable = true, order = 2)
        private Boolean materialLineId;
        /** 款色编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色编码", editable = true, order = 3)
        private Boolean styleColor;
        /** 款码编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款码编码", editable = true, order = 4)
        private Boolean styleSize;
        /** 物料色号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料色号", editable = true, order = 5)
        private Boolean colorNumber;
        /** 物料规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料规格", editable = true, order = 6)
        private Boolean specName;
        /** 单耗。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单耗", editable = true, order = 7)
        private Boolean quantity;
        /** 损耗率（%）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率（%）", editable = true, order = 8)
        private Boolean lossRate;
        /** 单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 9)
        private Boolean price;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
        private Boolean remark;
    }

    /** 款号配色分码新增填写。 */
    @FieldResource(value = "productItemTechConsumptionCreate", name = "款号配色分码·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ConsumptionCreate {
        /** 配色方案。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配色方案", editable = true, order = 1)
        private Boolean schemeName;
        /** 款号用料行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号用料行", editable = true, order = 2)
        private Boolean materialLineId;
        /** 款色编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色编码", editable = true, order = 3)
        private Boolean styleColor;
        /** 款码编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款码编码", editable = true, order = 4)
        private Boolean styleSize;
        /** 物料色号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料色号", editable = true, order = 5)
        private Boolean colorNumber;
        /** 物料规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料规格", editable = true, order = 6)
        private Boolean specName;
        /** 单耗。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单耗", editable = true, order = 7)
        private Boolean quantity;
        /** 损耗率（%）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率（%）", editable = true, order = 8)
        private Boolean lossRate;
        /** 单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 9)
        private Boolean price;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
        private Boolean remark;
    }

    /** 款号包装查看与修改。 */
    @FieldResource(value = "productItemTechPack", name = "款号包装", purpose = FieldResource.Purpose.OUTPUT)
    public static class Pack {
        /** 审核状态仅由独立操作维护。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核状态", editable = false, order = 10)
        private Boolean approvedFlag;
        /** 名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 1)
        private Boolean name;
        /** 图片文件。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片文件", editable = true, order = 2)
        private Boolean picture;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 3)
        private Boolean remark;
    }

    /** 款号包装新增填写。 */
    @FieldResource(value = "productItemTechPackCreate", name = "款号包装·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class PackCreate {
        /** 名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 1)
        private Boolean name;
        /** 图片文件。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片文件", editable = true, order = 2)
        private Boolean picture;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 3)
        private Boolean remark;
    }

    /** 款号标准包装。 */
    @FieldResource(value = "productItemTechStandard", name = "款号标准包装", purpose = FieldResource.Purpose.OUTPUT)
    public static class Standard {
        /** 按本套装组成拆分，原包装保持未拆分。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装子款", editable = true, order = 7)
        private Boolean packPartId;
        /** 包装分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装分类", editable = true, order = 1)
        private Boolean schemeName;
        /** 包装名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装名称", editable = true, order = 2)
        private Boolean name;
        /** 款色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色", editable = true, order = 3)
        private Boolean styleColor;
        /** 配发件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配发件数", editable = true, order = 4)
        private Boolean issueQty;
        /** 成品价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品价", editable = true, order = 5)
        private Boolean price;
        /** 说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "说明", editable = true, order = 6)
        private Boolean remark;
    }

    /** 款号标准包装·新增。 */
    @FieldResource(value = "productItemTechStandardCreate", name = "款号标准包装·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class StandardCreate {
        /** 新增子包装时选择本套装组成行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装子款", editable = true, order = 7)
        private Boolean packPartId;
        /** 包装分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装分类", editable = true, order = 1)
        private Boolean schemeName;
        /** 包装名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装名称", editable = true, order = 2)
        private Boolean name;
        /** 款色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色", editable = true, order = 3)
        private Boolean styleColor;
        /** 配发件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配发件数", editable = true, order = 4)
        private Boolean issueQty;
        /** 成品价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品价", editable = true, order = 5)
        private Boolean price;
        /** 说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "说明", editable = true, order = 6)
        private Boolean remark;
    }

    /** 款号报关资料。 */
    @FieldResource(value = "productItemTechCustoms", name = "款号报关资料", purpose = FieldResource.Purpose.OUTPUT)
    public static class Customs {
        /** 国家地区。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "国家地区", editable = true, order = 1)
        private Boolean country;
        /** 税号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税号", editable = true, order = 2)
        private Boolean code;
        /** 报关品名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报关品名", editable = true, order = 3)
        private Boolean name;
        /** 英文品名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文品名", editable = true, order = 4)
        private Boolean englishName;
        /** 报关单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报关单位", editable = true, order = 5)
        private Boolean customsUnit;
        /** 款色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色", editable = true, order = 6)
        private Boolean styleColor;
        /** 吊牌费率（%）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "吊牌费率（%）", editable = true, order = 7)
        private Boolean tagRate;
        /** 报关换算公式。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报关换算公式", editable = true, order = 8)
        private Boolean formula;
        /** 说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "说明", editable = true, order = 9)
        private Boolean remark;
    }

    /** 款号报关资料·新增。 */
    @FieldResource(value = "productItemTechCustomsCreate", name = "款号报关资料·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class CustomsCreate {
        /** 国家地区。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "国家地区", editable = true, order = 1)
        private Boolean country;
        /** 税号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "税号", editable = true, order = 2)
        private Boolean code;
        /** 报关品名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报关品名", editable = true, order = 3)
        private Boolean name;
        /** 英文品名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文品名", editable = true, order = 4)
        private Boolean englishName;
        /** 报关单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报关单位", editable = true, order = 5)
        private Boolean customsUnit;
        /** 款色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色", editable = true, order = 6)
        private Boolean styleColor;
        /** 吊牌费率（%）。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "吊牌费率（%）", editable = true, order = 7)
        private Boolean tagRate;
        /** 报关换算公式。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报关换算公式", editable = true, order = 8)
        private Boolean formula;
        /** 说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "说明", editable = true, order = 9)
        private Boolean remark;
    }

    /** 款号纸样。 */
    @FieldResource(value = "productItemTechPaper", name = "款号纸样", purpose = FieldResource.Purpose.OUTPUT)
    public static class Paper {
        /** 纸样分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纸样分类", editable = true, order = 1)
        private Boolean schemeName;
        /** 纸样编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纸样编号", editable = true, order = 2)
        private Boolean code;
        /** 纸样名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纸样名称", editable = true, order = 3)
        private Boolean name;
        /** 制版日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制版日期", editable = true, order = 4)
        private Boolean paperDate;
        /** 预览图。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预览图", editable = true, order = 5)
        private Boolean picture;
        /** 纸样原文件。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纸样原文件", editable = true, order = 6)
        private Boolean paperFile;
        /** 说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "说明", editable = true, order = 7)
        private Boolean remark;
        /** 审核状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核状态", editable = false, order = 8)
        private Boolean approvedFlag;
    }

    /** 款号纸样·新增。 */
    @FieldResource(value = "productItemTechPaperCreate", name = "款号纸样·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class PaperCreate {
        /** 纸样分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纸样分类", editable = true, order = 1)
        private Boolean schemeName;
        /** 纸样编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纸样编号", editable = true, order = 2)
        private Boolean code;
        /** 纸样名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纸样名称", editable = true, order = 3)
        private Boolean name;
        /** 制版日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制版日期", editable = true, order = 4)
        private Boolean paperDate;
        /** 预览图。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预览图", editable = true, order = 5)
        private Boolean picture;
        /** 纸样原文件。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纸样原文件", editable = true, order = 6)
        private Boolean paperFile;
        /** 说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "说明", editable = true, order = 7)
        private Boolean remark;
    }

    /** 款号图样。 */
    @FieldResource(value = "productItemTechPattern", name = "款号图样", purpose = FieldResource.Purpose.OUTPUT)
    public static class Pattern {
        /** 图样编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图样编号", editable = true, order = 1)
        private Boolean code;
        /** 图样名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图样名称", editable = true, order = 2)
        private Boolean name;
        /** 关联纸样。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联纸样", editable = true, order = 3)
        private Boolean paperId;
        /** 图样图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图样图片", editable = true, order = 4)
        private Boolean picture;
        /** 工艺要求。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺要求", editable = true, order = 5)
        private Boolean processRemark;
        /** 图样单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图样单价", editable = true, order = 6)
        private Boolean price;
        /** 说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "说明", editable = true, order = 7)
        private Boolean remark;
    }

    /** 款号图样·新增。 */
    @FieldResource(value = "productItemTechPatternCreate", name = "款号图样·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class PatternCreate {
        /** 图样编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图样编号", editable = true, order = 1)
        private Boolean code;
        /** 图样名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图样名称", editable = true, order = 2)
        private Boolean name;
        /** 关联纸样。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联纸样", editable = true, order = 3)
        private Boolean paperId;
        /** 图样图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图样图片", editable = true, order = 4)
        private Boolean picture;
        /** 工艺要求。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺要求", editable = true, order = 5)
        private Boolean processRemark;
        /** 图样单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图样单价", editable = true, order = 6)
        private Boolean price;
        /** 说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "说明", editable = true, order = 7)
        private Boolean remark;
    }

    /** 款号洗唛查看与修改。 */
    @FieldResource(value = "productItemTechWash", name = "款号洗唛", purpose = FieldResource.Purpose.OUTPUT)
    public static class Wash {
        /** 洗唛编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "洗唛编码", editable = true, order = 1)
        private Boolean code;
        /** 名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 2)
        private Boolean name;
        /** 国家地区。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "国家地区", editable = true, order = 3)
        private Boolean country;
        /** 图片文件。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片文件", editable = true, order = 4)
        private Boolean picture;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
        /** 洗涤图示名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "洗涤图示名称", editable = true, order = 6)
        private Boolean washSymbol;
        /** 面料成分。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面料成分", editable = true, order = 7)
        private Boolean composition;
    }

    /** 款号洗唛新增填写。 */
    @FieldResource(value = "productItemTechWashCreate", name = "款号洗唛·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class WashCreate {
        /** 洗唛编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "洗唛编码", editable = true, order = 1)
        private Boolean code;
        /** 名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 2)
        private Boolean name;
        /** 国家地区。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "国家地区", editable = true, order = 3)
        private Boolean country;
        /** 图片文件。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片文件", editable = true, order = 4)
        private Boolean picture;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
        /** 洗涤图示名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "洗涤图示名称", editable = true, order = 6)
        private Boolean washSymbol;
        /** 面料成分。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面料成分", editable = true, order = 7)
        private Boolean composition;
    }

    /** 款号其他费用查看与修改。 */
    @FieldResource(value = "productItemTechFee", name = "款号其他费用", purpose = FieldResource.Purpose.OUTPUT)
    public static class Fee {
        /** 审核状态仅由独立操作维护。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核状态", editable = false, order = 10)
        private Boolean approvedFlag;
        /** 名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 1)
        private Boolean name;
        /** 单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用金额", editable = true, order = 2)
        private Boolean price;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 3)
        private Boolean remark;
    }

    /** 款号其他费用新增填写。 */
    @FieldResource(value = "productItemTechFeeCreate", name = "款号其他费用·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class FeeCreate {
        /** 名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 1)
        private Boolean name;
        /** 单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "费用金额", editable = true, order = 2)
        private Boolean price;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 3)
        private Boolean remark;
    }

    /** 款号尺寸推码。 */
    @FieldResource(value = "productItemTechGrade", name = "款号尺寸推码", purpose = FieldResource.Purpose.OUTPUT)
    public static class Grade {
        /** 部位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 1)
        private Boolean name;
        /** 款码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款码", editable = true, order = 2)
        private Boolean styleSize;
        /** 尺寸单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸单位", editable = true, order = 3)
        private Boolean measureUnit;
        /** 实测尺寸。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实测尺寸", editable = true, order = 4)
        private Boolean measureValue;
        /** 正公差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "正公差", editable = true, order = 5)
        private Boolean positiveError;
        /** 负公差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "负公差", editable = true, order = 6)
        private Boolean negativeError;
        /** 洗后尺寸。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "洗后尺寸", editable = true, order = 7)
        private Boolean washValue;
        /** 原始尺寸。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原始尺寸", editable = true, order = 8)
        private Boolean originalValue;
        /** 客户尺寸。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户尺寸", editable = true, order = 9)
        private Boolean customerValue;
        /** 前档差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "前档差", editable = true, order = 10)
        private Boolean stepBefore;
        /** 后档差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "后档差", editable = true, order = 11)
        private Boolean stepAfter;
        /** 逐码档差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "逐码档差", editable = true, order = 12)
        private Boolean stepOverride;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 13)
        private Boolean remark;
        /** 审核状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核状态", editable = false, order = 14)
        private Boolean approvedFlag;
    }

    /** 款号尺寸推码·新增。 */
    @FieldResource(value = "productItemTechGradeCreate", name = "款号尺寸推码·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class GradeCreate {
        /** 部位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 1)
        private Boolean name;
        /** 款码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款码", editable = true, order = 2)
        private Boolean styleSize;
        /** 尺寸单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸单位", editable = true, order = 3)
        private Boolean measureUnit;
        /** 实测尺寸。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实测尺寸", editable = true, order = 4)
        private Boolean measureValue;
        /** 正公差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "正公差", editable = true, order = 5)
        private Boolean positiveError;
        /** 负公差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "负公差", editable = true, order = 6)
        private Boolean negativeError;
        /** 洗后尺寸。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "洗后尺寸", editable = true, order = 7)
        private Boolean washValue;
        /** 原始尺寸。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原始尺寸", editable = true, order = 8)
        private Boolean originalValue;
        /** 客户尺寸。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户尺寸", editable = true, order = 9)
        private Boolean customerValue;
        /** 前档差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "前档差", editable = true, order = 10)
        private Boolean stepBefore;
        /** 后档差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "后档差", editable = true, order = 11)
        private Boolean stepAfter;
        /** 逐码档差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "逐码档差", editable = true, order = 12)
        private Boolean stepOverride;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 13)
        private Boolean remark;
    }

    /** 款号定制量体。 */
    @FieldResource(value = "productItemTechFitting", name = "款号定制量体", purpose = FieldResource.Purpose.OUTPUT)
    public static class Fitting {
        /** 量体姓名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "量体姓名", editable = true, order = 1)
        private Boolean personName;
        /** 工号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工号", editable = true, order = 2)
        private Boolean personCode;
        /** 部门。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部门", editable = true, order = 3)
        private Boolean departmentName;
        /** 部位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 4)
        private Boolean name;
        /** 尺寸单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸单位", editable = true, order = 5)
        private Boolean measureUnit;
        /** 实测尺寸。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实测尺寸", editable = true, order = 6)
        private Boolean measureValue;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
        private Boolean remark;
    }

    /** 款号客户尺寸查看及修改。 */
    @FieldResource(value = "productItemTechCustomer", name = "款号客户尺寸", purpose = FieldResource.Purpose.OUTPUT)
    public static class Customer {
        /** 姓名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "姓名", editable = true, order = 1)
        private Boolean personName;
        /** 工号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工号", editable = true, order = 2)
        private Boolean personCode;
        /** 部门。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部门", editable = true, order = 3)
        private Boolean departmentName;
        /** 内部裁剪号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "内部裁剪号", editable = true, order = 4)
        private Boolean internalCutNo;
        /** 配套号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配套号", editable = true, order = 5)
        private Boolean matchNo;
        /** 部门号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部门号", editable = true, order = 6)
        private Boolean deptNo;
        /** 裁剪号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "裁剪号", editable = true, order = 7)
        private Boolean cutNo;
        /** 性别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "性别", editable = true, order = 8)
        private Boolean sex;
        /** 配置。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配置", editable = true, order = 9)
        private Boolean deploy;
        /** 部位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 10)
        private Boolean name;
        /** 客户尺寸原文。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户尺寸原文", editable = true, order = 11)
        private Boolean sizeText;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 12)
        private Boolean remark;
        /** 审核状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核状态", editable = false, order = 13)
        private Boolean approvedFlag;
    }

    /** 款号客户尺寸新增。 */
    @FieldResource(value = "productItemTechCustomerCreate", name = "款号客户尺寸·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class CustomerCreate {
        /** 姓名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "姓名", editable = true, order = 1)
        private Boolean personName;
        /** 工号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工号", editable = true, order = 2)
        private Boolean personCode;
        /** 部门。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部门", editable = true, order = 3)
        private Boolean departmentName;
        /** 内部裁剪号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "内部裁剪号", editable = true, order = 4)
        private Boolean internalCutNo;
        /** 配套号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配套号", editable = true, order = 5)
        private Boolean matchNo;
        /** 部门号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部门号", editable = true, order = 6)
        private Boolean deptNo;
        /** 裁剪号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "裁剪号", editable = true, order = 7)
        private Boolean cutNo;
        /** 性别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "性别", editable = true, order = 8)
        private Boolean sex;
        /** 配置。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配置", editable = true, order = 9)
        private Boolean deploy;
        /** 部位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 10)
        private Boolean name;
        /** 客户尺寸原文。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户尺寸原文", editable = true, order = 11)
        private Boolean sizeText;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 12)
        private Boolean remark;
    }

    /** 款号定制量体·新增。 */
    @FieldResource(value = "productItemTechFittingCreate", name = "款号定制量体·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class FittingCreate {
        /** 量体姓名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "量体姓名", editable = true, order = 1)
        private Boolean personName;
        /** 工号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工号", editable = true, order = 2)
        private Boolean personCode;
        /** 部门。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部门", editable = true, order = 3)
        private Boolean departmentName;
        /** 部位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 4)
        private Boolean name;
        /** 尺寸单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸单位", editable = true, order = 5)
        private Boolean measureUnit;
        /** 实测尺寸。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实测尺寸", editable = true, order = 6)
        private Boolean measureValue;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
        private Boolean remark;
    }

    /** 款号充绒。 */
    @FieldResource(value = "productItemTechFill", name = "款号充绒", purpose = FieldResource.Purpose.OUTPUT)
    public static class Fill {
        /** 部位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 1)
        private Boolean name;
        /** 款码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款码", editable = true, order = 2)
        private Boolean styleSize;
        /** 面积。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面积", editable = true, order = 3)
        private Boolean fillArea;
        /** 充绒系数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "充绒系数", editable = true, order = 4)
        private Boolean fillRate;
        /** 部位图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位图片", editable = true, order = 5)
        private Boolean picture;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 6)
        private Boolean remark;
        /** 审核状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核状态", editable = false, order = 7)
        private Boolean approvedFlag;
        /** 充绒重量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "充绒重量", editable = false, order = 8)
        private Boolean fillWeight;
    }

    /** 款号充绒·新增。 */
    @FieldResource(value = "productItemTechFillCreate", name = "款号充绒·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class FillCreate {
        /** 部位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 1)
        private Boolean name;
        /** 款码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款码", editable = true, order = 2)
        private Boolean styleSize;
        /** 面积。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面积", editable = true, order = 3)
        private Boolean fillArea;
        /** 充绒系数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "充绒系数", editable = true, order = 4)
        private Boolean fillRate;
        /** 部位图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位图片", editable = true, order = 5)
        private Boolean picture;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 6)
        private Boolean remark;
    }
}
