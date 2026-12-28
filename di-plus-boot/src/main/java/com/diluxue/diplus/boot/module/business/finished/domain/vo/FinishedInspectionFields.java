package com.diluxue.diplus.boot.module.business.finished.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/**
 * 成品检验单的录入和查看范围。复检沿用新增字段，复检动作另行授权。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public final class FinishedInspectionFields {
    private FinishedInspectionFields() {}

    /** 录入检验数据。 */
    @FieldResource(value = "finishedInspectionCreate", name = "成品检验单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 生产制单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = true, order = 10)
        private Boolean mpsId;
        /** 制单配码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单配码", editable = true, order = 20)
        private Boolean mpsLineId;
        /** 送检日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送检日期", editable = true, order = 30)
        private Boolean date;
        /** 送检件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送检件数", editable = true, order = 35)
        private Boolean batchQty;
        /** 实检件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实检件数", editable = true, order = 40)
        private Boolean inspectionQty;
        /** 不良件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不良件数", editable = true, order = 50)
        private Boolean badQty;
        /** 缺陷说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷说明", editable = true, order = 60)
        private Boolean defect;
        /** 缺陷图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷图片", editable = true, order = 70)
        private Boolean defectImages;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 80)
        private Boolean remark;
        /** 检验项目明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验项目明细", editable = true, order = 90)
        private Boolean lines;
        /** 实测尺寸。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实测尺寸", editable = true, order = 100)
        private Boolean actual;
        /** 项目合格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目合格", editable = true, order = 110)
        private Boolean qualified;
        /** 检验说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验说明", editable = true, order = 120)
        private Boolean note;
    }

    /** 查看或修改。来源、方案、日期和计算结果不能随草稿变更。 */
    @FieldResource(value = "finishedInspection", name = "成品检验单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Edit {
        /** 单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验单号", editable = false, order = 130)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 140)
        private Boolean status;
        /** 送检日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送检日期", editable = false, order = 150)
        private Boolean date;
        /** 生产制单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = false, order = 160)
        private Boolean mpsId;
        /** 制单配码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单配码", editable = false, order = 170)
        private Boolean mpsLineId;
        /** 制单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 180)
        private Boolean mpsNo;
        /** 生产订单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产订单号", editable = false, order = 190)
        private Boolean productionNo;
        /** 款号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = false, order = 200)
        private Boolean itemCode;
        /** 款名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款名", editable = false, order = 210)
        private Boolean itemName;
        /** PO。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 220)
        private Boolean po;
        /** 颜色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 230)
        private Boolean color;
        /** 尺码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 240)
        private Boolean sizeName;
        /** 配码件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配码件数", editable = false, order = 250)
        private Boolean lineQuantity;
        /** 送检件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "送检件数", editable = true, order = 35)
        private Boolean batchQty;
        /** 实检件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实检件数", editable = true, order = 260)
        private Boolean inspectionQty;
        /** 不良件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不良件数", editable = true, order = 270)
        private Boolean badQty;
        /** 合格件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合格件数", editable = false, order = 280)
        private Boolean goodQty;
        /** 检验合格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验合格", editable = false, order = 290)
        private Boolean passed;
        /** 原检验单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原检验单", editable = false, order = 300)
        private Boolean parentId;
        /** 检验方案。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验方案", editable = false, order = 310)
        private Boolean planId;
        /** 缺陷说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷说明", editable = true, order = 320)
        private Boolean defect;
        /** 缺陷图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷图片", editable = true, order = 330)
        private Boolean defectImages;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 340)
        private Boolean remark;
        /** 检验类别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验类别", editable = false, order = 350)
        private Boolean kind;
        /** 检验项目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验项目", editable = false, order = 360)
        private Boolean label;
        /** 检验标准。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验标准", editable = false, order = 370)
        private Boolean standard;
        /** 尺寸公差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸公差", editable = false, order = 380)
        private Boolean tolerance;
        /** 实测尺寸。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实测尺寸", editable = true, order = 390)
        private Boolean actual;
        /** 项目合格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目合格", editable = true, order = 400)
        private Boolean qualified;
        /** 检验说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验说明", editable = true, order = 410)
        private Boolean note;
        /** 检验项目明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验项目明细", editable = true, order = 420)
        private Boolean lines;
        /** 原检验单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原检验单号", editable = false, order = 430)
        private Boolean parentNo;
        /** 检验方案名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "检验方案名称", editable = false, order = 440)
        private Boolean planName;
        /** 方案要求。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案要求", editable = false, order = 450)
        private Boolean requirement;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 460)
        private Boolean createTime;
        /** 修改时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 470)
        private Boolean updateTime;
        /** 可送检数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可送检数", editable = false, order = 480)
        private Boolean availableQty;
    }
}
