package com.diluxue.diplus.boot.module.business.annual.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import java.util.List;
import lombok.Data;

/**
 * 企划分配主表安全导出。关联列只导出有权查看的单号或名称。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "annualAllocation", purpose = FieldResource.Purpose.EXPORT)
public class AnnualAllocationExcelVO {
    /** 单号。 */
    @ExcelProperty("单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
    private String number;
    /** 状态。 */
    @ExcelProperty("状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    private String status;
    /** 年度企划。 */
    @ExcelProperty("年度企划")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "planId")
    private String planId;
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
    public record Sheet(List<AnnualAllocationExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 授权明细及行级扩展。 */
    @Data
    @ExcelIgnoreUnannotated
    @FieldResource(value = "annualAllocation", purpose = FieldResource.Purpose.EXPORT)
    public static class Line {
        /** 单号。 */
        @ExcelProperty("单号")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
        private String number;
        /** 企划额度行。 */
        @ExcelProperty("企划额度行")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "quotaId")
        private String quotaId;
        /** 设计师。 */
        @ExcelProperty("设计师")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "designerId")
        private String designerId;
        /** 企划款名。 */
        @ExcelProperty("企划款名")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemName")
        private String itemName;
        /** 项目名称。 */
        @ExcelProperty("项目名称")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "projectName")
        private String projectName;
        /** 明细备注。 */
        @ExcelProperty("明细备注")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lineRemark")
        private String lineRemark;
        /** 生成款号。 */
        @ExcelProperty("生成款号")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "styleId")
        private String styleId;
    }

    /** 明细主键保持与扩展列一致。 */
    public record Details(List<Line> rows, List<ExcelUtil.DynamicColumn> columns) {}
}
