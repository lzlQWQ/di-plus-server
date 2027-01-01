package com.diluxue.diplus.boot.module.business.annual.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Map;

/**
 * 年度企划按真实权限逐字段投影。关联标签及人员标识只随目标字段和来源权限同时返回。
 * @author DiPlus
 * @since 2026/12/31
 */
public record AnnualPlanVO(@JsonValue Map<String, Object> fields) {

    /** 字段配置模型，实际结果按可见字段逐个投影。 */
    @FieldResource(value = "annualPlan", name = "年度企划", purpose = FieldResource.Purpose.OUTPUT)
    public static class View {
        /** 单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        /** 企划名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企划名称", editable = true, order = 3)
        private Boolean name;
        /** 年度。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "年度", editable = true, order = 4)
        private Boolean productYear;
        /** 季节。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "季节", editable = true, order = 5)
        private Boolean seasonId;
        /** 品牌。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌", editable = true, order = 6)
        private Boolean brand;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
        private Boolean remark;
        /** 企划额度。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企划额度", editable = true, order = 8)
        private Boolean lines;
        /** 系列。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "系列", editable = true, order = 9)
        private Boolean seriesId;
        /** 中类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "中类", editable = true, order = 10)
        private Boolean middleId;
        /** 小类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "小类", editable = true, order = 11)
        private Boolean categoryId;
        /** 企划款数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企划款数", editable = true, order = 12)
        private Boolean quantity;
        /** 性别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "性别", editable = true, order = 13)
        private Boolean genderId;
        /** 波段。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "波段", editable = true, order = 14)
        private Boolean waveId;
        /** 上市月份。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上市月份", editable = true, order = 15)
        private Boolean listingMonth;
        /** 企划主题。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企划主题", editable = true, order = 16)
        private Boolean theme;
        /** 吊牌价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "吊牌价", editable = true, order = 17)
        private Boolean tagPrice;
        /** 目标成本。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "目标成本", editable = true, order = 18)
        private Boolean targetCost;
        /** 明细备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 19)
        private Boolean lineRemark;
        /** 已分配款数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已分配款数", editable = false, order = 20)
        private Boolean allocated;
        /** 待分配款数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待分配款数", editable = false, order = 21)
        private Boolean remaining;
        /** 审核时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 22)
        private Boolean approvedTime;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 23)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 24)
        private Boolean updateTime;
    }

    /** 新增填写与后续编辑权限分离。 */
    @FieldResource(value = "annualPlanCreate", name = "年度企划·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 企划名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企划名称", editable = true, order = 103)
        private Boolean name;
        /** 年度。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "年度", editable = true, order = 104)
        private Boolean productYear;
        /** 季节。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "季节", editable = true, order = 105)
        private Boolean seasonId;
        /** 品牌。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "品牌", editable = true, order = 106)
        private Boolean brand;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 107)
        private Boolean remark;
        /** 企划额度。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企划额度", editable = true, order = 108)
        private Boolean lines;
        /** 系列。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "系列", editable = true, order = 109)
        private Boolean seriesId;
        /** 中类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "中类", editable = true, order = 110)
        private Boolean middleId;
        /** 小类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "小类", editable = true, order = 111)
        private Boolean categoryId;
        /** 企划款数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企划款数", editable = true, order = 112)
        private Boolean quantity;
        /** 性别。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "性别", editable = true, order = 113)
        private Boolean genderId;
        /** 波段。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "波段", editable = true, order = 114)
        private Boolean waveId;
        /** 上市月份。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上市月份", editable = true, order = 115)
        private Boolean listingMonth;
        /** 企划主题。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "企划主题", editable = true, order = 116)
        private Boolean theme;
        /** 吊牌价。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "吊牌价", editable = true, order = 117)
        private Boolean tagPrice;
        /** 目标成本。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "目标成本", editable = true, order = 118)
        private Boolean targetCost;
        /** 明细备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 119)
        private Boolean lineRemark;
    }
}
