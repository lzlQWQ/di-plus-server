package com.diluxue.diplus.boot.module.business.basic.transport.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 档案导入按文本接收，保留历史编码及银行账号前导零。 */
@Data
public class BasicTransportImportDTO {

    /** 运输方式。 */
    @NotBlank
    @Size(max = 100)
    private String name;

    /** 到货天数。 */
    @Size(max = 300)
    private String arrivalDays;

    /** 备注。 */
    @Size(max = 500)
    private String remark;

}
