package com.diluxue.diplus.boot.module.business.quality.workshop.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.fasterxml.jackson.annotation.JsonValue;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 按授权投影的质检单或汇总。
 * @author DiPlus
 * @since 2026/12/29
 */
public record WorkshopVO(@JsonValue Map<String,Object> fields) {
    /** 仅保留动作和时间。 */
    public record History(LocalDateTime occurTime, String operation) {}

    /** 业务查询及编辑目录。 */
    @FieldResource(value = "qualityWorkshop", name = "车间质检任务", purpose = FieldResource.Purpose.OUTPUT)
    public static class Fields {
        /** 质检单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "质检单号", editable = false, order = 10)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 20)
        private Boolean status;
        /** 派工单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "派工单", editable = false, order = 30)
        private Boolean dispatchId;
        /** 派工单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "派工单号", editable = false, order = 40)
        private Boolean dispatchNo;
        /** 制单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单", editable = false, order = 50)
        private Boolean mpsId;
        /** 制单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单号", editable = false, order = 60)
        private Boolean mpsNo;
        /** 款号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = false, order = 70)
        private Boolean itemCode;
        /** 颜色。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 80)
        private Boolean color;
        /** 尺码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 90)
        private Boolean sizeName;
        /** 工序。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序", editable = false, order = 100)
        private Boolean processName;
        /** 委派人员。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "委派人员", editable = true, order = 110)
        private Boolean inspectorId;
        /** 实检件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实检件数", editable = false, order = 120)
        private Boolean inspectionQty;
        /** 不良件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不良件数", editable = true, order = 130)
        private Boolean badQty;
        /** 合格计件。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合格计件", editable = false, order = 140)
        private Boolean acceptedQty;
        /** 返修完成数不覆盖原不良。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "返修完成数", editable = false, order = 165)
        private Boolean repairedQty;
        /** 缺陷说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "缺陷说明", editable = true, order = 150)
        private Boolean defect;
        /** 任务备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "任务备注", editable = true, order = 160)
        private Boolean remark;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 170)
        private Boolean createTime;
        /** 修改时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 180)
        private Boolean updateTime;
        /** 任务阶段图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "任务图片", editable = true, order = 190)
        private Boolean taskImages;
        /** 确认阶段图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "确认图片", editable = true, order = 200)
        private Boolean confirmImages;
        /** 结果阶段图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结果图片", editable = true, order = 210)
        private Boolean resultImages;
        /** 立项单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "中标项目", editable = true, order = 220)
        private Boolean projectId;
        /** 项目用料来源。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目用料行", editable = true, order = 230)
        private Boolean projectLineId;
        /** 立项单号快照。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目单号", editable = false, order = 240)
        private Boolean projectNumber;
        /** 报价用料名称快照。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价用料", editable = false, order = 250)
        private Boolean materialName;
    }

    /** 新增填写目录。 */
    @FieldResource(value = "qualityWorkshopCreate", name = "车间质检任务·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 派工单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "派工单", editable = true, order = 10)
        private Boolean dispatchId;
        /** 委派人员。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "委派人员", editable = true, order = 20)
        private Boolean inspectorId;
        /** 任务备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "任务备注", editable = true, order = 30)
        private Boolean remark;
        /** 新建任务图片。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "任务图片", editable = true, order = 40)
        private Boolean taskImages;
        /** 中标项目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "中标项目", editable = true, order = 50)
        private Boolean projectId;
        /** 报价用料行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目用料行", editable = true, order = 60)
        private Boolean projectLineId;
    }
}
