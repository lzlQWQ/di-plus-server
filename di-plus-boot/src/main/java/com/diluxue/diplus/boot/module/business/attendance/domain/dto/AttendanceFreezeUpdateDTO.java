package com.diluxue.diplus.boot.module.business.attendance.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * 员工日月冻结动作，禁止从外部修改汇总值。
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class AttendanceFreezeUpdateDTO {
    /** 来源业务员工主键，操作前复核员工范围。 */
    @NotNull
    @Positive
    @SerializeAsString
    @Schema(description = "业务员工主键")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long employeeId;

    /** 来源日或月的 ISO 期间。 */
    @NotNull
    @Pattern(regexp = "[1-9][0-9]{3}-(0[1-9]|1[0-2])(-(0[1-9]|[12][0-9]|3[01]))?")
    @Schema(description = "考勤期间，按汇总返回的年-月或年-月-日")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String period;

    /** 原冻结行版本，未操作时为零。 */
    @NotNull
    @PositiveOrZero
    @Schema(description = "冻结状态版本")
    private Integer version;

    /** 核对筛选后已审来源是否变化。 */
    @NotNull
    @Pattern(regexp = "[0-9a-f]{64}")
    @Schema(description = "日月考勤查询返回的来源校验值")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String revision;
}
