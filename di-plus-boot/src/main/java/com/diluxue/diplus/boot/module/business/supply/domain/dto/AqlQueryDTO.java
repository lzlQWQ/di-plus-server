package com.diluxue.diplus.boot.module.business.supply.domain.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Data;

/** 查询辅料抽样档位，批量为检验覆盖量，非实抽量。 */
@Data
public class AqlQueryDTO {
    /** 整件批量。 */
    @NotNull @Positive @Digits(integer = 8, fraction = 10)
    private BigDecimal quantity;
    /** 旧版抽样水平的 ASCII 编码。 */
    @NotBlank @Size(max = 3)
    private String samplingLevel;
    /** 接收质量限，保留配置中的小数位。 */
    @NotBlank @Size(max = 4)
    private String qualityLevel;
}
