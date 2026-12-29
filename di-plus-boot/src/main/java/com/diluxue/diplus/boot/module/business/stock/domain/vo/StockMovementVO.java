package com.diluxue.diplus.boot.module.business.stock.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import java.util.List;

/**
 * 收发单据分析仅返回当前模式允许的单元格，固定列授权独立于原单。
 * @author DiPlus
 * @since 2026/12/29
 */
public record StockMovementVO(List<StockVO> list, long total, List<StockReportVO.SourceColumn> columns) {
    /** 仅用于登记只读列，原单公司扩展列由来源设计控制。 */
    @FieldResource(value = "stockMovement", name = "收发单据分析", purpose = FieldResource.Purpose.OUTPUT)
    public static class Fields {
        /** 单据编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据编号", editable = false, order = 1)
        private Boolean number;
        /** 业务日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = false, order = 2)
        private Boolean date;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 3)
        private Boolean status;
        /** 仓库。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = false, order = 4)
        private Boolean warehouseName;
        /** 调入仓库。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调入仓库", editable = false, order = 5)
        private Boolean targetWarehouseName;
        /** 客户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = false, order = 6)
        private Boolean customerName;
        /** 加工厂。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = false, order = 7)
        private Boolean factoryName;
        /** 物料。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 8)
        private Boolean materialName;
        /** 款号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = false, order = 9)
        private Boolean styleName;
        /** 货品规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = false, order = 10)
        private Boolean skuName;
        /** PO。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 11)
        private Boolean po;
        /** 颜色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 12)
        private Boolean color;
        /** 尺码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 13)
        private Boolean size;
        /** 规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 14)
        private Boolean spec;
        /** 制单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 15)
        private Boolean mpsLineName;
        /** 批号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批号", editable = false, order = 16)
        private Boolean batch;
        /** 来源批次。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次", editable = false, order = 17)
        private Boolean lotName;
        /** 库位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 18)
        private Boolean binName;
        /** 调入库位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调入库位", editable = false, order = 19)
        private Boolean targetBinName;
        /** 来源行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源行", editable = false, order = 20)
        private Boolean sourceLineName;
        /** 销售订单行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "销售订单行", editable = false, order = 21)
        private Boolean salesLineName;
        /** 报工单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报工单", editable = false, order = 22)
        private Boolean progressName;
        /** 单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 23)
        private Boolean unit;
        /** 数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = false, order = 24)
        private Boolean quantity;
        /** 账面数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账面数量", editable = false, order = 25)
        private Boolean bookQuantity;
        /** 盘盈亏数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "盘盈亏数量", editable = false, order = 26)
        private Boolean difference;
        /** 单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = false, order = 27)
        private Boolean price;
        /** 金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额", editable = false, order = 28)
        private Boolean amount;
        /** 待入数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待入数量", editable = false, order = 29)
        private Boolean pendingIn;
        /** 待出数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待出数量", editable = false, order = 30)
        private Boolean pendingOut;
        /** 明细备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = false, order = 31)
        private Boolean lineRemark;
        /** 自制成品入库与销售出库财审结果。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审", editable = false, order = 32)
        private Boolean financeApproved;
        /** 原单按匹登记的数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "匹数", editable = false, order = 33)
        private Boolean rollCount;
        /** 有效装箱计划下未扫码的件数，按单据展示。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待装箱件数", editable = false, order = 34)
        private Boolean pendingPack;
        /** 配货已过账且尚未被销售单占用的数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "未转销售数量", editable = false, order = 35)
        private Boolean unassigned;
    }
}
