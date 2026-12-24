package com.diluxue.diplus.boot.module.business.basic.company.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 公司导入按文本接收，保留历史编码及银行账号前导零。 */
@Data
public class BasicCompanyImportDTO {

    @Size(max = 48)
    private String code;

    @NotBlank
    @Size(max = 160)
    private String name;

    @Size(max = 80)
    private String shortName;

    @Size(max = 60)
    private String linkName;

    @Size(max = 48)
    private String linkTel;

    @Size(max = 320)
    private String companyAddress;

    @Size(max = 160)
    private String currency;

    @Size(max = 160)
    private String settleCurrency;

    @Size(max = 160)
    private String multipleVouchers;

    @Size(max = 64)
    private String taxNo;

    @Size(max = 120)
    private String bankName;

    @Size(max = 80)
    private String bankAccount;

    @Size(max = 320)
    private String bankAddress;

    @Size(max = 120)
    private String nameEn;

    @Size(max = 120)
    private String nameTw;

    @Size(max = 120)
    private String nameJa;

    @Size(max = 120)
    private String nameVi;
}
