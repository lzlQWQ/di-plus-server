package com.diluxue.diplus.boot.module.business.attendance.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import lombok.Data;

/** 按员工和自然月计算出勤，时薪仅供试算。
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class AttendanceSummaryQueryDTO {
    /** 员工档案主键。 */
    @NotNull
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long employeeId;

    /** 统计自然月。 */
    @NotNull
    @Pattern(regexp = "[1-9][0-9]{3}-(0[1-9]|1[0-2])")
    private String month;

    /** 计时单价，按小时。 */
    @DecimalMin("0")
    @Digits(integer = 10, fraction = 2)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal hourlyRate;

    /** 加班计时单价，按小时。 */
    @DecimalMin("0")
    @Digits(integer = 10, fraction = 2)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal overtimeRate;
}
