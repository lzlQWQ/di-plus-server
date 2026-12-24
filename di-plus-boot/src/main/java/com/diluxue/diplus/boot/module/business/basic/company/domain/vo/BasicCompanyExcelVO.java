package com.diluxue.diplus.boot.module.business.basic.company.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 公司档案导出，关联仅包含授权的可读名称。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "basicCompany", purpose = FieldResource.Purpose.EXPORT)
public class BasicCompanyExcelVO {

    @ExcelProperty("公司编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private String code;

    @ExcelProperty("公司名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    @ExcelProperty("简称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "shortName")
    private String shortName;

    @ExcelProperty("停用状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "disabledFlag")
    private String disabledFlag;

    @ExcelProperty("联系人")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "linkName")
    private String linkName;

    @ExcelProperty("联系电话")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "linkTel")
    private String linkTel;

    @ExcelProperty("公司地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "companyAddress")
    private String companyAddress;

    @ExcelProperty("本位币")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "currencyId")
    private String currencyName;

    @ExcelProperty("委外结算币种")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "settleCurrencyId")
    private String settleCurrencyName;

    @ExcelProperty("多张凭证")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "multipleVouchers")
    private String multipleVouchers;

    @ExcelProperty("税号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "taxNo")
    private String taxNo;

    @ExcelProperty("开户银行")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bankName")
    private String bankName;

    @ExcelProperty("银行账号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bankAccount")
    private String bankAccount;

    @ExcelProperty("开户地址")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bankAddress")
    private String bankAddress;

    @ExcelProperty("英文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameEn")
    private String nameEn;

    @ExcelProperty("繁体中文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameTw")
    private String nameTw;

    @ExcelProperty("日文名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameJa")
    private String nameJa;

    @ExcelProperty("越南语名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "nameVi")
    private String nameVi;
}
