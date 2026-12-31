package com.diluxue.diplus.boot.module.business.mps.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/** 制单录入权限与系统生成、来源携带的只读信息分离。 */
public final class MpsFields {
    private MpsFields() {}

    /** 新增填写。 */
    @FieldResource(value = "mpsOrderCreate", name = "生产制单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 生产订单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产订单", editable = true, order = 10)
        private Boolean productionId;
        /** 开单日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开单日期", editable = true, order = 20)
        private Boolean date;
        /** 交期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交期", editable = true, order = 30)
        private Boolean dueDate;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 40)
        private Boolean remark;
        /** 配码明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "配码明细", editable = true, order = 50)
        private Boolean lines;
        /** 生产行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产行", editable = true, order = 60)
        private Boolean productionLineId;
        /** 分单数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分单数量", editable = true, order = 70)
        private Boolean quantity;
        /** 行备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行备注", editable = true, order = 80)
        private Boolean lineRemark;
        /** 制单工序。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单工序", editable = true, order = 90)
        private Boolean steps;
        /** 工序。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序", editable = true, order = 100)
        private Boolean operationId;
        /** 工价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工价", editable = true, order = 110)
        private Boolean price;
        /** 工序备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序备注", editable = true, order = 120)
        private Boolean stepRemark;
    }

    /** 生产资料与系统字段只读。 */
    @FieldResource(value = "mpsOrder", name = "生产制单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Edit extends Create {
        /** 制单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 130)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 140)
        private Boolean status;
        /** 普通编辑、下达和导入均不得写入开裁许可。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "允许开裁", editable = false, order = 145)
        private Boolean cutAllowedFlag;
        /** 总件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "总件数", editable = false, order = 150)
        private Boolean totalQuantity;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 160)
        private Boolean createTime;
        /** 修改时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 170)
        private Boolean updateTime;
        /** 款式。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款式", editable = false, order = 180)
        private Boolean itemId;
        /** 款号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = false, order = 190)
        private Boolean itemCode;
        /** 款名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款名", editable = false, order = 200)
        private Boolean itemName;
        /** PO。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "PO", editable = false, order = 210)
        private Boolean po;
        /** 颜色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 220)
        private Boolean color;
        /** 尺码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 230)
        private Boolean sizeName;
        /** 订单数量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单数量", editable = false, order = 240)
        private Boolean orderQuantity;
        /** 已下达。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已下达", editable = false, order = 250)
        private Boolean used;
        /** 可下达。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可下达", editable = false, order = 260)
        private Boolean available;
        /** 工序编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序编码", editable = false, order = 270)
        private Boolean operationCode;
        /** 工时。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工时", editable = false, order = 280)
        private Boolean workHours;
        /** 生产要求。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产要求", editable = false, order = 290)
        private Boolean productionRemark;
        /** 包装要求。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装要求", editable = false, order = 300)
        private Boolean packingRemark;
        /** 用料。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用料", editable = false, order = 310)
        private Boolean materials;
        /** 物料编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料编码", editable = false, order = 320)
        private Boolean materialCode;
        /** 物料名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料名称", editable = false, order = 330)
        private Boolean materialName;
        /** 物料规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料规格", editable = false, order = 340)
        private Boolean specName;
        /** 用量单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用量单位", editable = false, order = 350)
        private Boolean unitName;
        /** 用途。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用途", editable = false, order = 360)
        private Boolean usageName;
        /** 物料色号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料色号", editable = false, order = 370)
        private Boolean colorNumber;
        /** 适用款色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用款色", editable = false, order = 380)
        private Boolean styleColor;
        /** 适用款码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用款码", editable = false, order = 390)
        private Boolean styleSize;
        /** 单耗。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单耗", editable = false, order = 400)
        private Boolean singleQty;
        /** 损耗率。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率", editable = false, order = 410)
        private Boolean lossRate;
        /** 需求量。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "需求量", editable = false, order = 420)
        private Boolean requiredQty;
        /** 尺寸表。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸表", editable = false, order = 430)
        private Boolean measurements;
        /** 部位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = false, order = 440)
        private Boolean position;
        /** 量法。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "量法", editable = false, order = 450)
        private Boolean method;
        /** 尺码编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码编码", editable = false, order = 460)
        private Boolean sizeCode;
        /** 尺寸值。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸值", editable = false, order = 470)
        private Boolean value;
        /** 公差。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "公差", editable = false, order = 480)
        private Boolean tolerance;
        /** 工艺。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺", editable = false, order = 490)
        private Boolean crafts;
        /** 工艺要求。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺要求", editable = false, order = 500)
        private Boolean instruction;
        /** 外发路线。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外发路线", editable = false, order = 510)
        private Boolean routes;
        /** 花型号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "花型号", editable = false, order = 520)
        private Boolean patternCode;
        /** 花型名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "花型名", editable = false, order = 530)
        private Boolean patternName;
        /** 工艺说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺说明", editable = false, order = 540)
        private Boolean craftRemark;
        /** 路线工价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "路线工价", editable = false, order = 550)
        private Boolean routePrice;
        /** 箱规。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱规", editable = false, order = 560)
        private Boolean packs;
        /** 包装名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装名称", editable = false, order = 570)
        private Boolean packName;
        /** 每箱件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每箱件数", editable = false, order = 580)
        private Boolean pieces;
        /** 箱长。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱长", editable = false, order = 590)
        private Boolean boxLength;
        /** 箱宽。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱宽", editable = false, order = 600)
        private Boolean boxWidth;
        /** 箱高。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱高", editable = false, order = 610)
        private Boolean boxHeight;
        /** 箱重。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱重", editable = false, order = 620)
        private Boolean boxWeight;
    }
}
