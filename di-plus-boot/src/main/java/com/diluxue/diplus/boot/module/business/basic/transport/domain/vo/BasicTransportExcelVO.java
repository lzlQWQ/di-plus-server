package com.diluxue.diplus.boot.module.business.basic.transport.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 运输方式档案导出，关联仅包含授权的可读名称。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "basicTransport", purpose = FieldResource.Purpose.EXPORT)
public class BasicTransportExcelVO {

    /** 运输方式。 */
    @ExcelProperty("运输方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /** 到货天数。 */
    @ExcelProperty("到货天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "arrivalDays")
    private String arrivalDays;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;

    /** 停用状态。 */
    @ExcelProperty("停用状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "disabledFlag")
    private String disabledFlag;

}
