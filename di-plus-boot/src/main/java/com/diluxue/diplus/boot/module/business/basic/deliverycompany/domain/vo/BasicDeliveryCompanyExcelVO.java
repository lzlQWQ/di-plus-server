package com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 送货公司档案导出，关联仅包含授权的可读名称。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "basicDeliveryCompany", purpose = FieldResource.Purpose.EXPORT)
public class BasicDeliveryCompanyExcelVO {

    /** 公司编码。 */
    @ExcelProperty("公司编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private String code;

    /** 公司名称。 */
    @ExcelProperty("公司名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /** 公司分类。 */
    @ExcelProperty("公司分类")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "categoryId")
    private String categoryName;

    /** 简称。 */
    @ExcelProperty("简称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "shortName")
    private String shortName;

    /** 联系人。 */
    @ExcelProperty("联系人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "linkName")
    private String linkName;

    /** 联系电话。 */
    @ExcelProperty("联系电话")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "linkTel")
    private String linkTel;

    /** 公司地址。 */
    @ExcelProperty("公司地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "address")
    private String address;

    /** 英文名称。 */
    @ExcelProperty("英文名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameEn")
    private String nameEn;

    /** 英文地址。 */
    @ExcelProperty("英文地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "addressEn")
    private String addressEn;

    /** 商业识别号（BIM）。 */
    @ExcelProperty("商业识别号（BIM）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bim")
    private String bim;

    /** 税号（TIN）。 */
    @ExcelProperty("税号（TIN）")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "tin")
    private String tin;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;

    /** 停用状态。 */
    @ExcelProperty("停用状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "disabledFlag")
    private String disabledFlag;

}
