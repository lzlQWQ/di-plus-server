package com.diluxue.diplus.boot.module.business.basic.purpose.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 结算用途差异输入与专用动作。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "basicPurpose", purpose = FieldResource.Purpose.UPDATE)
public class BasicPurposeUpdateDTO {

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

    /** 编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 64, message = "请检查编码", groups = FieldAccess.Update.class)
    private String code;

    /** 名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查名称", groups = FieldAccess.Update.class)
    @Size(max = 120, message = "请检查名称", groups = FieldAccess.Update.class)
    private String name;

    /** 用途类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查用途类型", groups = FieldAccess.Update.class)
    @PositiveOrZero(message = "请检查用途类型", groups = FieldAccess.Update.class)
    @Min(value = 1, message = "请检查用途类型", groups = FieldAccess.Update.class)
    @Max(value = 2, message = "请检查用途类型", groups = FieldAccess.Update.class)
    private Integer purposeType;

    /** 业务类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 100, message = "请检查业务类型", groups = FieldAccess.Update.class)
    private String businessType;

    /** 含本期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查含本期", groups = FieldAccess.Update.class)
    private Boolean includeCurrent;

    /** 启用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查启用", groups = FieldAccess.Update.class)
    private Boolean enabled;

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
