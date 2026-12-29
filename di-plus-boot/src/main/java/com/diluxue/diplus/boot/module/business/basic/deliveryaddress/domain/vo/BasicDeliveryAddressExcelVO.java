package com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 送货地址档案导出，关联仅包含授权的可读名称。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "basicDeliveryAddress", purpose = FieldResource.Purpose.EXPORT)
public class BasicDeliveryAddressExcelVO {

    /** 地址编码。 */
    @ExcelProperty("地址编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private String code;

    /** 地址名称。 */
    @ExcelProperty("地址名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /** 简称。 */
    @ExcelProperty("简称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "shortName")
    private String shortName;

    /** 送货地址。 */
    @ExcelProperty("送货地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "address")
    private String address;

    /** 联系人。 */
    @ExcelProperty("联系人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "linkName")
    private String linkName;

    /** 联系电话。 */
    @ExcelProperty("联系电话")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "linkTel")
    private String linkTel;

    /** 传真。 */
    @ExcelProperty("传真")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "fax")
    private String fax;

    /** 邮编。 */
    @ExcelProperty("邮编")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "postalCode")
    private String postalCode;

    /** 工厂送货地址。 */
    @ExcelProperty("工厂送货地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "factoryDeliveryAddress")
    private String factoryDeliveryAddress;

    /** 英文名称。 */
    @ExcelProperty("英文名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameEn")
    private String nameEn;

    /** 英文地址。 */
    @ExcelProperty("英文地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "addressEn")
    private String addressEn;

    /** 日文名称。 */
    @ExcelProperty("日文名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameJa")
    private String nameJa;

    /** 日文地址。 */
    @ExcelProperty("日文地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "addressJa")
    private String addressJa;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;

    /** 默认送货地址。 */
    @ExcelProperty("默认送货地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "defaultFlag")
    private String defaultFlag;

    /** 停用状态。 */
    @ExcelProperty("停用状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "disabledFlag")
    private String disabledFlag;

}
