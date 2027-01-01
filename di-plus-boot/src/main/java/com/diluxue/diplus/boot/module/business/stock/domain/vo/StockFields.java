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

    /** 工具与易耗品入库单的新增目录，具体类别单独授权。 */
    private abstract static class DedicatedReceiptCreate extends Entry {
        /** 物料，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = true, order = 130)
        private Boolean materialId;
        /** 库位，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = true, order = 140)
        private Boolean binId;
        /** 颜色，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = true, order = 170)
        private Boolean color;
        /** 规格，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 180)
        private Boolean spec;
        /** 新批号，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "新批号", editable = true, order = 190)
        private Boolean batch;
        /** 数量，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 210)
        private Boolean quantity;
        /** 单价，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 220)
        private Boolean price;
    }

    /** 工具与易耗品入库单的派生与审计列。 */
    private abstract static class DedicatedReceipt extends DedicatedReceiptCreate {
        /** 单号，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 单位，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 200)
        private Boolean unit;
        /** 金额，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额", editable = false, order = 230)
        private Boolean amount;
        /** 数量合计，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 280)
        private Boolean totalQuantity;
        /** 金额合计，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额合计", editable = false, order = 290)
        private Boolean totalAmount;
        /** 创建人，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 300)
        private Boolean createByName;
        /** 创建时间，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 310)
        private Boolean createTime;
        /** 修改人，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改人", editable = false, order = 320)
        private Boolean updateByName;
        /** 修改时间，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 330)
        private Boolean updateTime;
    }

    /** 工具入库单新增填写。 */
    @FieldResource(value = "stockToolinCreate", name = "工具入库单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ToolinCreate extends DedicatedReceiptCreate {}

    /** 工具入库单查看及编辑。 */
    @FieldResource(value = "stockToolin", name = "工具入库单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Toolin extends DedicatedReceipt {}

    /** 易耗品入库单新增填写。 */
    @FieldResource(value = "stockConsumeinCreate", name = "易耗品入库单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ConsumeinCreate extends DedicatedReceiptCreate {}

    /** 易耗品入库单查看及编辑。 */
    @FieldResource(value = "stockConsumein", name = "易耗品入库单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Consumein extends DedicatedReceipt {}

    /** 工具与易耗品出库单的新增目录，具体类别单独授权。 */
    private abstract static class DedicatedIssueCreate extends Entry {
        /** 来源批次，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次", editable = true, order = 150)
        private Boolean lotId;
        /** 数量，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 210)
        private Boolean quantity;
        /** 单价，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 220)
        private Boolean price;
    }

    /** 工具与易耗品出库单的派生与审计列。 */
    private abstract static class DedicatedIssue extends DedicatedIssueCreate {
        /** 单号，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 物料，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 130)
        private Boolean materialId;
        /** 库位，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 140)
        private Boolean binId;
        /** 颜色，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 170)
        private Boolean color;
        /** 规格，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 180)
        private Boolean spec;
        /** 单位，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 200)
        private Boolean unit;
        /** 实存，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存", editable = false, order = 240)
        private Boolean balance;
        /** 可用，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用", editable = false, order = 250)
        private Boolean available;
        /** 金额，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额", editable = false, order = 230)
        private Boolean amount;
        /** 数量合计，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 280)
        private Boolean totalQuantity;
        /** 金额合计，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额合计", editable = false, order = 290)
        private Boolean totalAmount;
        /** 创建人，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 300)
        private Boolean createByName;
        /** 创建时间，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 310)
        private Boolean createTime;
        /** 修改人，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改人", editable = false, order = 320)
        private Boolean updateByName;
        /** 修改时间，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 330)
        private Boolean updateTime;
    }

    /** 工具出库单新增填写。 */
    @FieldResource(value = "stockTooloutCreate", name = "工具出库单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class TooloutCreate extends DedicatedIssueCreate {}

    /** 工具出库单查看及编辑。 */
    @FieldResource(value = "stockToolout", name = "工具出库单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Toolout extends DedicatedIssue {}

    /** 易耗品出库单新增填写。 */
    @FieldResource(value = "stockConsumeoutCreate", name = "易耗品出库单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ConsumeoutCreate extends DedicatedIssueCreate {}

    /** 易耗品出库单查看及编辑。 */
    @FieldResource(value = "stockConsumeout", name = "易耗品出库单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Consumeout extends DedicatedIssue {}

    /** 工具与易耗品调拨单的新增目录，具体类别单独授权。 */
    private abstract static class DedicatedTransferCreate extends Entry {
        /** 调入仓库，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调入仓库", editable = true, order = 50)
        private Boolean targetWarehouseId;
        /** 来源批次，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次", editable = true, order = 150)
        private Boolean lotId;
        /** 调入库位，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调入库位", editable = true, order = 160)
        private Boolean targetBinId;
        /** 新批号，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "新批号", editable = true, order = 190)
        private Boolean batch;
        /** 数量，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 210)
        private Boolean quantity;
    }

    /** 工具与易耗品调拨单的派生与审计列。 */
    private abstract static class DedicatedTransfer extends DedicatedTransferCreate {
        /** 单号，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 物料，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 130)
        private Boolean materialId;
        /** 库位，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 140)
        private Boolean binId;
        /** 颜色，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 170)
        private Boolean color;
        /** 规格，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 180)
        private Boolean spec;
        /** 单位，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 200)
        private Boolean unit;
        /** 实存，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存", editable = false, order = 240)
        private Boolean balance;
        /** 可用，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用", editable = false, order = 250)
        private Boolean available;
        /** 数量合计，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 280)
        private Boolean totalQuantity;
        /** 创建人，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 300)
        private Boolean createByName;
        /** 创建时间，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 310)
        private Boolean createTime;
        /** 修改人，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改人", editable = false, order = 320)
        private Boolean updateByName;
        /** 修改时间，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 330)
        private Boolean updateTime;
    }

    /** 工具调拨单新增填写。 */
    @FieldResource(value = "stockTooltransferCreate", name = "工具调拨单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class TooltransferCreate extends DedicatedTransferCreate {}

    /** 工具调拨单查看及编辑。 */
    @FieldResource(value = "stockTooltransfer", name = "工具调拨单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Tooltransfer extends DedicatedTransfer {}

    /** 易耗品调拨单新增填写。 */
    @FieldResource(value = "stockConsumetransferCreate", name = "易耗品调拨单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ConsumetransferCreate extends DedicatedTransferCreate {}

    /** 易耗品调拨单查看及编辑。 */
    @FieldResource(value = "stockConsumetransfer", name = "易耗品调拨单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Consumetransfer extends DedicatedTransfer {}

    /** 工具与易耗品盘点单的新增目录，具体类别单独授权。 */
    private abstract static class DedicatedCountCreate extends Entry {
        /** 来源批次，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次", editable = true, order = 150)
        private Boolean lotId;
        /** 数量，由本类单据录入。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 210)
        private Boolean quantity;
    }

    /** 工具与易耗品盘点单的派生与审计列。 */
    private abstract static class DedicatedCount extends DedicatedCountCreate {
        /** 单号，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 物料，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 130)
        private Boolean materialId;
        /** 库位，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = false, order = 140)
        private Boolean binId;
        /** 颜色，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 170)
        private Boolean color;
        /** 规格，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 180)
        private Boolean spec;
        /** 单位，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 200)
        private Boolean unit;
        /** 实存，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存", editable = false, order = 240)
        private Boolean balance;
        /** 可用，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用", editable = false, order = 250)
        private Boolean available;
        /** 账面数量，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账面数量", editable = false, order = 260)
        private Boolean bookQuantity;
        /** 盘点差异，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "盘点差异", editable = false, order = 270)
        private Boolean difference;
        /** 数量合计，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量合计", editable = false, order = 280)
        private Boolean totalQuantity;
        /** 创建人，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 300)
        private Boolean createByName;
        /** 创建时间，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 310)
        private Boolean createTime;
        /** 修改人，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改人", editable = false, order = 320)
        private Boolean updateByName;
        /** 修改时间，仅供查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 330)
        private Boolean updateTime;
    }

    /** 工具盘点单新增填写。 */
    @FieldResource(value = "stockToolcountCreate", name = "工具盘点单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ToolcountCreate extends DedicatedCountCreate {}

    /** 工具盘点单查看及编辑。 */
    @FieldResource(value = "stockToolcount", name = "工具盘点单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Toolcount extends DedicatedCount {}

    /** 易耗品盘点单新增填写。 */
    @FieldResource(value = "stockConsumecountCreate", name = "易耗品盘点单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ConsumecountCreate extends DedicatedCountCreate {}

    /** 易耗品盘点单查看及编辑。 */
    @FieldResource(value = "stockConsumecount", name = "易耗品盘点单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Consumecount extends DedicatedCount {}

    /** 成品入库单新增填写。 */
    @FieldResource(value = "stockSelfinCreate", name = "成品入库单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class SelfinCreate extends BaseEntry {
        /** 入库凭图依原单独立授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "入库凭图", editable = true, order = 351)
        private Boolean receiptImage;
        /** 出库客户依原单独立授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出库客户", editable = true, order = 352)
        private Boolean customerId;
        /** 实收匹数依原单独立授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实收匹数", editable = true, order = 353)
        private Boolean rollCount;
        /** 签收交接单依原单独立授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "签收交接单", editable = true, order = 355)
        private Boolean dispatchId;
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

    /** 成品入库单查看和修改。 */
    @FieldResource(value = "stockSelfin", name = "成品入库单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Selfin extends SelfinCreate {
        /** 财审状态依原单独立授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审状态", editable = false, order = 354)
        private Boolean financeApproved;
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
        /** 调入颜色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调入颜色", editable = true, order = 191)
        private Boolean targetColor;
        /** 调入规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调入规格", editable = true, order = 192)
        private Boolean targetSpec;
        /** 调入色系。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调入色系", editable = true, order = 193)
        private Boolean colorSeries;
        /** 释放跟单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "释放跟单", editable = true, order = 194)
        private Boolean releaseTrack;
        /** 调拨来源码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调拨来源码", editable = true, order = 195)
        private Boolean scanCode;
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
        /** 期初条码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "期初条码", editable = true, order = 191)
        private Boolean barcode;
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
        /** 样衣归还继承的真实制单行，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 205)
        private Boolean mpsLineId;
        /** 由独立启停动作修改。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码启用状态", editable = true, order = 21)
        private Boolean barcodeState;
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
        /** 销售出库凭图与入库凭图分属不同权限目录。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出库凭图", editable = true, order = 351)
        private Boolean receiptImage;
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
        /** 出货结算状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出货结算状态", editable = false, order = 981)
        private Boolean settlementStatus;
        /** 出货结算号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出货结算号", editable = false, order = 982)
        private Boolean settlementNumber;
        /** 出货结算净额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出货结算净额", editable = false, order = 983)
        private Boolean settlementAmount;
        /** 销售原价审定状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已审价", editable = false, order = 21)
        private Boolean priceApproved;
        /** 财务确认状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已财审", editable = false, order = 22)
        private Boolean financeApproved;
        /** 客户收货确认状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已收货", editable = false, order = 23)
        private Boolean received;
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
        /** 退厂单价依原单独立授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "退厂单价", editable = true, order = 230)
        private Boolean price;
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
        /** 退厂金额依原单独立授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "退厂金额", editable = false, order = 240)
        private Boolean amount;
        /** 金额合计依原单独立授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额合计", editable = false, order = 320)
        private Boolean totalAmount;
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
        /** 配比只在原配货草稿专用入口编辑，普通单头、明细与导入均不接受。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配货配比", editable = true, order = 231)
        private Boolean ratios;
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

    /** 辅料唯一码与装框新增填写。 */
    @FieldResource(value = "stockFrameCreate", name = "辅料唯一码与装框·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class FrameCreate extends Entry {
        /** 仓库物理框码，未装框时允许留空。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "辅料框码", editable = true, order = 65)
        private Boolean frameCode;
        /** 来源批次，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次", editable = true, order = 100)
        private Boolean lotId;
        /** 辅料唯一码，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "辅料唯一码", editable = true, order = 200)
        private Boolean barcode;
        /** 登记数量，可单独授权填写。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "登记数量", editable = true, order = 220)
        private Boolean quantity;
    }

    /** 辅料唯一码与装框查看和修改。 */
    @FieldResource(value = "stockFrame", name = "辅料唯一码与装框", purpose = FieldResource.Purpose.OUTPUT)
    public static class Frame extends FrameCreate {
        /** 单号，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 辅料，仅可查看。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "辅料", editable = false, order = 110)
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
        /** 由独立启停动作修改。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "条码启用状态", editable = true, order = 21)
        private Boolean barcodeState;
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
        /** 颜色留空表示覆盖全部颜色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = true, order = 160)
        private Boolean color;
        /** 规格留空表示覆盖全部物料规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 180)
        private Boolean spec;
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
        /** 物料规格条码按档案及已授权的颜色和规格定位，只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料规格条码", editable = false, order = 190)
        private Boolean materialBarcode;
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
