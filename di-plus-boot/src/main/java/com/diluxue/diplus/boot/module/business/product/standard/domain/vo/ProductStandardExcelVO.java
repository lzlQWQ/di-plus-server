package com.diluxue.diplus.boot.module.business.product.standard.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 执行标准档案导出，关联仅包含授权的可读名称。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "productStandard", purpose = FieldResource.Purpose.EXPORT)
public class ProductStandardExcelVO {

    /** 标准名称。 */
    @ExcelProperty("标准名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /** 执行标准。 */
    @ExcelProperty("执行标准")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "standard")
    private String standard;

    /** 安全类别。 */
    @ExcelProperty("安全类别")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "safe")
    private String safe;

    /** 停用状态。 */
    @ExcelProperty("停用状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "disabledFlag")
    private String disabledFlag;

}
