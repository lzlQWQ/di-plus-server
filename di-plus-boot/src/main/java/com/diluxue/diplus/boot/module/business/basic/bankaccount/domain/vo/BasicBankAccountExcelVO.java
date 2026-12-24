package com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/** 银行账号档案导出，关联仅包含授权的可读名称。 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "basicBankAccount", purpose = FieldResource.Purpose.EXPORT)
public class BasicBankAccountExcelVO {

    /** 账户简称。 */
    @ExcelProperty("账户简称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "name")
    private String name;

    /** 开户银行。 */
    @ExcelProperty("开户银行")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bankName")
    private String bankName;

    /** 银行账号。 */
    @ExcelProperty("银行账号")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bankAccount")
    private String bankAccount;

    /** 账户户名。 */
    @ExcelProperty("账户户名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "accountOwner")
    private String accountOwner;

    /** 授信额度。 */
    @ExcelProperty("授信额度")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "creditLimit")
    private String creditLimit;

    /** 凭证科目。 */
    @ExcelProperty("凭证科目")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "voucherSubjectName")
    private String voucherSubjectName;

    /** 备注。 */
    @ExcelProperty("备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "remark")
    private String remark;

    /** 停用状态。 */
    @ExcelProperty("停用状态")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "disabledFlag")
    private String disabledFlag;

}
