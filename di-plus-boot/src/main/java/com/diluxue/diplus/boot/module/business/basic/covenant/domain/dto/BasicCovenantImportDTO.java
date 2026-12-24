package com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 合同条款导入按文本接收，原样返回待修正内容。 */
@Data
public class BasicCovenantImportDTO {

    /** 条款名称。 */
    @NotBlank
    @Size(max = 160)
    private String name;

    /** 适用单据。 */
    @NotBlank
    @Size(max = 40)
    private String covenantType;

    /** 付款方式。 */
    @Size(max = 80)
    private String payType;

    /** 默认条款。 */
    @Size(max = 300)
    private String defaultFlag;

    /** 条款正文。 */
    @NotBlank
    @Size(max = 8000)
    private String covenant;

    /** 繁体正文。 */
    @Size(max = 8000)
    private String covenantTw;

    /** 英文正文。 */
    @Size(max = 8000)
    private String covenantEn;

}
