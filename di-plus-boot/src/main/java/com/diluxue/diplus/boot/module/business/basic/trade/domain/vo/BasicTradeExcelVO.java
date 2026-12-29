package com.diluxue.diplus.boot.module.business.basic.trade.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 港口与进出口费用导出，关联仅包含授权的可读名称。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "basicTrade", purpose = FieldResource.Purpose.EXPORT)
public class BasicTradeExcelVO {

    /** 项目名称。 */
    @ExcelProperty("项目名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /** 项目类别。 */
    @ExcelProperty("项目类别")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "tradeKind")
    private String tradeKind;

    /** 上级项目。 */
    @ExcelProperty("上级项目")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "parentId")
    private String parentName;

    /** 运输方式。 */
    @ExcelProperty("运输方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "transportId")
    private String transportName;

    /** 费用单价。 */
    @ExcelProperty("费用单价")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "price")
    private String price;

    /** 计价单位。 */
    @ExcelProperty("计价单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "unit")
    private String unit;

    /** 英文名称。 */
    @ExcelProperty("英文名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameEn")
    private String nameEn;

    /** 同级顺序。 */
    @ExcelProperty("同级顺序")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sortOrder")
    private String sortOrder;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;

    /** 停用状态。 */
    @ExcelProperty("停用状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "disabledFlag")
    private String disabledFlag;

}
