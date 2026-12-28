package com.diluxue.diplus.boot.module.business.stock.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/**
 * 库存授权目录。各单独立注册查看修改和新增填写，复用字段声明不会共享授权。
 * 单号、状态、计算、审计列只参加查看，业务服务另校验本单状态、明细组和来源权限。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public final class StockFields {
    /** 仅用于启动期登记字段，无需创建目录对象。 */
    private StockFields() {}

    /** 各入口共用的字段定义，由具体资源独立授权。 */
    private abstract static class BaseEntry {
        /** 业务日期，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 30)
        private Boolean date;
        /** 仓库，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 40)
        private Boolean warehouseId;
        /** 备注，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 80)
        private Boolean remark;
        /** 单据明细，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据明细", editable = true, order = 90)
        private Boolean lines;
        /** 明细备注，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 250)
        private Boolean lineRemark;
    }

    /** 其余单据可单独维护原因，自制入库不接收此字段。 */
    private abstract static class Entry extends BaseEntry {
        /** 原因，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因", editable = true, order = 70)
        private Boolean reason;
    }

    /** 自制成品入库单新增填写。 */
    @FieldResource(value = "stockSelfinCreate", name = "自制成品入库单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class SelfinCreate extends BaseEntry {
        /** 货品规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = true, order = 113)
        private Boolean skuId;
        /** 来源报工单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产报工单号", editable = true, order = 100)
        private Boolean progressId;
        /** 成品库位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = true, order = 130)
        private Boolean binId;
        /** 入库批号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "新批号", editable = true, order = 190)
        private Boolean batch;
        /** 本次入库量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 220)
        private Boolean quantity;
    }

    /** 自制成品入库单查看和修改。 */
    @FieldResource(value = "stockSelfin", name = "自制成品入库单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Selfin extends SelfinCreate {
        /** 按报工或原库存批次追溯制单，不能直接编辑。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 149)
        private Boolean mpsLineId;
        /** 单号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 款号和款色码均来自生产单行，按独立字段授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = false, order = 120)
        private Boolean styleId;
        /** 生产 PO。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 150)
        private Boolean po;
        /** 生产颜色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 160)
        private Boolean color;
        /** 生产尺码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 170)
        private Boolean size;
        /** 选报工时可入库数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可入库数量", editable = false, order = 200)
        private Boolean available;
        /** 单位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 210)
        private Boolean unit;
        /** 数量合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 310)
        private Boolean totalQuantity;
        /** 创建人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 330)
        private Boolean createByName;
        /** 创建时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 340)
        private Boolean createTime;
        /** 更新人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 350)
        private Boolean updateByName;
        /** 更新时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 360)
        private Boolean updateTime;
    }

    /** 库存调拨单新增填写。 */
    @FieldResource(value = "stockTransferCreate", name = "库存调拨单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class TransferCreate extends Entry {
        /** 调入仓库，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调入仓库", editable = true, order = 50)
        private Boolean targetWarehouseId;
        /** 来源批次，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次", editable = true, order = 100)
        private Boolean lotId;
        /** 调入库位，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调入库位", editable = true, order = 140)
        private Boolean targetBinId;
        /** 新批号，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "新批号", editable = true, order = 190)
        private Boolean batch;
        /** 数量，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 220)
        private Boolean quantity;
    }

    /** 库存调拨单查看和修改。 */
    @FieldResource(value = "stockTransfer", name = "库存调拨单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Transfer extends TransferCreate {
        /** 按报工或原库存批次追溯制单，不能直接编辑。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 149)
        private Boolean mpsLineId;
        /** 货品规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = false, order = 113)
        private Boolean skuId;
        /** 单号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 面辅料，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = false, order = 110)
        private Boolean materialId;
        /** 成品款号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = false, order = 120)
        private Boolean styleId;
        /** 库位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 130)
        private Boolean binId;
        /** PO，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 150)
        private Boolean po;
        /** 颜色，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 160)
        private Boolean color;
        /** 尺码，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 170)
        private Boolean size;
        /** 规格，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 180)
        private Boolean spec;
        /** 单位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 210)
        private Boolean unit;
        /** 实存数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存数量", editable = false, order = 280)
        private Boolean balance;
        /** 可用数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 290)
        private Boolean available;
        /** 数量合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 310)
        private Boolean totalQuantity;
        /** 创建人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 330)
        private Boolean createByName;
        /** 创建时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 340)
        private Boolean createTime;
        /** 更新人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 350)
        private Boolean updateByName;
        /** 更新时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 360)
        private Boolean updateTime;
    }

    /** 库存盘点单新增填写。 */
    @FieldResource(value = "stockCountCreate", name = "库存盘点单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class CountCreate extends Entry {
        /** 来源批次，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次", editable = true, order = 100)
        private Boolean lotId;
        /** 实盘数量，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实盘数量", editable = true, order = 220)
        private Boolean quantity;
    }

    /** 库存盘点单查看和修改。 */
    @FieldResource(value = "stockCount", name = "库存盘点单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Count extends CountCreate {
        /** 按报工或原库存批次追溯制单，不能直接编辑。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 149)
        private Boolean mpsLineId;
        /** 货品规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = false, order = 113)
        private Boolean skuId;
        /** 单号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 面辅料，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = false, order = 110)
        private Boolean materialId;
        /** 成品款号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = false, order = 120)
        private Boolean styleId;
        /** 库位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 130)
        private Boolean binId;
        /** PO，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 150)
        private Boolean po;
        /** 颜色，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 160)
        private Boolean color;
        /** 尺码，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 170)
        private Boolean size;
        /** 规格，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 180)
        private Boolean spec;
        /** 单位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 210)
        private Boolean unit;
        /** 实存数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存数量", editable = false, order = 280)
        private Boolean balance;
        /** 可用数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 290)
        private Boolean available;
        /** 账面数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账面数量", editable = false, order = 260)
        private Boolean bookQuantity;
        /** 盘点差异，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "盘点差异", editable = false, order = 270)
        private Boolean difference;
        /** 数量合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 310)
        private Boolean totalQuantity;
        /** 创建人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 330)
        private Boolean createByName;
        /** 创建时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 340)
        private Boolean createTime;
        /** 更新人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 350)
        private Boolean updateByName;
        /** 更新时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 360)
        private Boolean updateTime;
    }

    /** 库存调整单新增填写。 */
    @FieldResource(value = "stockAdjustCreate", name = "库存调整单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class AdjustCreate extends Entry {
        /** 来源批次，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次", editable = true, order = 100)
        private Boolean lotId;
        /** 调整数量，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调整数量", editable = true, order = 220)
        private Boolean quantity;
    }

    /** 库存调整单查看和修改。 */
    @FieldResource(value = "stockAdjust", name = "库存调整单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Adjust extends AdjustCreate {
        /** 按报工或原库存批次追溯制单，不能直接编辑。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 149)
        private Boolean mpsLineId;
        /** 货品规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = false, order = 113)
        private Boolean skuId;
        /** 单号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 面辅料，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = false, order = 110)
        private Boolean materialId;
        /** 成品款号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = false, order = 120)
        private Boolean styleId;
        /** 库位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 130)
        private Boolean binId;
        /** PO，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 150)
        private Boolean po;
        /** 颜色，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 160)
        private Boolean color;
        /** 尺码，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 170)
        private Boolean size;
        /** 规格，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 180)
        private Boolean spec;
        /** 单位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 210)
        private Boolean unit;
        /** 实存数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存数量", editable = false, order = 280)
        private Boolean balance;
        /** 可用数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 290)
        private Boolean available;
        /** 数量合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 310)
        private Boolean totalQuantity;
        /** 创建人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 330)
        private Boolean createByName;
        /** 创建时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 340)
        private Boolean createTime;
        /** 更新人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 350)
        private Boolean updateByName;
        /** 更新时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 360)
        private Boolean updateTime;
    }

    /** 其他入库单新增填写。 */
    @FieldResource(value = "stockOtherinCreate", name = "其他入库单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class OtherinCreate extends Entry {
        /** 货品规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = true, order = 113)
        private Boolean skuId;
        /** 面辅料，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = true, order = 110)
        private Boolean materialId;
        /** 成品款号，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = true, order = 120)
        private Boolean styleId;
        /** 库位，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = true, order = 130)
        private Boolean binId;
        /** PO，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = true, order = 150)
        private Boolean po;
        /** 颜色，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = true, order = 160)
        private Boolean color;
        /** 尺码，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 170)
        private Boolean size;
        /** 规格，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 180)
        private Boolean spec;
        /** 新批号，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "新批号", editable = true, order = 190)
        private Boolean batch;
        /** 数量，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 220)
        private Boolean quantity;
        /** 单价，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 240)
        private Boolean price;
    }

    /** 其他入库单查看和修改。 */
    @FieldResource(value = "stockOtherin", name = "其他入库单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Otherin extends OtherinCreate {
        /** 单号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 单位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 210)
        private Boolean unit;
        /** 明细金额，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细金额", editable = false, order = 300)
        private Boolean amount;
        /** 数量合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 310)
        private Boolean totalQuantity;
        /** 金额合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额合计", editable = false, order = 320)
        private Boolean totalAmount;
        /** 创建人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 330)
        private Boolean createByName;
        /** 创建时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 340)
        private Boolean createTime;
        /** 更新人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 350)
        private Boolean updateByName;
        /** 更新时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 360)
        private Boolean updateTime;
    }

    /** 其他出库单新增填写。 */
    @FieldResource(value = "stockOtheroutCreate", name = "其他出库单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class OtheroutCreate extends Entry {
        /** 来源批次，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次", editable = true, order = 100)
        private Boolean lotId;
        /** 数量，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 220)
        private Boolean quantity;
        /** 单价，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 240)
        private Boolean price;
    }

    /** 其他出库单查看和修改。 */
    @FieldResource(value = "stockOtherout", name = "其他出库单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Otherout extends OtheroutCreate {
        /** 按报工或原库存批次追溯制单，不能直接编辑。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 149)
        private Boolean mpsLineId;
        /** 货品规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = false, order = 113)
        private Boolean skuId;
        /** 单号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 面辅料，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = false, order = 110)
        private Boolean materialId;
        /** 成品款号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = false, order = 120)
        private Boolean styleId;
        /** 库位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 130)
        private Boolean binId;
        /** PO，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 150)
        private Boolean po;
        /** 颜色，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 160)
        private Boolean color;
        /** 尺码，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 170)
        private Boolean size;
        /** 规格，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 180)
        private Boolean spec;
        /** 单位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 210)
        private Boolean unit;
        /** 实存数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存数量", editable = false, order = 280)
        private Boolean balance;
        /** 可用数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 290)
        private Boolean available;
        /** 明细金额，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细金额", editable = false, order = 300)
        private Boolean amount;
        /** 数量合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 310)
        private Boolean totalQuantity;
        /** 金额合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额合计", editable = false, order = 320)
        private Boolean totalAmount;
        /** 创建人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 330)
        private Boolean createByName;
        /** 创建时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 340)
        private Boolean createTime;
        /** 更新人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 350)
        private Boolean updateByName;
        /** 更新时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 360)
        private Boolean updateTime;
    }

    /** 成品销售出库单新增填写。 */
    @FieldResource(value = "stockSaleCreate", name = "成品销售出库单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class SaleCreate extends Entry {
        /** 销售订单明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "销售订单明细", editable = true, order = 114)
        private Boolean salesLineId;
        /** 客户，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 60)
        private Boolean customerId;
        /** 配货单行，可按已过账来源承接。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配货单行", editable = true, order = 95)
        private Boolean sourceLineId;
        /** 来源批次，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次", editable = true, order = 100)
        private Boolean lotId;
        /** 数量，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 220)
        private Boolean quantity;
        /** 单价，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 240)
        private Boolean price;
    }

    /** 成品销售出库单查看和修改。 */
    @FieldResource(value = "stockSale", name = "成品销售出库单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Sale extends SaleCreate {
        /** 按报工或原库存批次追溯制单，不能直接编辑。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 149)
        private Boolean mpsLineId;
        /** 货品规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = false, order = 113)
        private Boolean skuId;
        /** 单号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 成品款号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = false, order = 120)
        private Boolean styleId;
        /** 库位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 130)
        private Boolean binId;
        /** PO，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 150)
        private Boolean po;
        /** 颜色，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 160)
        private Boolean color;
        /** 尺码，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 170)
        private Boolean size;
        /** 单位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 210)
        private Boolean unit;
        /** 实存数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存数量", editable = false, order = 280)
        private Boolean balance;
        /** 可用数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 290)
        private Boolean available;
        /** 明细金额，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细金额", editable = false, order = 300)
        private Boolean amount;
        /** 数量合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 310)
        private Boolean totalQuantity;
        /** 金额合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额合计", editable = false, order = 320)
        private Boolean totalAmount;
        /** 创建人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 330)
        private Boolean createByName;
        /** 创建时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 340)
        private Boolean createTime;
        /** 更新人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 350)
        private Boolean updateByName;
        /** 更新时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 360)
        private Boolean updateTime;
    }

    /** 成品次品退厂单新增填写。 */
    @FieldResource(value = "stockFactoryrejectCreate", name = "成品次品退厂单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class FactoryrejectCreate extends Entry {
        /** 加工厂，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = true, order = 60)
        private Boolean factoryId;
        /** 来源批次，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次", editable = true, order = 100)
        private Boolean lotId;
        /** 数量，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 220)
        private Boolean quantity;
    }

    /** 成品次品退厂单查看和修改。 */
    @FieldResource(value = "stockFactoryreject", name = "成品次品退厂单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Factoryreject extends FactoryrejectCreate {
        /** 按报工或原库存批次追溯制单，不能直接编辑。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 149)
        private Boolean mpsLineId;
        /** 货品规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = false, order = 113)
        private Boolean skuId;
        /** 单号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 成品款号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = false, order = 120)
        private Boolean styleId;
        /** 库位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 130)
        private Boolean binId;
        /** PO，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 150)
        private Boolean po;
        /** 颜色，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 160)
        private Boolean color;
        /** 尺码，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 170)
        private Boolean size;
        /** 单位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 210)
        private Boolean unit;
        /** 实存数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存数量", editable = false, order = 280)
        private Boolean balance;
        /** 可用数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 290)
        private Boolean available;
        /** 数量合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 310)
        private Boolean totalQuantity;
        /** 创建人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 330)
        private Boolean createByName;
        /** 创建时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 340)
        private Boolean createTime;
        /** 更新人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 350)
        private Boolean updateByName;
        /** 更新时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 360)
        private Boolean updateTime;
    }

    /** 配货单新增填写。 */
    @FieldResource(value = "stockAllocateCreate", name = "配货单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class AllocateCreate extends Entry {
        /** 销售订单明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "销售订单明细", editable = true, order = 114)
        private Boolean salesLineId;
        /** 客户，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 60)
        private Boolean customerId;
        /** 来源批次，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次", editable = true, order = 100)
        private Boolean lotId;
        /** 数量，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 220)
        private Boolean quantity;
    }

    /** 配货单查看和修改。 */
    @FieldResource(value = "stockAllocate", name = "配货单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Allocate extends AllocateCreate {
        /** 按报工或原库存批次追溯制单，不能直接编辑。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 149)
        private Boolean mpsLineId;
        /** 货品规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = false, order = 113)
        private Boolean skuId;
        /** 单号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 成品款号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = false, order = 120)
        private Boolean styleId;
        /** 库位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 130)
        private Boolean binId;
        /** PO，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 150)
        private Boolean po;
        /** 颜色，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 160)
        private Boolean color;
        /** 尺码，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 170)
        private Boolean size;
        /** 单位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 210)
        private Boolean unit;
        /** 实存数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存数量", editable = false, order = 280)
        private Boolean balance;
        /** 可用数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 290)
        private Boolean available;
        /** 数量合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 310)
        private Boolean totalQuantity;
        /** 创建人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 330)
        private Boolean createByName;
        /** 创建时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 340)
        private Boolean createTime;
        /** 更新人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 350)
        private Boolean updateByName;
        /** 更新时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 360)
        private Boolean updateTime;
    }

    /** 客户退货单新增填写。 */
    @FieldResource(value = "stockSalereturnCreate", name = "客户退货单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class SalereturnCreate extends Entry {
        /** 客户，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 60)
        private Boolean customerId;
        /** 销售出库单行，可按已过账来源承接。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "销售出库单行", editable = true, order = 95)
        private Boolean sourceLineId;
        /** 数量，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 220)
        private Boolean quantity;
    }

    /** 客户退货单查看和修改。 */
    @FieldResource(value = "stockSalereturn", name = "客户退货单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Salereturn extends SalereturnCreate {
        /** 按报工或原库存批次追溯制单，不能直接编辑。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 149)
        private Boolean mpsLineId;
        /** 货品规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货品规格", editable = false, order = 113)
        private Boolean skuId;
        /** 单号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 原销售批次，不允许单独换批。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次", editable = false, order = 100)
        private Boolean lotId;
        /** 成品款号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = false, order = 120)
        private Boolean styleId;
        /** 库位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 130)
        private Boolean binId;
        /** PO，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 150)
        private Boolean po;
        /** 颜色，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 160)
        private Boolean color;
        /** 尺码，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 170)
        private Boolean size;
        /** 单位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 210)
        private Boolean unit;
        /** 原销售单价，不接受重新定价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = false, order = 240)
        private Boolean price;
        /** 实存数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存数量", editable = false, order = 280)
        private Boolean balance;
        /** 可退数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可退数量", editable = false, order = 290)
        private Boolean available;
        /** 明细金额，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细金额", editable = false, order = 300)
        private Boolean amount;
        /** 数量合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 310)
        private Boolean totalQuantity;
        /** 金额合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额合计", editable = false, order = 320)
        private Boolean totalAmount;
        /** 创建人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 330)
        private Boolean createByName;
        /** 创建时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 340)
        private Boolean createTime;
        /** 更新人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 350)
        private Boolean updateByName;
        /** 更新时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 360)
        private Boolean updateTime;
    }

    /** 面料卷匹登记新增填写。 */
    @FieldResource(value = "stockRollCreate", name = "面料卷匹登记·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class RollCreate extends Entry {
        /** 来源批次，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次", editable = true, order = 100)
        private Boolean lotId;
        /** 卷匹条码，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷匹条码", editable = true, order = 200)
        private Boolean barcode;
        /** 卷长，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷长", editable = true, order = 220)
        private Boolean quantity;
    }

    /** 面料卷匹登记查看和修改。 */
    @FieldResource(value = "stockRoll", name = "面料卷匹登记", purpose = FieldResource.Purpose.OUTPUT)
    public static class Roll extends RollCreate {
        /** 单号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 面辅料，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = false, order = 110)
        private Boolean materialId;
        /** 库位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 130)
        private Boolean binId;
        /** 颜色，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 160)
        private Boolean color;
        /** 规格，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 180)
        private Boolean spec;
        /** 单位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 210)
        private Boolean unit;
        /** 实存数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存数量", editable = false, order = 280)
        private Boolean balance;
        /** 可用数量，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 290)
        private Boolean available;
        /** 数量合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 310)
        private Boolean totalQuantity;
        /** 创建人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 330)
        private Boolean createByName;
        /** 创建时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 340)
        private Boolean createTime;
        /** 更新人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 350)
        private Boolean updateByName;
        /** 更新时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 360)
        private Boolean updateTime;
    }

    /** 安全库存设置新增填写。 */
    @FieldResource(value = "stockSafetyCreate", name = "安全库存设置·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class SafetyCreate extends Entry {
        /** 面辅料，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = true, order = 110)
        private Boolean materialId;
        /** 成品款号，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = true, order = 120)
        private Boolean styleId;
        /** 库存下限，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库存下限", editable = true, order = 220)
        private Boolean quantity;
        /** 库存上限，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库存上限", editable = true, order = 230)
        private Boolean upperQuantity;
    }

    /** 安全库存设置查看和修改。 */
    @FieldResource(value = "stockSafety", name = "安全库存设置", purpose = FieldResource.Purpose.OUTPUT)
    public static class Safety extends SafetyCreate {
        /** 单号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 单位，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 210)
        private Boolean unit;
        /** 数量合计，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 310)
        private Boolean totalQuantity;
        /** 创建人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 330)
        private Boolean createByName;
        /** 创建时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 340)
        private Boolean createTime;
        /** 更新人，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 350)
        private Boolean updateByName;
        /** 更新时间，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 360)
        private Boolean updateTime;
    }
}
