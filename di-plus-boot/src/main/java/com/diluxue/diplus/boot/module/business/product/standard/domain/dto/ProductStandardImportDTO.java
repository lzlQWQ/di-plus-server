package com.diluxue.diplus.boot.module.business.product.standard.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 执行标准导入按文本接收，原样返回待修正内容。 */
@Data
public class ProductStandardImportDTO {

    /** 标准名称。 */
    @NotBlank
    @Size(max = 160)
    private String name;

    /** 执行标准。 */
    @NotBlank
    @Size(max = 300)
    private String standard;

    /** 安全类别。 */
    @NotBlank
    @Size(max = 160)
    private String safe;

}
