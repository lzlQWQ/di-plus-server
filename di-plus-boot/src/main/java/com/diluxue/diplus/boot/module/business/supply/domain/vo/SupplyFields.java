package com.diluxue.diplus.boot.module.business.supply.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/** 独立登记各单据的查看、编辑及新增权限。只用作目录，输出在投影前同时校验来源。 */
public final class SupplyFields {
    private SupplyFields() {}

    @FieldResource(value = "supplyWarehouse", name = "仓库档案", purpose = FieldResource.Purpose.OUTPUT)
    public static class Warehouse {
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属公司", editable = true, order = 7)
        private Boolean companyId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "地址", editable = true, order = 8)
        private Boolean address;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 9)
        private Boolean remark;
    }

    @FieldResource(value = "supplyWarehouseCreate", name = "仓库档案·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class WarehouseCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 2)
        private Boolean name;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属公司", editable = true, order = 3)
        private Boolean companyId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "地址", editable = true, order = 4)
        private Boolean address;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
    }

    @FieldResource(value = "supplyBin", name = "货位档案", purpose = FieldResource.Purpose.OUTPUT)
    public static class Bin {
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 6)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 7)
        private Boolean name;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 8)
        private Boolean remark;
    }

    @FieldResource(value = "supplyBinCreate", name = "货位档案·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class BinCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 2)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "名称", editable = true, order = 3)
        private Boolean name;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 4)
        private Boolean remark;
    }

    @FieldResource(value = "supplyGrant", name = "仓库授权", purpose = FieldResource.Purpose.OUTPUT)
    public static class Grant {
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 6)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "授权人员", editable = true, order = 7)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 8)
        private Boolean remark;
    }

    @FieldResource(value = "supplyGrantCreate", name = "仓库授权·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class GrantCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 2)
        private Boolean warehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "授权人员", editable = true, order = 3)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 4)
        private Boolean remark;
    }

    @FieldResource(value = "supplySubject", name = "凭证科目", purpose = FieldResource.Purpose.OUTPUT)
    public static class Subject {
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

    @FieldResource(value = "supplyReceipt", name = "采购收货", purpose = FieldResource.Purpose.OUTPUT)
    public static class Receipt {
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

    @FieldResource(value = "supplyInbound", name = "采购入库", purpose = FieldResource.Purpose.OUTPUT)
    public static class Inbound {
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货位", editable = true, order = 13)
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货位", editable = true, order = 3)
        private Boolean binId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 4)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
    }

    @FieldResource(value = "supplyReject", name = "不良退货", purpose = FieldResource.Purpose.OUTPUT)
    public static class Reject {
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货位", editable = false, order = 13)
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货位", editable = false, order = 13)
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货位", editable = false, order = 13)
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货位", editable = false, order = 13)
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货位", editable = false, order = 13)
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
    }

    @FieldResource(value = "supplyScheduleCreate", name = "生产排产·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ScheduleCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean bizDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产明细", editable = true, order = 2)
        private Boolean productionId;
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
