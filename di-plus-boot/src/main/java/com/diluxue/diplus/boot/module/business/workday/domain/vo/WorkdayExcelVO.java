package com.diluxue.diplus.boot.module.business.workday.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 按工作日历原字段裁剪导出表头与内容。人员仅导出姓名。
 * @author Codex
 * @since 2026/12/28
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "workday", purpose = FieldResource.Purpose.EXPORT)
public class WorkdayExcelVO {
    /** 日期。 */
    @ExcelProperty("日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "day")
    private LocalDate day;
    /** ISO 周年。 */
    @ExcelProperty("ISO 周年")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "weekYear")
    private Integer weekYear;
    /** ISO 周次。 */
    @ExcelProperty("ISO 周次")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "weekNo")
    private Integer weekNo;
    /** 月内周次。 */
    @ExcelProperty("月内周次")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "monthWeek")
    private Integer monthWeek;
    /** 本周月内开始。 */
    @ExcelProperty("本周月内开始")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "beginDate")
    private LocalDate beginDate;
    /** 本周月内结束。 */
    @ExcelProperty("本周月内结束")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "endDate")
    private LocalDate endDate;
    /** 日期性质。 */
    @ExcelProperty("日期性质")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "kind")
    private String kind;
    /** 日期说明。 */
    @ExcelProperty("日期说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;
    /** 创建人。 */
    @ExcelProperty("创建人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 创建时间。 */
    @ExcelProperty("创建时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createTime")
    private LocalDateTime createTime;
    /** 更新人。 */
    @ExcelProperty("更新人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;
    /** 更新时间。 */
    @ExcelProperty("更新时间")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateTime")
    private LocalDateTime updateTime;
}
