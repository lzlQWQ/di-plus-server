package com.diluxue.diplus.boot.module.business.cost.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.*;
import lombok.Data;

/**
 * 成本动作只接受版本与指纹，不接收客户端计算值。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
public class MpsCostUpdateDTO {
    /** 生产制单。 */
    @NotNull @Positive @SerializeAsString
    private Long id;
    /** 制单主记录版本。 */
    @NotNull @PositiveOrZero
    private Integer version;
    /** 乐观并发成本修订号。 */
    @NotNull @PositiveOrZero
    private Integer revision;
    /** 试算内容指纹，确认时额外核验。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Pattern(regexp = "[a-f0-9]{64}")
    private String fingerprint;
}
