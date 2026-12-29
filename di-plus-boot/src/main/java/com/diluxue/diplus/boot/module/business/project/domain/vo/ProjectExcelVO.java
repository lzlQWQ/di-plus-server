package com.diluxue.diplus.boot.module.business.project.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import java.util.List;
import lombok.Data;

/** 通过 ExcelUtil 裁剪数据列及标题，导出不含人员主键或附件地址。 */
public final class ProjectExcelVO {
    private ProjectExcelVO() {}

    /** 固定列由 ExcelUtil 再验字段授权，动态列与同一查询快照中的行一一对应。 */
    public record Sheet(List<?> rows, List<DynamicColumn> columns) {}

    /** 设计师任务看板。 */
    @Data
    @ExcelIgnoreUnannotated
    @FieldResource(value="designTask",purpose=FieldResource.Purpose.EXPORT)
    public static class Design {
        /** 单号。 */
        @ExcelProperty("单号")
        @FieldProperty(kind=FieldProperty.Kind.MAP)
        private String number;
        /** 状态。 */
        @ExcelProperty("状态")
        @FieldProperty(kind=FieldProperty.Kind.MAP)
        private String status;
        /** 名称。 */
        @ExcelProperty("名称")
        @FieldProperty(kind=FieldProperty.Kind.MAP)
        private String name;
        /** 截止日期。 */
        @ExcelProperty("截止日期")
        @FieldProperty(kind=FieldProperty.Kind.MAP)
        private String dueDate;
        /** 备注。 */
        @ExcelProperty("备注")
        @FieldProperty(kind=FieldProperty.Kind.MAP)
        private String remark;
        /** 创建时间。 */
        @ExcelProperty("创建时间")
        @FieldProperty(kind=FieldProperty.Kind.MAP)
        private String createTime;
        /** 更新时间。 */
        @ExcelProperty("更新时间")
        @FieldProperty(kind=FieldProperty.Kind.MAP)
        private String updateTime;
    }

    /** 招投标项目看板。 */
    @Data
    @ExcelIgnoreUnannotated
    @FieldResource(value="bidProject",purpose=FieldResource.Purpose.EXPORT)
    public static class Bid {
        /** 单号。 */
        @ExcelProperty("单号")
        @FieldProperty(kind=FieldProperty.Kind.MAP)
        private String number;
        /** 状态。 */
        @ExcelProperty("状态")
        @FieldProperty(kind=FieldProperty.Kind.MAP)
        private String status;
        /** 名称。 */
        @ExcelProperty("名称")
        @FieldProperty(kind=FieldProperty.Kind.MAP)
        private String name;
        /** 截止日期。 */
        @ExcelProperty("截止日期")
        @FieldProperty(kind=FieldProperty.Kind.MAP)
        private String dueDate;
        /** 备注。 */
        @ExcelProperty("备注")
        @FieldProperty(kind=FieldProperty.Kind.MAP)
        private String remark;
        /** 创建时间。 */
        @ExcelProperty("创建时间")
        @FieldProperty(kind=FieldProperty.Kind.MAP)
        private String createTime;
        /** 更新时间。 */
        @ExcelProperty("更新时间")
        @FieldProperty(kind=FieldProperty.Kind.MAP)
        private String updateTime;
    }
}
