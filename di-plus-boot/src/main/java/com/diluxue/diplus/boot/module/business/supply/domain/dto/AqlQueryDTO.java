package com.diluxue.diplus.boot.module.business.supply.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

/** 查询辅料抽样档位，批量为检验覆盖量，非实抽量。 */
@Data
public class AqlQueryDTO {
    /** 整件批量。 */
    @NotNull @Positive @Digits(integer = 8, fraction = 10)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal quantity;
    /** 旧版抽样水平的 ASCII 编码。 */
    @NotBlank @Size(max = 3)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String samplingLevel;
    /** 接收质量限，保留配置中的小数位。 */
    @NotBlank @Size(max = 4)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String qualityLevel;
    /** 指定送检日。旧调用方未指定时按当天预览。 */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate bizDate;
}
