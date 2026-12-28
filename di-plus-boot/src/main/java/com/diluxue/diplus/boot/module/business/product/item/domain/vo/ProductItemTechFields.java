package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/** 四组明细分别授权。新增填写与已有行编辑分离，新增行也须拥有原字段查看权。 */
public final class ProductItemTechFields {
    private ProductItemTechFields() {}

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
}
