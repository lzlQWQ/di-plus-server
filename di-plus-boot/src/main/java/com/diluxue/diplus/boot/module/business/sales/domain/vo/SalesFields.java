package com.diluxue.diplus.boot.module.business.sales.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/** 销售订单头行共用同一授权入口，新增和编辑分开。 */
public final class SalesFields {
    private SalesFields() {}

    /** 可新增填写的业务字段。 */
    @FieldResource(value = "salesOrderCreate", name = "销售订单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 开单日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开单日期", editable = true, order = 40)
        private Boolean date;
        /** 客户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 50)
        private Boolean customerId;
        /** 店铺。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "店铺", editable = true, order = 60)
        private Boolean shop;
        /** 交货日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货日期", editable = true, order = 70)
        private Boolean dueDate;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 80)
        private Boolean remark;
        /** 款色码规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色码规格", editable = true, order = 130)
        private Boolean skuId;
        /** PO。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = true, order = 140)
        private Boolean po;
        /** 订单数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单数量", editable = true, order = 150)
        private Boolean quantity;
        /** 销售单价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "销售单价", editable = true, order = 160)
        private Boolean price;
        /** 明细备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 180)
        private Boolean lineRemark;
        /** 销售明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "销售明细", editable = true, order = 190)
        private Boolean lines;
    }

    /** 业务录入字段和系统只读信息。 */
    @FieldResource(value = "salesOrder", name = "销售订单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Edit extends Create {
        /** 单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 10)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 合计数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计数量", editable = false, order = 90)
        private Boolean totalQuantity;
        /** 合计金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计金额", editable = false, order = 100)
        private Boolean totalAmount;
        /** 明细金额。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细金额", editable = false, order = 170)
        private Boolean amount;
        /** 已配及直销占用。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已配及直销占用", editable = false, order = 200)
        private Boolean used;
        /** 剩余可配。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "剩余可配", editable = false, order = 210)
        private Boolean available;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 220)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 230)
        private Boolean updateTime;
    }
}
