package com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import java.util.List;
import lombok.Data;

/**
 * 工位方案主表安全导出。关联列只导出有权查看的单号或名称。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "workstationPlan", purpose = FieldResource.Purpose.EXPORT)
public class WorkstationPlanExcelVO {
    /** 方案单号。 */
    @ExcelProperty("方案单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
    private String number;
    /** 状态。 */
    @ExcelProperty("状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    private String status;
    /** 方案类型。 */
    @ExcelProperty("方案类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "mode")
    private String mode;
    /** 生产制单。 */
    @ExcelProperty("生产制单")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "mpsId")
    private String mpsNumber;
    /** 生产班组。 */
    @ExcelProperty("生产班组")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "teamId")
    private String teamName;
    /** 设备组。 */
    @ExcelProperty("设备组")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "groupId")
    private String groupName;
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

    /** 固定列与同一读取顺序的动态列。 */
    public record Sheet(List<WorkstationPlanExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 单张方案的分配明细，不使用主档的授权代替子列查看权。 */
    @Data
    @ExcelIgnoreUnannotated
    @FieldResource(value = "workstationPlan", purpose = FieldResource.Purpose.EXPORT)
    public static class Line {
        /** 方案单号。 */
        @ExcelProperty("方案单号")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
        private String number;
        /** 生产制单。 */
        @ExcelProperty("生产制单")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "mpsId")
        private String mpsNumber;
        /** 制单工序。 */
        @ExcelProperty("制单工序")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "stepId")
        private String operation;
        /** 员工。 */
        @ExcelProperty("员工")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "employeeId")
        private String employee;
        /** 机台。 */
        @ExcelProperty("机台")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "equipmentId")
        private String machine;
        /** 借调。 */
        @ExcelProperty("借调")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "borrowed")
        private String borrowed;
        /** 工位编号。 */
        @ExcelProperty("工位编号")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "stationNo")
        private String stationNo;
        /** 分配说明。 */
        @ExcelProperty("分配说明")
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lineRemark")
        private String lineRemark;
    }

    /** 明细中的扩展列严格按当前分配行原序写入。 */
    public record Details(List<Line> rows, List<ExcelUtil.DynamicColumn> columns) {}
}
