package com.diluxue.diplus.boot.module.business.partner.accountchange.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 收款账户变更差异输入与专用动作。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "partnerAccountChange", purpose = FieldResource.Purpose.UPDATE)
public class PartnerAccountChangeUpdateDTO {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查主键")
    @Positive(message = "请检查主键")
    private Long id;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查版本号")
    @PositiveOrZero(message = "请检查版本号")
    private Integer version;

    /** 拟变更户名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查拟变更户名", groups = FieldAccess.Update.class)
    @Size(max = 160, message = "请检查拟变更户名", groups = FieldAccess.Update.class)
    private String payee;

    /** 拟变更账号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查拟变更账号", groups = FieldAccess.Update.class)
    @Size(max = 100, message = "请检查拟变更账号", groups = FieldAccess.Update.class)
    private String bankAccount;

    /** 变更凭据。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查变更凭据", groups = FieldAccess.Update.class)
    @Positive(message = "请检查变更凭据", groups = FieldAccess.Update.class)
    private Long imageId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "请检查备注", groups = FieldAccess.Update.class)
    private String remark;

    /** 动态字段增量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 仅接收原记录及其版本。 */
    @Data
    public static class Action {
        /** 主键。 */
        @SerializeAsString
        @NotNull(message = "请检查主键")
        @Positive(message = "请检查主键")
        private Long id;

        /** 版本号。 */
        @NotNull(message = "请检查版本号")
        @PositiveOrZero(message = "请检查版本号")
        private Integer version;
    }
}
