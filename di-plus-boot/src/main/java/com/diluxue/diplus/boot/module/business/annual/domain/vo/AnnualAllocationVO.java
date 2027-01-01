package com.diluxue.diplus.boot.module.business.annual.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Map;

/**
 * 企划分配按真实权限逐字段投影。关联标签及人员标识只随目标字段和来源权限同时返回。
 * @author DiPlus
 * @since 2026/12/31
 */
public record AnnualAllocationVO(@JsonValue Map<String, Object> fields) {

    /** 字段配置模型，实际结果按可见字段逐个投影。 */
    @FieldResource(value = "annualAllocation", name = "企划分配", purpose = FieldResource.Purpose.OUTPUT)
    public static class View {
        /** 单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 年度企划。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "年度企划", editable = false, order = 3)
        private Boolean planId;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 4)
        private Boolean remark;
        /** 设计师分配。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "设计师分配", editable = true, order = 5)
        private Boolean lines;
        /** 企划额度行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企划额度行", editable = true, order = 6)
        private Boolean quotaId;
        /** 设计师。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "设计师", editable = true, order = 7)
        private Boolean designerId;
        /** 企划款名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企划款名", editable = true, order = 8)
        private Boolean itemName;
        /** 项目名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目名称", editable = true, order = 9)
        private Boolean projectName;
        /** 明细备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 10)
        private Boolean lineRemark;
        /** 生成款号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生成款号", editable = false, order = 11)
        private Boolean styleId;
        /** 审核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 12)
        private Boolean approvedTime;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 13)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 14)
        private Boolean updateTime;
    }

    /** 新增填写与后续编辑权限分离。 */
    @FieldResource(value = "annualAllocationCreate", name = "企划分配·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 年度企划。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "年度企划", editable = true, order = 103)
        private Boolean planId;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 104)
        private Boolean remark;
        /** 设计师分配。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "设计师分配", editable = true, order = 105)
        private Boolean lines;
        /** 企划额度行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企划额度行", editable = true, order = 106)
        private Boolean quotaId;
        /** 设计师。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "设计师", editable = true, order = 107)
        private Boolean designerId;
        /** 企划款名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企划款名", editable = true, order = 108)
        private Boolean itemName;
        /** 项目名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目名称", editable = true, order = 109)
        private Boolean projectName;
        /** 明细备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 110)
        private Boolean lineRemark;
    }
}
