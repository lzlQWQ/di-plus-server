package com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 档案导入按文本接收，保留历史编码及银行账号前导零。 */
@Data
public class BasicDeliveryCompanyImportDTO {

    /** 公司编码。 */
    @Size(max = 48)
    private String code;

    /** 公司名称。 */
    @NotBlank
    @Size(max = 160)
    private String name;

    /** 公司分类。 */
    @Size(max = 300)
    private String categoryId;

    /** 简称。 */
    @Size(max = 80)
    private String shortName;

    /** 联系人。 */
    @Size(max = 80)
    private String linkName;

    /** 联系电话。 */
    @Size(max = 64)
    private String linkTel;

    /** 公司地址。 */
    @Size(max = 500)
    private String address;

    /** 英文名称。 */
    @Size(max = 160)
    private String nameEn;

    /** 英文地址。 */
    @Size(max = 500)
    private String addressEn;

    /** 商业识别号（BIM）。 */
    @Size(max = 80)
    private String bim;

    /** 税号（TIN）。 */
    @Size(max = 80)
    private String tin;

    /** 备注。 */
    @Size(max = 500)
    private String remark;

}
