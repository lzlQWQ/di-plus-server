package com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 档案导入按文本接收，保留历史编码及银行账号前导零。 */
@Data
public class BasicDeliveryAddressImportDTO {

    /** 地址编码。 */
    @Size(max = 48)
    private String code;

    /** 地址名称。 */
    @NotBlank
    @Size(max = 160)
    private String name;

    /** 简称。 */
    @Size(max = 80)
    private String shortName;

    /** 送货地址。 */
    @NotBlank
    @Size(max = 500)
    private String address;

    /** 联系人。 */
    @Size(max = 80)
    private String linkName;

    /** 联系电话。 */
    @Size(max = 64)
    private String linkTel;

    /** 传真。 */
    @Size(max = 64)
    private String fax;

    /** 邮编。 */
    @Size(max = 32)
    private String postalCode;

    /** 工厂送货地址。 */
    @Size(max = 300)
    private String factoryDeliveryAddress;

    /** 英文名称。 */
    @Size(max = 160)
    private String nameEn;

    /** 英文地址。 */
    @Size(max = 500)
    private String addressEn;

    /** 日文名称。 */
    @Size(max = 160)
    private String nameJa;

    /** 日文地址。 */
    @Size(max = 500)
    private String addressJa;

    /** 备注。 */
    @Size(max = 500)
    private String remark;

}
