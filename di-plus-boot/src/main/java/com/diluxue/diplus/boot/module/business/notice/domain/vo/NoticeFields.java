package com.diluxue.diplus.boot.module.business.notice.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/**
 * 在服务启动时登记领料通知的四个独立权限目录，业务投影仍需逐个检查来源及父组。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public final class NoticeFields {
    /** 只供扫描字段目录 -> 禁止直接实例化。 */
    private NoticeFields() {}

    /** 面辅料共用填写列声明，实际资源码彼此隔离。 */
    private abstract static class Writable {
        /** 开单日期的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开单日期", editable = true, order = 11)
        private Boolean date;
        /** 来源类型的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = true, order = 12)
        private Boolean sourceType;
        /** 来源单的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单", editable = true, order = 13)
        private Boolean sourceId;
        /** 生产制单的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = true, order = 14)
        private Boolean mpsId;
        /** 发料仓的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发料仓", editable = true, order = 15)
        private Boolean warehouseId;
        /** 需料日期的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "需料日期", editable = true, order = 16)
        private Boolean dueDate;
        /** 备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 17)
        private Boolean remark;
        /** 通知明细的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "通知明细", editable = true, order = 18)
        private Boolean lines;
        /** 来源行的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源行", editable = true, order = 19)
        private Boolean demand;
        /** 通知数量的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "通知数量", editable = true, order = 20)
        private Boolean quantity;
        /** 明细备注的独立填写权限。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 21)
        private Boolean lineRemark;
        /** 出库图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出库图片", editable = true, order = 31)
        private Boolean issueImages;
        /** 强制出库原因。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "强制出库原因", editable = true, order = 32)
        private Boolean forceReason;
        /** 缸号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缸号", editable = true, order = 33)
        private Boolean dyeLot;
        /** 箱号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱号", editable = true, order = 34)
        private Boolean caseCode;
        /** 组号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "组号", editable = true, order = 35)
        private Boolean groupCode;
        /** 卷匹号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "卷匹号", editable = true, order = 36)
        private Boolean rollCode;
        /** 分框号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分框号", editable = true, order = 37)
        private Boolean frameCode;
        /** 批次条码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次条码", editable = true, order = 38)
        private Boolean scanCode;
    }

    /** 查看与修改目录额外包含由来源、流程及审计生成的只读项。 */
    private abstract static class View extends Writable {
        /** 单号只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 合计数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合计数量", editable = false, order = 3)
        private Boolean totalQuantity;
        /** 创建人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 4)
        private Boolean createByName;
        /** 创建时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 5)
        private Boolean createTime;
        /** 更新人只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 6)
        private Boolean updateByName;
        /** 更新时间只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 7)
        private Boolean updateTime;
        /** 物料只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = false, order = 22)
        private Boolean materialId;
        /** 规格只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = false, order = 23)
        private Boolean spec;
        /** 颜色只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 24)
        private Boolean color;
        /** 单位只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单位", editable = false, order = 25)
        private Boolean unit;
        /** 来源剩余数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源剩余数量", editable = false, order = 26)
        private Boolean remaining;
        /** 配库明细只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配库明细", editable = false, order = 27)
        private Boolean allocations;
        /** 批次只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批次", editable = false, order = 28)
        private Boolean lotId;
        /** 配库数量只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配库数量", editable = false, order = 29)
        private Boolean allocatedQuantity;
        /** 领料单只读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "领料单", editable = false, order = 30)
        private Boolean targetId;
        /** 原申请单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原申请单", editable = false, order = 39)
        private Boolean applicationId;
        /** 余料盘点单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "余料盘点单", editable = false, order = 40)
        private Boolean countId;
    }

    /** 面料领料通知单新增填写。 */
    @FieldResource(value = "noticeFabricCreate", name = "面料领料通知单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static final class FabricCreate extends Writable {}

    /** 面料领料通知单查看及修改。 */
    @FieldResource(value = "noticeFabric", name = "面料领料通知单", purpose = FieldResource.Purpose.OUTPUT)
    public static final class Fabric extends View {}

    /** 辅料领料通知单新增填写。 */
    @FieldResource(value = "noticeAccessoryCreate", name = "辅料领料通知单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static final class AccessoryCreate extends Writable {}

    /** 辅料领料通知单查看及修改。 */
    @FieldResource(value = "noticeAccessory", name = "辅料领料通知单", purpose = FieldResource.Purpose.OUTPUT)
    public static final class Accessory extends View {}
}
