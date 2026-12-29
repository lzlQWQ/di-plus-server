package com.diluxue.diplus.boot.module.business.basic.contract.domain.dto;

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
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 往来框架协议编辑输入。 */
@Data
@FieldResource(value = "basicAgreement", purpose = FieldResource.Purpose.UPDATE)
public class BasicAgreementUpdateDTO {
    /** 主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请填写主键")
    @Positive
    @SerializeAsString
    private Long id;

    /** 版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请填写版本")
    @PositiveOrZero
    private Integer version;

    /** 协议名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请填写协议名称", groups = FieldAccess.Update.class)
    @Size(max = 160, groups = FieldAccess.Update.class)
    private String name;

    /** 合同主体。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请填写合同主体", groups = FieldAccess.Update.class)
    @Positive(groups = FieldAccess.Update.class)
    @SerializeAsString
    private Long partyId;

    /** 供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class)
    @SerializeAsString
    private Long supplierId;

    /** 加工厂。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(groups = FieldAccess.Update.class)
    @SerializeAsString
    private Long factoryId;

    /** 生效日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请填写生效日期", groups = FieldAccess.Update.class)
    private LocalDate beginDate;

    /** 截止日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请填写截止日期", groups = FieldAccess.Update.class)
    private LocalDate endDate;

    /** 协议条款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请填写协议条款", groups = FieldAccess.Update.class)
    @Size(max = 4000, groups = FieldAccess.Update.class)
    private String terms;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;

    /** 与主档同一事务校验动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 仅接受定位版本及本动作允许写入的内容。 */
    @Data
    public static class Action {
        /** 目标。 */
        @NotNull @Positive @SerializeAsString private Long id;
        /** 期望版本。 */
        @NotNull @PositiveOrZero private Integer version;
    }
}
