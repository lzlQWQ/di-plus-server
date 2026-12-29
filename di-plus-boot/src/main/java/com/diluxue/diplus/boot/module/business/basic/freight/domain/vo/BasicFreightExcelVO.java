package com.diluxue.diplus.boot.module.business.basic.freight.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 分段运价导出，关联仅包含授权的可读名称。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "basicFreight", purpose = FieldResource.Purpose.EXPORT)
public class BasicFreightExcelVO {

    /** 运价名称。 */
    @ExcelProperty("运价名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /** 供应商。 */
    @ExcelProperty("供应商")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplierId")
    private String supplierName;

    /** 运输方式。 */
    @ExcelProperty("运输方式")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "transportId")
    private String transportName;

    /** 出发地。 */
    @ExcelProperty("出发地")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "depart")
    private String depart;

    /** 目的地。 */
    @ExcelProperty("目的地")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "destination")
    private String destination;

    /** 生效日期。 */
    @ExcelProperty("生效日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "beginDate")
    private String beginDate;

    /** 截止日期。 */
    @ExcelProperty("截止日期")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "endDate")
    private String endDate;

    /** 起始数量。 */
    @ExcelProperty("起始数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "minQty")
    private String minQty;

    /** 截止数量。 */
    @ExcelProperty("截止数量")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "maxQty")
    private String maxQty;

    /** 计价单位。 */
    @ExcelProperty("计价单位")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "unit")
    private String unit;

    /** 单价。 */
    @ExcelProperty("单价")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "price")
    private String price;

    /** 历史未标币种的单价保留空白币种。 */
    @ExcelProperty("报价币种")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    private String currencyName;

    /** 运输天数。 */
    @ExcelProperty("运输天数")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "arrivalDays")
    private String arrivalDays;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;

    /** 已审核。 */
    @ExcelProperty("已审核")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "approvedFlag")
    private String approvedFlag;

    /** 停用状态。 */
    @ExcelProperty("停用状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "disabledFlag")
    private String disabledFlag;

}
