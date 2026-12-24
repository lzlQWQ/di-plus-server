package com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 银行账号导入按文本接收，保留历史编码及银行账号前导零。 */
@Data
public class BasicBankAccountImportDTO {

    /** 账户简称。 */
    @NotBlank
    @Size(max = 100)
    private String name;

    /** 开户银行。 */
    @NotBlank
    @Size(max = 160)
    private String bankName;

    /** 银行账号。 */
    @NotBlank
    @Size(max = 100)
    private String bankAccount;

    /** 账户户名。 */
    @Size(max = 160)
    private String accountOwner;

    /** 授信额度。 */
    @Size(max = 300)
    private String creditLimit;

    /** 凭证科目。 */
    @Size(max = 160)
    private String voucherSubjectName;

    /** 备注。 */
    @Size(max = 500)
    private String remark;

}
