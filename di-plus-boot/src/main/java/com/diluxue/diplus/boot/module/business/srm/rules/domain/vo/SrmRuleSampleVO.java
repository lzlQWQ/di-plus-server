package com.diluxue.diplus.boot.module.business.srm.rules.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 受影响组合抽样。
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class SrmRuleSampleVO {
    /** 组合标识。 */
    @Schema(description = "组合标识")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long relationId;

    /** 原等级。 */
    @Schema(description = "原等级")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String oldGrade;

    /** 新等级。 */
    @Schema(description = "新等级")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String newGrade;

    /** 判级依据。 */
    @Schema(description = "判级依据")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String reason;
}
