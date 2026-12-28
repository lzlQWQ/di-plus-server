package com.diluxue.diplus.boot.module.business.workday.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 月份查询和动作分别验证，日历不接受客户端传入周次、计算值或审计信息。
 * @author Codex
 * @since 2026/12/28
 */
public record WorkdayDTO(@NotBlank @Pattern(regexp = MONTH) String yearMonth,
                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @Size(max = 31) List<@NotNull LocalDate> days,
                         @Size(max = 20000) String extensionFilter) {
    /** MySQL DATE 支持的完整公历年月。 */
    public static final String MONTH = "[1-9][0-9]{3}-(0[1-9]|1[0-2])";

    /** 工作周按 ISO 星期编号，周一为 1。 */
    public record Generate(@NotBlank @Pattern(regexp = MONTH) String yearMonth,
                           @NotNull @Size(min = 1, max = 7) List<@NotNull @Min(1) @Max(7) Integer> weekdays,
                           @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> extensions) {}

    /** 同一批最多处理一个月，所有日期采用同一事务。 */
    public record Update(@NotNull @Size(min = 1, max = 31) List<@NotNull @Valid Patch> days) {}

    /** 日期不可修改；清空备注传空串，缺省保留。 */
    public record Patch(@NotNull @Positive @SerializeAsString Long id, @NotNull @Min(0) Integer version,
                        @AuditField(policy = AuditFieldPolicy.IGNORE)
                        @Pattern(regexp = "WORK|REST|EXTRA|HOLIDAY") String kind,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 100) String remark,
                        @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String, List<String>> extensions) {}

    /** 从指定起算日开始，正向试算可工作日期。 */
    public record Estimate(@NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                           @NotNull @Min(1) @Max(365) Integer days) {}
}
