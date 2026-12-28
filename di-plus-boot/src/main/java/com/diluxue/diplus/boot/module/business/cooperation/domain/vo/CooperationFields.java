package com.diluxue.diplus.boot.module.business.cooperation.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/**
 * 外协授权目录。各单独立注册查看修改和新增填写，复用字段声明不会共享授权。
 * 单号、状态、计算、审计列只参加查看，业务服务另校验本单状态、明细组和来源权限。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public final class CooperationFields {
    /** 仅用于启动期登记字段，无需创建目录对象。 */
    private CooperationFields() {}

    /** 成品出入库共用的填写列。 */
    private abstract static class GoodsMovementCreate {
        /** 业务日期的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 来源单据的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 12)
        private Boolean sourceId;
        /** 出入库仓库的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出入库仓库", editable = true, order = 13)
        private Boolean warehouseId;
        /** 备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 14)
        private Boolean remark;
        /** 单据明细的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据明细", editable = true, order = 15)
        private Boolean lines;
        /** 行类型的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行类型", editable = true, order = 16)
        private Boolean lineType;
        /** 来源明细的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源明细", editable = true, order = 17)
        private Boolean sourceLineId;
        /** 成品款号的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = true, order = 18)
        private Boolean styleId;
        /** PO的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = true, order = 19)
        private Boolean po;
        /** 成品颜色的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品颜色", editable = true, order = 20)
        private Boolean color;
        /** 成品尺码的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品尺码", editable = true, order = 21)
        private Boolean size;
        /** 数量的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 22)
        private Boolean quantity;
        /** 单价的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 23)
        private Boolean price;
        /** 明细备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 24)
        private Boolean lineRemark;
    }

    /** 成品出入库在查询和修改页面追加的只读列。 */
    private abstract static class GoodsMovement extends GoodsMovementCreate {
        /** 单号只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 合计数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计数量", editable = false, order = 3)
        private Boolean totalQuantity;
        /** 合计金额只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计金额", editable = false, order = 4)
        private Boolean totalAmount;
        /** 创建人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 5)
        private Boolean createByName;
        /** 创建时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 6)
        private Boolean createTime;
        /** 更新人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 7)
        private Boolean updateByName;
        /** 更新时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 8)
        private Boolean updateTime;
        /** 行金额只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行金额", editable = false, order = 9)
        private Boolean amount;
        /** 可用数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 10)
        private Boolean available;
    }

    /** 按库存批次领料共用的填写列。 */
    private abstract static class PickingCreate {
        /** 业务日期的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 来源单据的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 12)
        private Boolean sourceId;
        /** 出入库仓库的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出入库仓库", editable = true, order = 13)
        private Boolean warehouseId;
        /** 备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 14)
        private Boolean remark;
        /** 单据明细的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据明细", editable = true, order = 15)
        private Boolean lines;
        /** 行类型的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行类型", editable = true, order = 16)
        private Boolean lineType;
        /** 来源明细的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源明细", editable = true, order = 17)
        private Boolean sourceLineId;
        /** 面辅料的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = true, order = 18)
        private Boolean materialId;
        /** 物料规格的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料规格", editable = true, order = 19)
        private Boolean spec;
        /** 领料库存批次的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "领料库存批次", editable = true, order = 20)
        private Boolean stockId;
        /** 数量的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 21)
        private Boolean quantity;
        /** 单价的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 22)
        private Boolean price;
        /** 明细备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 23)
        private Boolean lineRemark;
    }

    /** 按库存批次领料在查询和修改页面追加的只读列。 */
    private abstract static class Picking extends PickingCreate {
        /** 单号只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 合计数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计数量", editable = false, order = 3)
        private Boolean totalQuantity;
        /** 合计金额只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计金额", editable = false, order = 4)
        private Boolean totalAmount;
        /** 创建人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 5)
        private Boolean createByName;
        /** 创建时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 6)
        private Boolean createTime;
        /** 更新人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 7)
        private Boolean updateByName;
        /** 更新时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 8)
        private Boolean updateTime;
        /** 行金额只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行金额", editable = false, order = 9)
        private Boolean amount;
        /** 可用数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 10)
        private Boolean available;
    }

    /** 加工物料入库共用的填写列。 */
    private abstract static class MaterialReceiptCreate {
        /** 业务日期的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 来源单据的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 12)
        private Boolean sourceId;
        /** 出入库仓库的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出入库仓库", editable = true, order = 13)
        private Boolean warehouseId;
        /** 备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 14)
        private Boolean remark;
        /** 单据明细的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据明细", editable = true, order = 15)
        private Boolean lines;
        /** 行类型的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行类型", editable = true, order = 16)
        private Boolean lineType;
        /** 来源明细的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源明细", editable = true, order = 17)
        private Boolean sourceLineId;
        /** 面辅料的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = true, order = 18)
        private Boolean materialId;
        /** 物料规格的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料规格", editable = true, order = 19)
        private Boolean spec;
        /** 数量的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 20)
        private Boolean quantity;
        /** 单价的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 21)
        private Boolean price;
        /** 明细备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 22)
        private Boolean lineRemark;
    }

    /** 加工物料入库在查询和修改页面追加的只读列。 */
    private abstract static class MaterialReceipt extends MaterialReceiptCreate {
        /** 单号只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 合计数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计数量", editable = false, order = 3)
        private Boolean totalQuantity;
        /** 合计金额只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计金额", editable = false, order = 4)
        private Boolean totalAmount;
        /** 创建人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 5)
        private Boolean createByName;
        /** 创建时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 6)
        private Boolean createTime;
        /** 更新人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 7)
        private Boolean updateByName;
        /** 更新时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 8)
        private Boolean updateTime;
        /** 行金额只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行金额", editable = false, order = 9)
        private Boolean amount;
        /** 可用数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 10)
        private Boolean available;
    }

    /** 成品外购单新增填写字段。 */
    @FieldResource(value = "cooperationBuyCreate", name = "成品外购单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class BuyCreate {
        /** 业务日期的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 供应商的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应商", editable = true, order = 12)
        private Boolean supplierId;
        /** 交货日期的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货日期", editable = true, order = 13)
        private Boolean dueDate;
        /** 跟单员的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "跟单员", editable = true, order = 14)
        private Boolean employeeId;
        /** 合同条款的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同条款", editable = true, order = 15)
        private Boolean contractId;
        /** 其他费用的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他费用", editable = true, order = 16)
        private Boolean extraFee;
        /** 备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 17)
        private Boolean remark;
        /** 单据明细的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据明细", editable = true, order = 18)
        private Boolean lines;
        /** 行类型的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行类型", editable = true, order = 19)
        private Boolean lineType;
        /** 成品款号的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = true, order = 20)
        private Boolean styleId;
        /** PO的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = true, order = 21)
        private Boolean po;
        /** 成品颜色的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品颜色", editable = true, order = 22)
        private Boolean color;
        /** 成品尺码的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品尺码", editable = true, order = 23)
        private Boolean size;
        /** 数量的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 24)
        private Boolean quantity;
        /** 单价的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 25)
        private Boolean price;
        /** 明细备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 26)
        private Boolean lineRemark;
    }

    /** 成品外购单查看及修改字段。 */
    @FieldResource(value = "cooperationBuy", name = "成品外购单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Buy extends BuyCreate {
        /** 单号只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 合计数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计数量", editable = false, order = 3)
        private Boolean totalQuantity;
        /** 合计金额只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计金额", editable = false, order = 4)
        private Boolean totalAmount;
        /** 创建人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 5)
        private Boolean createByName;
        /** 创建时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 6)
        private Boolean createTime;
        /** 更新人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 7)
        private Boolean updateByName;
        /** 更新时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 8)
        private Boolean updateTime;
        /** 行金额只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行金额", editable = false, order = 9)
        private Boolean amount;
        /** 可用数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 10)
        private Boolean available;
    }

    /** 外购入库单新增填写字段。 */
    @FieldResource(value = "cooperationBuyinCreate", name = "外购入库单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class BuyinCreate extends GoodsMovementCreate {}

    /** 外购入库单查看及修改字段。 */
    @FieldResource(value = "cooperationBuyin", name = "外购入库单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Buyin extends GoodsMovement {}

    /** 外购退货单新增填写字段。 */
    @FieldResource(value = "cooperationBuyreturnCreate", name = "外购退货单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class BuyreturnCreate extends GoodsMovementCreate {}

    /** 外购退货单查看及修改字段。 */
    @FieldResource(value = "cooperationBuyreturn", name = "外购退货单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Buyreturn extends GoodsMovement {}

    /** 外协加工单新增填写字段。 */
    @FieldResource(value = "cooperationProcessCreate", name = "外协加工单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ProcessCreate {
        /** 业务日期的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 加工厂的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = true, order = 12)
        private Boolean factoryId;
        /** 交货日期的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货日期", editable = true, order = 13)
        private Boolean dueDate;
        /** 生产订单的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产订单", editable = true, order = 14)
        private Boolean productionId;
        /** 外发工序的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外发工序", editable = true, order = 15)
        private Boolean processId;
        /** 跟单员的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "跟单员", editable = true, order = 16)
        private Boolean employeeId;
        /** 合同条款的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同条款", editable = true, order = 17)
        private Boolean contractId;
        /** 其他费用的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他费用", editable = true, order = 18)
        private Boolean extraFee;
        /** 备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 19)
        private Boolean remark;
        /** 单据明细的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据明细", editable = true, order = 20)
        private Boolean lines;
        /** 行类型的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行类型", editable = true, order = 21)
        private Boolean lineType;
        /** 生产订单行的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产订单行", editable = true, order = 22)
        private Boolean productionLineId;
        /** 成品款号的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = true, order = 23)
        private Boolean styleId;
        /** PO的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = true, order = 24)
        private Boolean po;
        /** 成品颜色的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品颜色", editable = true, order = 25)
        private Boolean color;
        /** 成品尺码的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品尺码", editable = true, order = 26)
        private Boolean size;
        /** 面辅料的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = true, order = 27)
        private Boolean materialId;
        /** 物料规格的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料规格", editable = true, order = 28)
        private Boolean spec;
        /** 数量的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 29)
        private Boolean quantity;
        /** 单价的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 30)
        private Boolean price;
        /** 明细备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 31)
        private Boolean lineRemark;
    }

    /** 外协加工单查看及修改字段。 */
    @FieldResource(value = "cooperationProcess", name = "外协加工单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Process extends ProcessCreate {
        /** 单号只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 合计数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计数量", editable = false, order = 3)
        private Boolean totalQuantity;
        /** 合计金额只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计金额", editable = false, order = 4)
        private Boolean totalAmount;
        /** 创建人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 5)
        private Boolean createByName;
        /** 创建时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 6)
        private Boolean createTime;
        /** 更新人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 7)
        private Boolean updateByName;
        /** 更新时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 8)
        private Boolean updateTime;
        /** 行金额只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行金额", editable = false, order = 9)
        private Boolean amount;
        /** 可用数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 10)
        private Boolean available;
    }

    /** 外协领面料单新增填写字段。 */
    @FieldResource(value = "cooperationFabricpickCreate", name = "外协领面料单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class FabricpickCreate extends PickingCreate {}

    /** 外协领面料单查看及修改字段。 */
    @FieldResource(value = "cooperationFabricpick", name = "外协领面料单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Fabricpick extends Picking {}

    /** 外协领辅料单新增填写字段。 */
    @FieldResource(value = "cooperationAccessorypickCreate", name = "外协领辅料单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class AccessorypickCreate extends PickingCreate {}

    /** 外协领辅料单查看及修改字段。 */
    @FieldResource(value = "cooperationAccessorypick", name = "外协领辅料单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Accessorypick extends Picking {}

    /** 外协入库单新增填写字段。 */
    @FieldResource(value = "cooperationProcessinCreate", name = "外协入库单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ProcessinCreate extends GoodsMovementCreate {}

    /** 外协入库单查看及修改字段。 */
    @FieldResource(value = "cooperationProcessin", name = "外协入库单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Processin extends GoodsMovement {}

    /** 外协退货单新增填写字段。 */
    @FieldResource(value = "cooperationProcessreturnCreate", name = "外协退货单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ProcessreturnCreate extends GoodsMovementCreate {}

    /** 外协退货单查看及修改字段。 */
    @FieldResource(value = "cooperationProcessreturn", name = "外协退货单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Processreturn extends GoodsMovement {}

    /** 外协结算单新增填写字段。 */
    @FieldResource(value = "cooperationSettleCreate", name = "外协结算单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class SettleCreate {
        /** 业务日期的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 来源单据的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 12)
        private Boolean sourceId;
        /** 备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 13)
        private Boolean remark;
        /** 单据明细的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据明细", editable = true, order = 14)
        private Boolean lines;
        /** 行类型的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行类型", editable = true, order = 15)
        private Boolean lineType;
        /** 来源明细的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源明细", editable = true, order = 16)
        private Boolean sourceLineId;
        /** 成品款号的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品款号", editable = true, order = 17)
        private Boolean styleId;
        /** PO的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = true, order = 18)
        private Boolean po;
        /** 成品颜色的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品颜色", editable = true, order = 19)
        private Boolean color;
        /** 成品尺码的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成品尺码", editable = true, order = 20)
        private Boolean size;
        /** 数量的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 21)
        private Boolean quantity;
        /** 单价的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 22)
        private Boolean price;
        /** 明细备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 23)
        private Boolean lineRemark;
    }

    /** 外协结算单查看及修改字段。 */
    @FieldResource(value = "cooperationSettle", name = "外协结算单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Settle extends SettleCreate {
        /** 单号只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 合计数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计数量", editable = false, order = 3)
        private Boolean totalQuantity;
        /** 合计金额只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计金额", editable = false, order = 4)
        private Boolean totalAmount;
        /** 创建人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 5)
        private Boolean createByName;
        /** 创建时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 6)
        private Boolean createTime;
        /** 更新人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 7)
        private Boolean updateByName;
        /** 更新时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 8)
        private Boolean updateTime;
        /** 行金额只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行金额", editable = false, order = 9)
        private Boolean amount;
        /** 可用数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 10)
        private Boolean available;
    }

    /** 物料加工单新增填写字段。 */
    @FieldResource(value = "cooperationMaterialCreate", name = "物料加工单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class MaterialCreate {
        /** 业务日期的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 11)
        private Boolean date;
        /** 加工厂的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工厂", editable = true, order = 12)
        private Boolean factoryId;
        /** 交货日期的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货日期", editable = true, order = 13)
        private Boolean dueDate;
        /** 外发工序的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外发工序", editable = true, order = 14)
        private Boolean processId;
        /** 跟单员的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "跟单员", editable = true, order = 15)
        private Boolean employeeId;
        /** 合同条款的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合同条款", editable = true, order = 16)
        private Boolean contractId;
        /** 其他费用的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他费用", editable = true, order = 17)
        private Boolean extraFee;
        /** 备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 18)
        private Boolean remark;
        /** 单据明细的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据明细", editable = true, order = 19)
        private Boolean lines;
        /** 行类型的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行类型", editable = true, order = 20)
        private Boolean lineType;
        /** 面辅料的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = true, order = 21)
        private Boolean materialId;
        /** 物料规格的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料规格", editable = true, order = 22)
        private Boolean spec;
        /** 数量的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 23)
        private Boolean quantity;
        /** 单价的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 24)
        private Boolean price;
        /** 明细备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 25)
        private Boolean lineRemark;
    }

    /** 物料加工单查看及修改字段。 */
    @FieldResource(value = "cooperationMaterial", name = "物料加工单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Material extends MaterialCreate {
        /** 单号只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 合计数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计数量", editable = false, order = 3)
        private Boolean totalQuantity;
        /** 合计金额只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计金额", editable = false, order = 4)
        private Boolean totalAmount;
        /** 创建人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 5)
        private Boolean createByName;
        /** 创建时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 6)
        private Boolean createTime;
        /** 更新人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 7)
        private Boolean updateByName;
        /** 更新时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 8)
        private Boolean updateTime;
        /** 行金额只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行金额", editable = false, order = 9)
        private Boolean amount;
        /** 可用数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用数量", editable = false, order = 10)
        private Boolean available;
    }

    /** 加工领面料单新增填写字段。 */
    @FieldResource(value = "cooperationFabricissueCreate", name = "加工领面料单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class FabricissueCreate extends PickingCreate {}

    /** 加工领面料单查看及修改字段。 */
    @FieldResource(value = "cooperationFabricissue", name = "加工领面料单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Fabricissue extends Picking {}

    /** 加工领辅料单新增填写字段。 */
    @FieldResource(value = "cooperationAccessoryissueCreate", name = "加工领辅料单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class AccessoryissueCreate extends PickingCreate {}

    /** 加工领辅料单查看及修改字段。 */
    @FieldResource(value = "cooperationAccessoryissue", name = "加工领辅料单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Accessoryissue extends Picking {}

    /** 加工面料入库单新增填写字段。 */
    @FieldResource(value = "cooperationFabricinCreate", name = "加工面料入库单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class FabricinCreate extends MaterialReceiptCreate {}

    /** 加工面料入库单查看及修改字段。 */
    @FieldResource(value = "cooperationFabricin", name = "加工面料入库单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Fabricin extends MaterialReceipt {}

    /** 加工辅料入库单新增填写字段。 */
    @FieldResource(value = "cooperationAccessoryinCreate", name = "加工辅料入库单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class AccessoryinCreate extends MaterialReceiptCreate {}

    /** 加工辅料入库单查看及修改字段。 */
    @FieldResource(value = "cooperationAccessoryin", name = "加工辅料入库单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Accessoryin extends MaterialReceipt {}
}
