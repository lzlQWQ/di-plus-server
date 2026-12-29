package com.diluxue.diplus.boot.module.business.srm.rules.domain.vo;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.math.BigDecimal;

/**
 * 双中心判级结果。
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class SrmGradeVO {
    /** 开发得分。 */
    @Schema(description = "开发得分")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal devScore;

    /** 供应链得分。 */
    @Schema(description = "供应链得分")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal supplyScore;

    /** 综合得分。 */
    @Schema(description = "综合得分")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal totalScore;

    /** 开发已评百分比。 */
    @Schema(description = "开发已评百分比")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal devCoverage;

    /** 供应链已评百分比。 */
    @Schema(description = "供应链已评百分比")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal supplyCoverage;

    /** 自动等级。 */
    @Schema(description = "自动等级")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String autoGrade;

    /** 生效等级。 */
    @Schema(description = "生效等级")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String effectiveGrade;

    /** 等级来源。 */
    @Schema(description = "等级来源")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String source;

    /** 判定依据。 */
    @Schema(description = "判定依据")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String reason;
}
