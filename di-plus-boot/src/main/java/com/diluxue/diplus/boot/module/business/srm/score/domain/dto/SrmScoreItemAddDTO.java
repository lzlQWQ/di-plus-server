package com.diluxue.diplus.boot.module.business.srm.score.domain.dto;

import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreIndex;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 评分送审输入，项目标准由服务端确定。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmScoreCreate", purpose = FieldResource.Purpose.CREATE)
public class SrmScoreItemAddDTO implements DetailColumn {
    /** 项目编码，见 {@link SrmScoreIndex}。 */
    @NotBlank @Size(max = 32)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String code;

    /** 分值。 */
    @Digits(integer = 2, fraction = 1) @DecimalMin("0") @DecimalMax("10")
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal score;

    /** 变更说明。 */
    @Size(max = 500)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String reason;

    /** 明细扩展。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> rowExtensions;
}
