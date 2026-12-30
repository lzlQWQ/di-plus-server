package com.diluxue.diplus.boot.module.business.supply.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;

/** 独立登记各单据的查看、编辑及新增权限。只用作目录，输出在投影前同时校验来源。 */
public final class SupplyFields {
    private SupplyFields() {}

    /**
     * 供货表单、选项和排产下钻共用的只读关联。原明细值仍是唯一的保存值。
     * @param source 服务端按实际档案或业务单据核定的页面资源
     * @param id 经数据范围校验的来源主表键，以十进制字符串保留精度
     */
    public record Reference(String source, String id) {}

    @FieldResource(value = "supplySubject", name = "凭证科目", purpose = FieldResource.Purpose.OUTPUT)
    public static class Subject {
        /** 已审核科目的层级调整单独授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上级科目", editable = true, order = 9)
        private Boolean parentId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 5)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 6)
        private Boolean name;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "科目类别", editable = true, order = 7)
        private Boolean category;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 8)
        private Boolean remark;
    }

    @FieldResource(value = "supplySubjectCreate", name = "凭证科目·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class SubjectCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 2)
        private Boolean name;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "科目类别", editable = true, order = 3)
        private Boolean category;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 4)
        private Boolean remark;
    }

    @FieldResource(value = "supplyFabricDelivery", name = "面料送货单", purpose = FieldResource.Purpose.OUTPUT)
    public static class FabricDelivery {
        /** 由通用编号服务生成，不能手填。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送货条码", editable = false, order = 31)
        private Boolean deliveryBarcode;
        /** 送货总量中免计价的赠量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其中赠量", editable = true, order = 32)
        private Boolean giftQuantity;
        /** 送货单据图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送货图片", editable = true, order = 33)
        private Boolean deliveryImages;
        /** 由签收动作改变。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "签收状态", editable = false, order = 34)
        private Boolean signed;
        /** 允许从订单计划指定本批真实用料。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单用料", editable = true, order = 35)
        private Boolean demand;
        /** 已审检验量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已审检验量", editable = false, order = 90)
        private Boolean inspectedQuantity;
        /** 已检匹数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已检匹数", editable = false, order = 91)
        private Boolean inspectedRolls;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 5)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 6)
        private Boolean unit;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 7)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色色号", editable = false, order = 8)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商", editable = false, order = 9)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送货日期", editable = true, order = 10)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购明细", editable = true, order = 11)
        private Boolean purchaseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = true, order = 12)
        private Boolean batch;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷号", editable = true, order = 13)
        private Boolean rollNumber;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送货数量", editable = true, order = 14)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商送货单号", editable = true, order = 15)
        private Boolean supplierNo;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预计到货日期", editable = true, order = 16)
        private Boolean dueDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "毛重（千克）", editable = true, order = 17)
        private Boolean grossWeight;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "净重（千克）", editable = true, order = 18)
        private Boolean netWeight;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 19)
        private Boolean remark;
    }

    @FieldResource(value = "supplyFabricDeliveryCreate", name = "面料送货单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class FabricDeliveryCreate {
        /** 新建送货时录入本批赠量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其中赠量", editable = true, order = 32)
        private Boolean giftQuantity;
        /** 新建送货时绑定送货图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送货图片", editable = true, order = 33)
        private Boolean deliveryImages;
        /** 新建送货时指定订单用料。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单用料", editable = true, order = 35)
        private Boolean demand;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送货日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购明细", editable = true, order = 2)
        private Boolean purchaseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = true, order = 3)
        private Boolean batch;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷号", editable = true, order = 4)
        private Boolean rollNumber;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送货数量", editable = true, order = 5)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商送货单号", editable = true, order = 6)
        private Boolean supplierNo;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预计到货日期", editable = true, order = 7)
        private Boolean dueDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "毛重（千克）", editable = true, order = 8)
        private Boolean grossWeight;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "净重（千克）", editable = true, order = 9)
        private Boolean netWeight;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
        private Boolean remark;
    }

    @FieldResource(value = "supplyAccessoryDelivery", name = "辅料送货单", purpose = FieldResource.Purpose.OUTPUT)
    public static class AccessoryDelivery extends FabricDelivery {}

    @FieldResource(value = "supplyAccessoryDeliveryCreate", name = "辅料送货单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class AccessoryDeliveryCreate extends FabricDeliveryCreate {}

    @FieldResource(value = "supplyReceipt", name = "采购收货", purpose = FieldResource.Purpose.OUTPUT)
    public static class Receipt {
        /** 从同一送货行按收货次序带入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其中赠量", editable = false, order = 88)
        private Boolean giftQuantity;
        /** 采购关联订单用料。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购关联订单用料", editable = true, order = 90)
        private Boolean demand;
        /** 卷码或供应商框码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷码或供应商框码", editable = true, order = 91)
        private Boolean materialBarcode;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商送货单", editable = true, order = 16)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 5)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 6)
        private Boolean unit;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 7)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色色号", editable = false, order = 8)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购明细", editable = true, order = 9)
        private Boolean purchaseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = true, order = 10)
        private Boolean batch;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 11)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 12)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 13)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 14)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 15)
        private Boolean remark;
    }

    @FieldResource(value = "supplyReceiptCreate", name = "采购收货·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ReceiptCreate {
        /** 采购关联订单用料。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购关联订单用料", editable = true, order = 90)
        private Boolean demand;
        /** 卷码或供应商框码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷码或供应商框码", editable = true, order = 91)
        private Boolean materialBarcode;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商送货单", editable = true, order = 7)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购明细", editable = true, order = 2)
        private Boolean purchaseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 3)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = true, order = 4)
        private Boolean batch;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 5)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 6)
        private Boolean remark;
    }

    @FieldResource(value = "supplyQuality", name = "来料质检", purpose = FieldResource.Purpose.OUTPUT)
    public static class Quality {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 5)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 6)
        private Boolean unit;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 7)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色色号", editable = false, order = 8)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购明细", editable = false, order = 9)
        private Boolean purchaseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = false, order = 10)
        private Boolean batch;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = false, order = 11)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 12)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 13)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 14)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 15)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不合格数", editable = true, order = 16)
        private Boolean rejected;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷说明", editable = true, order = 17)
        private Boolean defect;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
    }

    @FieldResource(value = "supplyQualityCreate", name = "来料质检·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class QualityCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 3)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不合格数", editable = true, order = 4)
        private Boolean rejected;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷说明", editable = true, order = 5)
        private Boolean defect;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 6)
        private Boolean remark;
    }

    /** 面料检验单，沿用来料质检的字段定义，授权按本资源独立登记。 */
    @FieldResource(value = "supplyFabricQuality", name = "面料检验单", purpose = FieldResource.Purpose.OUTPUT)
    public static class FabricQuality extends Quality {
        /** 复检生成的库存盘点单编号，另查库存单授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "短码盘点单号", editable = false, order = 195)
        private Boolean countNumber;
        /** 提交状态只由流程动作修改。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "提交状态", editable = false, order = 90)
        private Boolean submitted;
        /** 扣分判定不接受客户端改写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "扣分判定", editable = false, order = 91)
        private Boolean scoreResult;
        /** 检验客户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验客户", editable = true, order = 60)
        private Boolean qualityCustomerId;
        /** 理化明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化明细", editable = true, order = 61)
        private Boolean tests;
        /** 理化项目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化项目", editable = true, order = 62)
        private Boolean testName;
        /** 理化单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化单位", editable = true, order = 63)
        private Boolean testUnit;
        /** 理化下限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化下限", editable = true, order = 64)
        private Boolean testMin;
        /** 理化上限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化上限", editable = true, order = 65)
        private Boolean testMax;
        /** 理化实测值。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化实测值", editable = true, order = 66)
        private Boolean testValue;
        /** 级别值域。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "级别值域", editable = true, order = 87)
        private Boolean levelValues;
        /** 合格级别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合格级别", editable = true, order = 88)
        private Boolean levelAccepted;
        /** 实测级别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实测级别", editable = true, order = 89)
        private Boolean levelActual;
        /** 供应商单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商单位", editable = true, order = 76)
        private Boolean supplierUnit;
        /** 卷换算率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷换算率", editable = true, order = 77)
        private Boolean rollRate;
        /** 供应商转物料方向。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商转物料方向", editable = true, order = 78)
        private Boolean rateMode;
        /** 卷录入单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷录入单位", editable = true, order = 79)
        private Boolean inputUnit;
        /** 供应商实检量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商实检量", editable = true, order = 80)
        private Boolean supplierMeasured;
        /** 检验等级。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验等级", editable = true, order = 81)
        private Boolean inspectionLevel;
        /** 色光。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色光", editable = true, order = 82)
        private Boolean colorLight;
        /** 中边差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "中边差", editable = true, order = 83)
        private Boolean edgeDifference;
        /** 头尾差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "头尾差", editable = true, order = 84)
        private Boolean endDifference;
        /** 纬斜。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纬斜", editable = true, order = 85)
        private Boolean skew;
        /** 手感。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "手感", editable = true, order = 86)
        private Boolean handFeel;
        /** 缸号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缸号", editable = true, order = 67)
        private Boolean dyeLot;
        /** 色组。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色组", editable = true, order = 68)
        private Boolean shade;
        /** 色差值。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色差值", editable = true, order = 69)
        private Boolean deltaE;
        /** 理化判定。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化判定", editable = false, order = 70)
        private Boolean testResult;
        /** 检验方案版本。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验方案版本", editable = false, order = 71)
        private Boolean qualityPlanId;
        /** 检验方案名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验方案名称", editable = false, order = 72)
        private Boolean qualityPlanName;
        /** 方案检验要求。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案检验要求", editable = false, order = 73)
        private Boolean qualityRequirement;
        /** 方案色差容限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案色差容限", editable = false, order = 74)
        private Boolean qualityTolerance;
        /** 方案生效日。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案生效日", editable = false, order = 75)
        private Boolean qualityDate;
        /** 逐卷明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "逐卷明细", editable = true, order = 27)
        private Boolean rolls;
        /** 受检卷号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "受检卷号", editable = true, order = 28)
        private Boolean rollNo;
        /** 卷实测数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷实测数量", editable = true, order = 29)
        private Boolean rollQuantity;
        /** 卷不良数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷不良数量", editable = true, order = 30)
        private Boolean rollRejected;
        /** 缺陷明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷明细", editable = true, order = 31)
        private Boolean flaws;
        /** 缺陷卷号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷卷号", editable = true, order = 32)
        private Boolean flawRollNo;
        /** 缺陷名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷名称", editable = true, order = 33)
        private Boolean flawName;
        /** 缺陷位置。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷位置", editable = true, order = 34)
        private Boolean flawPosition;
        /** 缺陷扣分。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷扣分", editable = true, order = 35)
        private Boolean flawPoints;
        /** 缺陷数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷数量", editable = true, order = 36)
        private Boolean flawQuantity;
        /** 分项缺陷图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分项缺陷图片", editable = true, order = 37)
        private Boolean flawImages;
        /** 来源类型授权，见 {@link InspectionSource}。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验来源类型", editable = true, order = 25)
        private Boolean sourceType;
        /** 图片文件的引用授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷图片", editable = true, order = 26)
        private Boolean defectImages;
        /** 检验员的字段授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验员", editable = true, order = 19)
        private Boolean inspectorId;
        /** 检验方式，见 {@link InspectionType}的字段授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验方式", editable = true, order = 20)
        private Boolean inspectionType;
        /** 实抽数量的字段授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实抽数量", editable = true, order = 21)
        private Boolean sampleQuantity;
        /** 检验项目的字段授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验项目", editable = true, order = 22)
        private Boolean inspectionItems;
        /** 合格数的字段授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合格数", editable = false, order = 23)
        private Boolean accepted;
        /** 检验结果的字段授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验结果", editable = false, order = 24)
        private Boolean result;
    }

    /** 面料检验单·新增，沿用来料质检的字段定义，授权按本资源独立登记。 */
    @FieldResource(value = "supplyFabricQualityCreate", name = "面料检验单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class FabricQualityCreate extends QualityCreate {
        /** 检验客户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验客户", editable = true, order = 60)
        private Boolean qualityCustomerId;
        /** 理化明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化明细", editable = true, order = 61)
        private Boolean tests;
        /** 理化项目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化项目", editable = true, order = 62)
        private Boolean testName;
        /** 理化单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化单位", editable = true, order = 63)
        private Boolean testUnit;
        /** 理化下限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化下限", editable = true, order = 64)
        private Boolean testMin;
        /** 理化上限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化上限", editable = true, order = 65)
        private Boolean testMax;
        /** 理化实测值。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化实测值", editable = true, order = 66)
        private Boolean testValue;
        /** 级别值域。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "级别值域", editable = true, order = 87)
        private Boolean levelValues;
        /** 合格级别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合格级别", editable = true, order = 88)
        private Boolean levelAccepted;
        /** 实测级别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实测级别", editable = true, order = 89)
        private Boolean levelActual;
        /** 供应商单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商单位", editable = true, order = 76)
        private Boolean supplierUnit;
        /** 卷换算率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷换算率", editable = true, order = 77)
        private Boolean rollRate;
        /** 供应商转物料方向。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商转物料方向", editable = true, order = 78)
        private Boolean rateMode;
        /** 卷录入单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷录入单位", editable = true, order = 79)
        private Boolean inputUnit;
        /** 供应商实检量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商实检量", editable = true, order = 80)
        private Boolean supplierMeasured;
        /** 检验等级。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验等级", editable = true, order = 81)
        private Boolean inspectionLevel;
        /** 色光。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色光", editable = true, order = 82)
        private Boolean colorLight;
        /** 中边差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "中边差", editable = true, order = 83)
        private Boolean edgeDifference;
        /** 头尾差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "头尾差", editable = true, order = 84)
        private Boolean endDifference;
        /** 纬斜。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纬斜", editable = true, order = 85)
        private Boolean skew;
        /** 手感。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "手感", editable = true, order = 86)
        private Boolean handFeel;
        /** 缸号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缸号", editable = true, order = 67)
        private Boolean dyeLot;
        /** 色组。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色组", editable = true, order = 68)
        private Boolean shade;
        /** 色差值。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色差值", editable = true, order = 69)
        private Boolean deltaE;
        /** 逐卷明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "逐卷明细", editable = true, order = 27)
        private Boolean rolls;
        /** 受检卷号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "受检卷号", editable = true, order = 28)
        private Boolean rollNo;
        /** 卷实测数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷实测数量", editable = true, order = 29)
        private Boolean rollQuantity;
        /** 卷不良数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷不良数量", editable = true, order = 30)
        private Boolean rollRejected;
        /** 缺陷明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷明细", editable = true, order = 31)
        private Boolean flaws;
        /** 缺陷卷号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷卷号", editable = true, order = 32)
        private Boolean flawRollNo;
        /** 缺陷名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷名称", editable = true, order = 33)
        private Boolean flawName;
        /** 缺陷位置。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷位置", editable = true, order = 34)
        private Boolean flawPosition;
        /** 缺陷扣分。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷扣分", editable = true, order = 35)
        private Boolean flawPoints;
        /** 缺陷数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷数量", editable = true, order = 36)
        private Boolean flawQuantity;
        /** 分项缺陷图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分项缺陷图片", editable = true, order = 37)
        private Boolean flawImages;
        /** 来源类型授权，见 {@link InspectionSource}。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验来源类型", editable = true, order = 25)
        private Boolean sourceType;
        /** 图片文件的引用授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷图片", editable = true, order = 26)
        private Boolean defectImages;
        /** 检验员的新增填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验员", editable = true, order = 7)
        private Boolean inspectorId;
        /** 检验方式，见 {@link InspectionType}的新增填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验方式", editable = true, order = 8)
        private Boolean inspectionType;
        /** 实抽数量的新增填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实抽数量", editable = true, order = 9)
        private Boolean sampleQuantity;
        /** 检验项目的新增填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验项目", editable = true, order = 10)
        private Boolean inspectionItems;
    }

    /** 辅料检验单，沿用来料质检的字段定义，授权按本资源独立登记。 */
    @FieldResource(value = "supplyAccessoryQuality", name = "辅料检验单", purpose = FieldResource.Purpose.OUTPUT)
    public static class AccessoryQuality extends Quality {
        /** 提交状态只由流程动作修改。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "提交状态", editable = false, order = 90)
        private Boolean submitted;
        /** 检验客户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验客户", editable = true, order = 60)
        private Boolean qualityCustomerId;
        /** 理化明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化明细", editable = true, order = 61)
        private Boolean tests;
        /** 理化项目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化项目", editable = true, order = 62)
        private Boolean testName;
        /** 理化单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化单位", editable = true, order = 63)
        private Boolean testUnit;
        /** 理化下限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化下限", editable = true, order = 64)
        private Boolean testMin;
        /** 理化上限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化上限", editable = true, order = 65)
        private Boolean testMax;
        /** 理化实测值。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化实测值", editable = true, order = 66)
        private Boolean testValue;
        /** 级别值域。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "级别值域", editable = true, order = 87)
        private Boolean levelValues;
        /** 合格级别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合格级别", editable = true, order = 88)
        private Boolean levelAccepted;
        /** 实测级别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实测级别", editable = true, order = 89)
        private Boolean levelActual;
        /** 理化判定。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化判定", editable = false, order = 67)
        private Boolean testResult;
        /** 检验方案版本。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验方案版本", editable = false, order = 68)
        private Boolean qualityPlanId;
        /** 检验方案名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验方案名称", editable = false, order = 69)
        private Boolean qualityPlanName;
        /** 方案检验要求。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案检验要求", editable = false, order = 70)
        private Boolean qualityRequirement;
        /** 方案色差容限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案色差容限", editable = false, order = 71)
        private Boolean qualityTolerance;
        /** 方案生效日。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案生效日", editable = false, order = 72)
        private Boolean qualityDate;
        /** 抽样水平。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "抽样水平", editable = true, order = 27)
        private Boolean samplingLevel;
        /** 接收质量限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接收质量限", editable = true, order = 28)
        private Boolean qualityLevel;
        /** 缺陷明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷明细", editable = true, order = 29)
        private Boolean flaws;
        /** 缺陷名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷名称", editable = true, order = 31)
        private Boolean flawName;
        /** 缺陷位置。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷位置", editable = true, order = 32)
        private Boolean flawPosition;
        /** 缺陷扣分。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷扣分", editable = true, order = 33)
        private Boolean flawPoints;
        /** 缺陷数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷数量", editable = true, order = 34)
        private Boolean flawQuantity;
        /** 分项缺陷图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分项缺陷图片", editable = true, order = 35)
        private Boolean flawImages;
        /** 应抽样本量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "应抽样本量", editable = false, order = 36)
        private Boolean aqlSample;
        /** 接收数上限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接收数上限", editable = false, order = 37)
        private Boolean aqlAc;
        /** 拒收数下限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "拒收数下限", editable = false, order = 38)
        private Boolean aqlRe;
        /** 抽样判定。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "抽样判定", editable = false, order = 39)
        private Boolean aqlResult;
        /** 来源类型授权，见 {@link InspectionSource}。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验来源类型", editable = true, order = 25)
        private Boolean sourceType;
        /** 图片文件的引用授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷图片", editable = true, order = 26)
        private Boolean defectImages;
        /** 检验员的字段授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验员", editable = true, order = 19)
        private Boolean inspectorId;
        /** 检验方式，见 {@link InspectionType}的字段授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验方式", editable = true, order = 20)
        private Boolean inspectionType;
        /** 实抽数量的字段授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实抽数量", editable = true, order = 21)
        private Boolean sampleQuantity;
        /** 检验项目的字段授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验项目", editable = true, order = 22)
        private Boolean inspectionItems;
        /** 合格数的字段授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合格数", editable = false, order = 23)
        private Boolean accepted;
        /** 检验结果的字段授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验结果", editable = false, order = 24)
        private Boolean result;
    }

    /** 辅料检验单·新增，沿用来料质检的字段定义，授权按本资源独立登记。 */
    @FieldResource(value = "supplyAccessoryQualityCreate", name = "辅料检验单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class AccessoryQualityCreate extends QualityCreate {
        /** 检验客户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验客户", editable = true, order = 60)
        private Boolean qualityCustomerId;
        /** 理化明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化明细", editable = true, order = 61)
        private Boolean tests;
        /** 理化项目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化项目", editable = true, order = 62)
        private Boolean testName;
        /** 理化单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化单位", editable = true, order = 63)
        private Boolean testUnit;
        /** 理化下限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化下限", editable = true, order = 64)
        private Boolean testMin;
        /** 理化上限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化上限", editable = true, order = 65)
        private Boolean testMax;
        /** 理化实测值。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "理化实测值", editable = true, order = 66)
        private Boolean testValue;
        /** 级别值域。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "级别值域", editable = true, order = 87)
        private Boolean levelValues;
        /** 合格级别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合格级别", editable = true, order = 88)
        private Boolean levelAccepted;
        /** 实测级别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实测级别", editable = true, order = 89)
        private Boolean levelActual;
        /** 抽样水平。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "抽样水平", editable = true, order = 27)
        private Boolean samplingLevel;
        /** 接收质量限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接收质量限", editable = true, order = 28)
        private Boolean qualityLevel;
        /** 缺陷明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷明细", editable = true, order = 29)
        private Boolean flaws;
        /** 缺陷名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷名称", editable = true, order = 31)
        private Boolean flawName;
        /** 缺陷位置。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷位置", editable = true, order = 32)
        private Boolean flawPosition;
        /** 缺陷扣分。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷扣分", editable = true, order = 33)
        private Boolean flawPoints;
        /** 缺陷数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷数量", editable = true, order = 34)
        private Boolean flawQuantity;
        /** 分项缺陷图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分项缺陷图片", editable = true, order = 35)
        private Boolean flawImages;
        /** 来源类型授权，见 {@link InspectionSource}。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验来源类型", editable = true, order = 25)
        private Boolean sourceType;
        /** 图片文件的引用授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷图片", editable = true, order = 26)
        private Boolean defectImages;
        /** 检验员的新增填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验员", editable = true, order = 7)
        private Boolean inspectorId;
        /** 检验方式，见 {@link InspectionType}的新增填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验方式", editable = true, order = 8)
        private Boolean inspectionType;
        /** 实抽数量的新增填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实抽数量", editable = true, order = 9)
        private Boolean sampleQuantity;
        /** 检验项目的新增填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验项目", editable = true, order = 10)
        private Boolean inspectionItems;
    }

    @FieldResource(value = "supplyInbound", name = "采购入库", purpose = FieldResource.Purpose.OUTPUT)
    public static class Inbound {
        /** 通过来料检验追溯至收货赠量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其中赠量", editable = false, order = 88)
        private Boolean giftQuantity;
        /** 入库方式。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入库方式", editable = true, order = 90)
        private Boolean inboundMode;
        /** 卷码或供应商框码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷码或供应商框码", editable = true, order = 91)
        private Boolean materialBarcode;
        /** 财审状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审状态", editable = false, order = 92)
        private Boolean financeChecked;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 5)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 6)
        private Boolean unit;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 7)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色色号", editable = false, order = 8)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购明细", editable = false, order = 9)
        private Boolean purchaseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = false, order = 10)
        private Boolean batch;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = false, order = 11)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 12)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = true, order = 13)
        private Boolean binId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存", editable = false, order = 14)
        private Boolean balance;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用", editable = false, order = 15)
        private Boolean available;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 16)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 17)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 18)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 19)
        private Boolean remark;
    }

    @FieldResource(value = "supplyInboundCreate", name = "采购入库·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class InboundCreate {
        /** 入库方式。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入库方式", editable = true, order = 90)
        private Boolean inboundMode;
        /** 卷码或供应商框码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷码或供应商框码", editable = true, order = 91)
        private Boolean materialBarcode;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = true, order = 3)
        private Boolean binId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 4)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
    }

    @FieldResource(value = "supplyReject", name = "不良退货", purpose = FieldResource.Purpose.OUTPUT)
    public static class Reject {
        /** 卷码或供应商框码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷码或供应商框码", editable = false, order = 90)
        private Boolean materialBarcode;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 5)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 6)
        private Boolean unit;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 7)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色色号", editable = false, order = 8)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购明细", editable = false, order = 9)
        private Boolean purchaseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = false, order = 10)
        private Boolean batch;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = false, order = 11)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 12)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 13)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 14)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 15)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 16)
        private Boolean remark;
    }

    @FieldResource(value = "supplyRejectCreate", name = "不良退货·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class RejectCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 3)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 4)
        private Boolean remark;
    }

    @FieldResource(value = "supplyReturn", name = "采购退货", purpose = FieldResource.Purpose.OUTPUT)
    public static class Return {
        /** 卷码或供应商框码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷码或供应商框码", editable = false, order = 90)
        private Boolean materialBarcode;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 5)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 6)
        private Boolean unit;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 7)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色色号", editable = false, order = 8)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购明细", editable = false, order = 9)
        private Boolean purchaseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = false, order = 10)
        private Boolean batch;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = false, order = 11)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 12)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 13)
        private Boolean binId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 14)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 15)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 16)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 17)
        private Boolean remark;
    }

    @FieldResource(value = "supplyReturnCreate", name = "采购退货·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ReturnCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 3)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 4)
        private Boolean remark;
    }

    @FieldResource(value = "supplyHold", name = "库存抵扣", purpose = FieldResource.Purpose.OUTPUT)
    public static class Hold {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 5)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 6)
        private Boolean unit;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 7)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色色号", editable = false, order = 8)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购明细", editable = false, order = 9)
        private Boolean purchaseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = false, order = 10)
        private Boolean batch;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = false, order = 11)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 12)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 13)
        private Boolean binId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 14)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 15)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单物料需求", editable = true, order = 16)
        private Boolean demand;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 17)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "转拨来源抵扣单", editable = false, order = 19)
        private Boolean reservationId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "同仓调拨单号", editable = false, order = 20)
        private Boolean allotNumber;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "转拨预留变动", editable = false, order = 21)
        private Boolean allotDelta;
    }

    @FieldResource(value = "supplyHoldCreate", name = "库存抵扣·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class HoldCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单物料需求", editable = true, order = 3)
        private Boolean demand;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 4)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "转拨来源抵扣单", editable = true, order = 6)
        private Boolean reservationId;
    }

    @FieldResource(value = "supplyTransit", name = "在途抵扣", purpose = FieldResource.Purpose.OUTPUT)
    public static class Transit {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 5)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 6)
        private Boolean unit;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 7)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色色号", editable = false, order = 8)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购明细", editable = true, order = 9)
        private Boolean purchaseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = false, order = 10)
        private Boolean batch;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = false, order = 11)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 12)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 13)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单物料需求", editable = true, order = 14)
        private Boolean demand;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 15)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 16)
        private Boolean remark;
    }

    @FieldResource(value = "supplyTransitCreate", name = "在途抵扣·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class TransitCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购明细", editable = true, order = 2)
        private Boolean purchaseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单物料需求", editable = true, order = 3)
        private Boolean demand;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 4)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
    }

    @FieldResource(value = "supplyIssue", name = "生产领料", purpose = FieldResource.Purpose.OUTPUT)
    public static class Issue {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = true, order = 20)
        private Boolean mpsId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 5)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 6)
        private Boolean unit;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 7)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色色号", editable = false, order = 8)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购明细", editable = false, order = 9)
        private Boolean purchaseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = false, order = 10)
        private Boolean batch;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = false, order = 11)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 12)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 13)
        private Boolean binId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 14)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 15)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单物料需求", editable = true, order = 16)
        private Boolean demand;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已确认抵扣", editable = true, order = 17)
        private Boolean reservationId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 18)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 19)
        private Boolean remark;
    }

    @FieldResource(value = "supplyIssueCreate", name = "生产领料·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class IssueCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = true, order = 7)
        private Boolean mpsId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单物料需求", editable = true, order = 3)
        private Boolean demand;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已确认抵扣", editable = true, order = 4)
        private Boolean reservationId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 5)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 6)
        private Boolean remark;
    }

    @FieldResource(value = "supplyExtra", name = "生产补料", purpose = FieldResource.Purpose.OUTPUT)
    public static class Extra {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = true, order = 20)
        private Boolean mpsId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 5)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 6)
        private Boolean unit;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 7)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色色号", editable = false, order = 8)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购明细", editable = false, order = 9)
        private Boolean purchaseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = false, order = 10)
        private Boolean batch;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = false, order = 11)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 12)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 13)
        private Boolean binId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 14)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 15)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产明细", editable = true, order = 16)
        private Boolean productionId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 17)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 18)
        private Boolean reason;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 19)
        private Boolean remark;
    }

    @FieldResource(value = "supplyExtraCreate", name = "生产补料·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ExtraCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = true, order = 7)
        private Boolean mpsId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产明细", editable = true, order = 3)
        private Boolean productionId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 4)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 5)
        private Boolean reason;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 6)
        private Boolean remark;
    }

    @FieldResource(value = "supplyRefund", name = "生产退料", purpose = FieldResource.Purpose.OUTPUT)
    public static class Refund {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = false, order = 18)
        private Boolean mpsId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 5)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 6)
        private Boolean unit;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 7)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色色号", editable = false, order = 8)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购明细", editable = false, order = 9)
        private Boolean purchaseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = false, order = 10)
        private Boolean batch;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = false, order = 11)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 12)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 13)
        private Boolean binId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 14)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 15)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 16)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 17)
        private Boolean remark;
    }

    @FieldResource(value = "supplyRefundCreate", name = "生产退料·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class RefundCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 3)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 4)
        private Boolean remark;
    }

    @FieldResource(value = "supplyBom", name = "BOM 版本", purpose = FieldResource.Purpose.OUTPUT)
    public static class Bom {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "版本用料", editable = false, order = 5)
        private Boolean revision;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 6)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 7)
        private Boolean styleId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 8)
        private Boolean name;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 9)
        private Boolean remark;
    }

    @FieldResource(value = "supplyBomCreate", name = "BOM 版本·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class BomCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 2)
        private Boolean styleId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 3)
        private Boolean name;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 4)
        private Boolean remark;
    }

    @FieldResource(value = "supplySubstitute", name = "替代料审批", purpose = FieldResource.Purpose.OUTPUT)
    public static class Substitute {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 5)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 6)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原物料", editable = true, order = 7)
        private Boolean originalId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = true, order = 8)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "替代系数", editable = true, order = 9)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
        private Boolean remark;
    }

    @FieldResource(value = "supplySubstituteCreate", name = "替代料审批·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class SubstituteCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原物料", editable = true, order = 3)
        private Boolean originalId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = true, order = 4)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "替代系数", editable = true, order = 5)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 6)
        private Boolean remark;
    }

    @FieldResource(value = "supplyRate", name = "工价审批", purpose = FieldResource.Purpose.OUTPUT)
    public static class Rate {
        /** 工价财审与业务审核分开授权，只允许专用动作维护。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审状态", editable = false, order = 11)
        private Boolean financeChecked;
        /** 工价提交由独立审批动作维护，普通新增、编辑不可指定。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "提交状态", editable = false, order = 10)
        private Boolean submitted;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 5)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外发工序", editable = true, order = 6)
        private Boolean processId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = true, order = 7)
        private Boolean factoryId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 8)
        private Boolean price;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 9)
        private Boolean remark;
    }

    @FieldResource(value = "supplyRateCreate", name = "工价审批·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class RateCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外发工序", editable = true, order = 2)
        private Boolean processId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = true, order = 3)
        private Boolean factoryId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 4)
        private Boolean price;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
    }

    @FieldResource(value = "supplySchedule", name = "生产排产", purpose = FieldResource.Purpose.OUTPUT)
    public static class Schedule {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 5)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产明细", editable = true, order = 6)
        private Boolean productionId;
        /** 制单配码行按本表操作授权选择。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = true, order = 14)
        private Boolean mpsLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = true, order = 7)
        private Boolean factoryId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产线", editable = true, order = 8)
        private Boolean lineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "当日产能", editable = true, order = 9)
        private Boolean capacity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 10)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 11)
        private Boolean remark;
        /** 锁排操作由独立按钮授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "锁排", editable = false, order = 15)
        private Boolean scheduleLocked;
        /** 全公司共享的产线日占用汇总，不显示其他单据明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "当日已排", editable = false, order = 16)
        private Boolean occupied;
        /** 当日可继续排产数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "当日可排", editable = false, order = 17)
        private Boolean available;
        /** 日产能配置单独维护。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排班人数", editable = true, order = 18)
        private Boolean workers;
        /** 每人每日工作小时。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "人均工时", editable = true, order = 19)
        private Boolean shiftHours;
        /** 日容量使用的每件标准耗时。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件分钟数", editable = true, order = 20)
        private Boolean minutesPerPiece;
    }

    @FieldResource(value = "supplyScheduleCreate", name = "生产排产·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ScheduleCreate {
        /** 日产能配置新增人数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排班人数", editable = true, order = 9)
        private Boolean workers;
        /** 每人每日工作小时。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "人均工时", editable = true, order = 10)
        private Boolean shiftHours;
        /** 日容量使用的每件标准耗时。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单件分钟数", editable = true, order = 11)
        private Boolean minutesPerPiece;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产明细", editable = true, order = 2)
        private Boolean productionId;
        /** 制单配码行按本表操作授权选择。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = true, order = 8)
        private Boolean mpsLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = true, order = 3)
        private Boolean factoryId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产线", editable = true, order = 4)
        private Boolean lineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "当日产能", editable = true, order = 5)
        private Boolean capacity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 6)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
        private Boolean remark;
    }

    @FieldResource(value = "supplyProgress", name = "生产报工", purpose = FieldResource.Purpose.OUTPUT)
    public static class Progress {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 5)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 6)
        private Boolean sourceId;
        /** 制单配码行由上游继承，不可单独填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = false, order = 10)
        private Boolean mpsLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 7)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不合格数", editable = true, order = 8)
        private Boolean rejected;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 9)
        private Boolean remark;
    }

    @FieldResource(value = "supplyProgressCreate", name = "生产报工·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ProgressCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 3)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不合格数", editable = true, order = 4)
        private Boolean rejected;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
    }

    @FieldResource(value = "supplyOutsource", name = "外发加工", purpose = FieldResource.Purpose.OUTPUT)
    public static class Outsource {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = false, order = 5)
        private Boolean price;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额", editable = false, order = 6)
        private Boolean amount;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 7)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = false, order = 8)
        private Boolean currency;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 9)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 10)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产明细", editable = true, order = 11)
        private Boolean productionId;
        /** 制单配码行按本表操作授权选择。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = true, order = 15)
        private Boolean mpsLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 12)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交期", editable = true, order = 13)
        private Boolean dueDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 14)
        private Boolean remark;
    }

    @FieldResource(value = "supplyOutsourceCreate", name = "外发加工·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class OutsourceCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产明细", editable = true, order = 3)
        private Boolean productionId;
        /** 制单配码行按本表操作授权选择。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = true, order = 7)
        private Boolean mpsLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 4)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交期", editable = true, order = 5)
        private Boolean dueDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 6)
        private Boolean remark;
    }

    @FieldResource(value = "supplyAccept", name = "外发验收", purpose = FieldResource.Purpose.OUTPUT)
    public static class Accept {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = false, order = 5)
        private Boolean price;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额", editable = false, order = 6)
        private Boolean amount;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 7)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = false, order = 8)
        private Boolean currency;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 9)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 10)
        private Boolean sourceId;
        /** 制单配码行由上游继承，不可单独填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = false, order = 14)
        private Boolean mpsLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 11)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不合格数", editable = true, order = 12)
        private Boolean rejected;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 13)
        private Boolean remark;
    }

    @FieldResource(value = "supplyAcceptCreate", name = "外发验收·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class AcceptCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 3)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不合格数", editable = true, order = 4)
        private Boolean rejected;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
    }

    @FieldResource(value = "supplySettlement", name = "应付结算", purpose = FieldResource.Purpose.OUTPUT)
    public static class Settlement {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = false, order = 5)
        private Boolean price;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额", editable = false, order = 6)
        private Boolean amount;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 7)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = false, order = 8)
        private Boolean currency;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 9)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 10)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 11)
        private Boolean subjectId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 12)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 13)
        private Boolean remark;
    }

    @FieldResource(value = "supplySettlementCreate", name = "应付结算·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class SettlementCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "凭证科目", editable = true, order = 3)
        private Boolean subjectId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 4)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
    }

    @FieldResource(value = "supplyPayment", name = "付款登记", purpose = FieldResource.Purpose.OUTPUT)
    public static class Payment {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "编号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = false, order = 5)
        private Boolean price;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额", editable = true, order = 6)
        private Boolean amount;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 7)
        private Boolean party;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = false, order = 8)
        private Boolean currency;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 9)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 10)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本方银行账号", editable = true, order = 11)
        private Boolean accountId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 12)
        private Boolean remark;
    }

    @FieldResource(value = "supplyPaymentCreate", name = "付款登记·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class PaymentCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本方银行账号", editable = true, order = 3)
        private Boolean accountId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额", editable = true, order = 4)
        private Boolean amount;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
    }

    @FieldResource(value = "supplyBomLine", name = "BOM 版本用料", purpose = FieldResource.Purpose.OUTPUT)
    public static class BomLine {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 1)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料编码", editable = false, order = 2)
        private Boolean materialCode;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料名称", editable = false, order = 3)
        private Boolean materialName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = false, order = 4)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 5)
        private Boolean unitName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 6)
        private Boolean specName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色号", editable = false, order = 7)
        private Boolean colorNumber;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用途", editable = false, order = 8)
        private Boolean usageName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用款色", editable = false, order = 9)
        private Boolean styleColor;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用款码", editable = false, order = 10)
        private Boolean styleSize;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率", editable = false, order = 11)
        private Boolean lossRate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料版本", editable = false, order = 12)
        private Boolean sourceVersion;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "辅料标识", editable = false, order = 13)
        private Boolean accessoryFlag;
    }
}
