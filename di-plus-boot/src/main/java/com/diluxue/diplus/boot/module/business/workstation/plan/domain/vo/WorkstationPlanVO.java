package com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.List;
import java.util.Map;

/**
 * 工位方案按真实权限逐字段投影。关联标签及人员标识只随目标字段和来源权限同时返回。
 * @author DiPlus
 * @since 2026/12/31
 */
public record WorkstationPlanVO(@JsonValue Map<String, Object> fields) {
    /** 业务选择器只接受当前可见的真实来源标识。 */
    public record Option(@SerializeAsString Long id, String label, Integer version) {}

    /** 制单工序按行主键选择，工序档案标识仅供匹配派工使用。 */
    public record Step(@SerializeAsString Long id, @SerializeAsString Long operationId, String label) {}

    /** 选单时的制单版本及工序。 */
    public record Operations(Integer version, List<Step> steps) {}

    /** 复制预览仅带可匹配的实际标识，不复制关联展示值和动态内容。 */
    public record Assignment(@SerializeAsString Long stepId, @SerializeAsString Long employeeId,
                             @SerializeAsString Long equipmentId, boolean borrowed) {}

    /** 追加预览只含目标标识、原版本及去重后的新增关系，不传原有行的动态值。 */
    public record Preview(@SerializeAsString Long targetId, Integer targetVersion, List<Assignment> assignments) {}

    /** 只返回当前授权范围内可核对的历史方案和实际分配对象。 */
    public record Trace(@SerializeAsString Long id, String number, String mode, String label) {}

    /** 已审方案中可用于当前派工的精确来源。 */
    public record Choice(@SerializeAsString Long id, Integer version, @SerializeAsString Long lineId,
                         @SerializeAsString Long stepId, String label) {}

    /** 状态和归属为只读投影，草稿材料按列授权。 */
    @FieldResource(value = "workstationPlan", name = "工位方案", purpose = FieldResource.Purpose.OUTPUT)
    public static class View {
        /** 方案单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案单号", editable = false, order = 1)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 方案类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案类型", editable = false, order = 3)
        private Boolean mode;
        /** 生产制单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = false, order = 4)
        private Boolean mpsId;
        /** 生产班组。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产班组", editable = false, order = 5)
        private Boolean teamId;
        /** 设备组。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "设备组", editable = false, order = 6)
        private Boolean groupId;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
        private Boolean remark;
        /** 工位分配。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工位分配", editable = true, order = 8)
        private Boolean lines;
        /** 制单工序。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单工序", editable = true, order = 9)
        private Boolean stepId;
        /** 业务员工。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务员工", editable = true, order = 10)
        private Boolean employeeId;
        /** 机台。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "机台", editable = true, order = 11)
        private Boolean equipmentId;
        /** 本制单借调。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本制单借调", editable = true, order = 12)
        private Boolean borrowed;
        /** 工位编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工位编号", editable = true, order = 13)
        private Boolean stationNo;
        /** 分配说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分配说明", editable = true, order = 14)
        private Boolean lineRemark;
        /** 审核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 15)
        private Boolean approvedTime;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 16)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 17)
        private Boolean updateTime;
    }

    /** 新增填写与已有单据的修改分开授权。 */
    @FieldResource(value = "workstationPlanCreate", name = "工位方案·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 方案类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案类型", editable = true, order = 103)
        private Boolean mode;
        /** 生产制单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产制单", editable = true, order = 104)
        private Boolean mpsId;
        /** 生产班组。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生产班组", editable = true, order = 105)
        private Boolean teamId;
        /** 设备组。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "设备组", editable = true, order = 106)
        private Boolean groupId;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 107)
        private Boolean remark;
        /** 工位分配。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工位分配", editable = true, order = 108)
        private Boolean lines;
        /** 制单工序。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "制单工序", editable = true, order = 109)
        private Boolean stepId;
        /** 业务员工。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务员工", editable = true, order = 110)
        private Boolean employeeId;
        /** 机台。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "机台", editable = true, order = 111)
        private Boolean equipmentId;
        /** 本制单借调。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本制单借调", editable = true, order = 112)
        private Boolean borrowed;
        /** 工位编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工位编号", editable = true, order = 113)
        private Boolean stationNo;
        /** 分配说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分配说明", editable = true, order = 114)
        private Boolean lineRemark;
    }
}
