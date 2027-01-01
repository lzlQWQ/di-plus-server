package com.diluxue.diplus.boot.module.business.cost.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 采集与解结仅提交制单位置和并发条件，不接受客户端金额及来源集合。
 * @author DiPlus
 * @since 2027/01/01
 */
@Data
public class MpsCostClosureDTO {
    /** 生产制单。 */
    @NotNull @Positive @SerializeAsString
    private Long id;
    /** 生产制单版本。 */
    @NotNull @PositiveOrZero
    private Integer version;
    /** 已确认核算修订。 */
    @NotNull @Positive
    private Integer revision;
    /** 该修订最新归集序号，尚未采集时为零。 */
    @NotNull @PositiveOrZero
    private Integer seq;
    /** 预览返回的归集依据标记。 */
    @NotBlank @Pattern(regexp = "[a-f0-9]{64}")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String fingerprint;

    /** 仅核算结案接受说明，沿用原查询的归集版本。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @FieldResource(value = "mpsCostClosure", purpose = FieldResource.Purpose.UPDATE,
            plain = {"id", "version", "revision", "seq", "fingerprint"})
    public static class Close extends MpsCostClosureDTO {
        /** 必填说明在服务内复核写权限，不进入审计明文。 */
        @NotBlank @Size(max = 300)
        @FieldProperty("reason")
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String reason;
    }
}
