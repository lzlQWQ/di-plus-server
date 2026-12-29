package com.diluxue.diplus.boot.module.business.quality.physical.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 每个检测项目一行，未转待测时仅导出单头。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "qualityPhysical", purpose = FieldResource.Purpose.EXPORT)
public class PhysicalExcelVO {
    /** 单号。 */
    @ExcelProperty("单号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
    private String number;
    /** 来源类型。 */
    @ExcelProperty("来源类型")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sourceType")
    private String sourceType;
    /** 送检来源。 */
    @ExcelProperty("送检来源")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sourceId")
    private String sourceNumber;
    /** 状态。 */
    @ExcelProperty("状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "status")
    private String status;
    /** 送检说明。 */
    @ExcelProperty("送检说明")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;
    /** 项目。 */
    @ExcelProperty("项目")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "testName")
    private String testName;
    /** 下限。 */
    @ExcelProperty("下限")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lowerLimit")
    private String lowerLimit;
    /** 上限。 */
    @ExcelProperty("上限")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "upperLimit")
    private String upperLimit;
    /** 实测。 */
    @ExcelProperty("实测")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "measured")
    private String measured;
    /** 判定。 */
    @ExcelProperty("判定")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "passed")
    private String passed;
}
