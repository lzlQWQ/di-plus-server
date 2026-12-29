package com.diluxue.diplus.boot.module.business.stock.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/**
 * 库存只读报表的字段授权目录。各入口分别授权，批次和流水明细仍受当前报表的字段限制。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public final class StockReportFields {
    /** 仅用于启动期登记字段。 */
    private StockReportFields() {}

    /** 汇总维度及下钻后的批次、流水字段。 */
    private abstract static class MaterialDimensions {
        /** 仓库的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = false, order = 10)
        private Boolean warehouseName;
        /** 商品类别的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "商品类别", editable = false, order = 11)
        private Boolean category;
        /** 商品编码的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "商品编码", editable = false, order = 12)
        private Boolean itemCode;
        /** 商品名称的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "商品名称", editable = false, order = 13)
        private Boolean itemName;
        /** 单位的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 14)
        private Boolean unit;
        /** 颜色的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 16)
        private Boolean color;
        /** 规格的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 18)
        private Boolean spec;
        /** 库位的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 19)
        private Boolean binName;
        /** 批号的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批号", editable = false, order = 20)
        private Boolean batch;
        /** 过账时间的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "过账时间", editable = false, order = 31)
        private Boolean eventTime;
        /** 流水动作的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "流水动作", editable = false, order = 32)
        private Boolean actionName;
        /** 变动数量的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变动数量", editable = false, order = 33)
        private Boolean delta;
        /** 变动后实存的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变动后实存", editable = false, order = 34)
        private Boolean runningBalance;
    }

    /** 当前库存报表的数量字段，收发存报表单独登记期间数量。 */
    private abstract static class Common extends MaterialDimensions {
        /** 货品规格，复核成品批次及来源档案权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = false, order = 35)
        private Boolean skuId;
        /** 品牌，复核成品批次及来源档案权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌", editable = false, order = 36)
        private Boolean brandName;
        /** 子款号，复核成品批次及来源档案权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "子款号", editable = false, order = 37)
        private Boolean subItemCode;
        /** 子款名，复核成品批次及来源档案权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "子款名", editable = false, order = 38)
        private Boolean subItemName;
        /** PO的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 15)
        private Boolean po;
        /** 尺码的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 17)
        private Boolean size;
    }

    /** 仅物料的台账登记实存和库龄，避免把成品专属的品牌、子款、尺码列授予工具或易耗品。 */
    private abstract static class MaterialLedger extends MaterialDimensions {
        /** 实存数量的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存数量", editable = false, order = 21)
        private Boolean balance;
        /** 占用数量的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "占用数量", editable = false, order = 22)
        private Boolean reserved;
        /** 可用数量的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 23)
        private Boolean available;
        /** 最后入库时间的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最后入库时间", editable = false, order = 24)
        private Boolean lastInboundTime;
        /** 最后出库时间的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最后出库时间", editable = false, order = 25)
        private Boolean lastOutboundTime;
        /** 库龄的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库龄（天）", editable = false, order = 26)
        private Boolean ageDays;
    }

    /** 含成品的库存查询复用当前数量。 */
    private abstract static class Current extends Common {
        /** 实存数量的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存数量", editable = false, order = 21)
        private Boolean balance;
        /** 占用数量的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "占用数量", editable = false, order = 22)
        private Boolean reserved;
        /** 可用数量的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 23)
        private Boolean available;
    }

    /** 台账及库存汇总允许按批次查看库龄。 */
    private abstract static class Aged extends Current {
        /** 最后入库时间的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最后入库时间", editable = false, order = 24)
        private Boolean lastInboundTime;
        /** 最后出库时间的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最后出库时间", editable = false, order = 25)
        private Boolean lastOutboundTime;
        /** 库龄的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库龄（天）", editable = false, order = 26)
        private Boolean ageDays;
    }

    /** 成品库存台账。 */
    @FieldResource(value = "stockFinished", name = "成品库存台账", purpose = FieldResource.Purpose.OUTPUT)
    public static class Finished extends Aged {
        /** 成品原批所关联的制单编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 39)
        private Boolean mpsNo;
        /** 批号修改专用，原单及批次键不变。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变更后批号", editable = true, order = 40)
        private Boolean newBatch;
        /** 逐次变更历史中的旧值。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变更前批号", editable = false, order = 41)
        private Boolean oldBatch;
        /** 占用、合并单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联单号", editable = false, order = 42)
        private Boolean sourceNumber;
        /** 真实来源类别或合并方向。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联单类型", editable = false, order = 43)
        private Boolean sourceKind;
        /** 按来源单复核的当前状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联单状态", editable = false, order = 44)
        private Boolean sourceStatus;
        /** 实际占用或带符号的合并数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "涉及数量", editable = false, order = 45)
        private Boolean sourceQuantity;
    }

    /** 库存汇总。 */
    @FieldResource(value = "stockSummary", name = "库存汇总", purpose = FieldResource.Purpose.OUTPUT)
    public static class Summary extends Aged {}

    /** 工具库存台账按独立权限展示可见余额和流水。 */
    @FieldResource(value = "stockTool", name = "工具库存台账", purpose = FieldResource.Purpose.OUTPUT)
    public static class Tool extends MaterialLedger {}

    /** 易耗品库存台账不共享工具库存权限。 */
    @FieldResource(value = "stockConsume", name = "易耗品库存台账", purpose = FieldResource.Purpose.OUTPUT)
    public static class Consume extends MaterialLedger {}

    /** 收发存报表。 */
    @FieldResource(value = "stockReport", name = "收发存报表", purpose = FieldResource.Purpose.OUTPUT)
    public static class Report extends Common {
        /** 期初数量的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "期初数量", editable = false, order = 24)
        private Boolean opening;
        /** 入库数量的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入库数量", editable = false, order = 25)
        private Boolean inbound;
        /** 出库数量的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出库数量", editable = false, order = 26)
        private Boolean outbound;
        /** 期末数量的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "期末数量", editable = false, order = 27)
        private Boolean closing;
    }

    /** 库存预警。 */
    @FieldResource(value = "stockWarning", name = "库存预警", purpose = FieldResource.Purpose.OUTPUT)
    public static class Warning extends Current {
        /** 物料规格条码，继承安全设置和物料档案的来源权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料规格条码", editable = false, order = 35)
        private Boolean materialBarcode;
        /** 安全下限的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "安全下限", editable = false, order = 28)
        private Boolean lowerQuantity;
        /** 安全上限的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "安全上限", editable = false, order = 29)
        private Boolean upperQuantity;
        /** 预警状态的独立查看权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "预警状态", editable = false, order = 30)
        private Boolean warningStatus;
        /** 在途抵扣只在转单测算中按授权返回。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "在途量", editable = false, order = 31)
        private Boolean transitQuantity;
        /** 同仓同物料尚未审核的采购量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "草稿占用量", editable = false, order = 32)
        private Boolean draftQuantity;
        /** 采购建议受所有参与计算的字段共同约束。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "建议采购量", editable = false, order = 33)
        private Boolean suggestedQuantity;
        /** 本预警对应的已转采购记录。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "转单历史", editable = false, order = 34)
        private Boolean purchaseHistory;
    }
}
