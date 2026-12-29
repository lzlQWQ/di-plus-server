package com.diluxue.diplus.boot.module.business.basic.freight.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 运价导入按文本接收，保留供应商编码前导零。 */
@Data
public class BasicFreightImportDTO {

    /** 运价名称。 */
    @NotBlank
    @Size(max = 100)
    private String name;

    /** 供应商。 */
    @NotBlank
    @Size(max = 100)
    private String supplierId;

    /** 运输方式。 */
    @NotBlank
    @Size(max = 100)
    private String transportId;

    /** 出发地。 */
    @NotBlank
    @Size(max = 100)
    private String depart;

    /** 目的地。 */
    @NotBlank
    @Size(max = 100)
    private String destination;

    /** 生效日期。 */
    @NotBlank
    @Size(max = 100)
    private String beginDate;

    /** 截止日期。 */
    @NotBlank
    @Size(max = 100)
    private String endDate;

    /** 起始数量。 */
    @NotBlank
    @Size(max = 100)
    private String minQty;

    /** 截止数量。 */
    @NotBlank
    @Size(max = 100)
    private String maxQty;

    /** 计价单位。 */
    @NotBlank
    @Size(max = 20)
    private String unit;

    /** 单价。 */
    @NotBlank
    @Size(max = 100)
    private String price;

    /** 运输天数。 */
    @Size(max = 100)
    private String arrivalDays;

    /** 备注。 */
    @Size(max = 500)
    private String remark;

    /** 按编码和名称完整匹配当前有效的币种。 */
    @Size(max = 300)
    private String currencyId;

}
