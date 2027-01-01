package com.diluxue.diplus.boot.module.business.annual.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import java.util.List;
import lombok.Data;

/**
 * 年度企划主表安全导出。关联列只导出有权查看的单号或名称。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "annualPlan", purpose = FieldResource.Purpose.EXPORT)
public class AnnualPlanExcelVO {
    /** 单号。 */
    @ExcelProperty("单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
    private String number;
    /** 状态。 */
    @ExcelProperty("状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    private String status;
    /** 企划名称。 */
    @ExcelProperty("企划名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;
    /** 年度。 */
    @ExcelProperty("年度")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "productYear")
    private String productYear;
    /** 季节。 */
    @ExcelProperty("季节")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "seasonId")
    private String seasonId;
    /** 品牌。 */
    @ExcelProperty("品牌")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "brand")
    private String brand;
    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;
    /** 审核时间。 */
    @ExcelProperty("审核时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "approvedTime")
    private String approvedTime;
    /** 创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createTime")
    private String createTime;
    /** 更新时间。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    private String updateTime;

    /** 主单固定列与扩展列按同一位置输出。 */
    public record Sheet(List<AnnualPlanExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 授权明细及行级扩展。 */
    @Data
    @ExcelIgnoreUnannotated
    @FieldResource(value = "annualPlan", purpose = FieldResource.Purpose.EXPORT)
    public static class Line {
        /** 单号。 */
        @ExcelProperty("单号")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
        private String number;
        /** 系列。 */
        @ExcelProperty("系列")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "seriesId")
        private String seriesId;
        /** 中类。 */
        @ExcelProperty("中类")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "middleId")
        private String middleId;
        /** 小类。 */
        @ExcelProperty("小类")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
        private String categoryId;
        /** 企划款数。 */
        @ExcelProperty("企划款数")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "quantity")
        private String quantity;
        /** 性别。 */
        @ExcelProperty("性别")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "genderId")
        private String genderId;
        /** 波段。 */
        @ExcelProperty("波段")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "waveId")
        private String waveId;
        /** 上市月份。 */
        @ExcelProperty("上市月份")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "listingMonth")
        private String listingMonth;
        /** 企划主题。 */
        @ExcelProperty("企划主题")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "theme")
        private String theme;
        /** 吊牌价。 */
        @ExcelProperty("吊牌价")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "tagPrice")
        private String tagPrice;
        /** 目标成本。 */
        @ExcelProperty("目标成本")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "targetCost")
        private String targetCost;
        /** 明细备注。 */
        @ExcelProperty("明细备注")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lineRemark")
        private String lineRemark;
        /** 已分配款数。 */
        @ExcelProperty("已分配款数")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "allocated")
        private String allocated;
        /** 待分配款数。 */
        @ExcelProperty("待分配款数")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remaining")
        private String remaining;
    }

    /** 明细主键保持与扩展列一致。 */
    public record Details(List<Line> rows, List<ExcelUtil.DynamicColumn> columns) {}
}
