package com.diluxue.diplus.boot.module.business.basic.contract.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;

/** 往来框架协议新增输入。 */
@Data
@FieldResource(value = "basicAgreementCreate", purpose = FieldResource.Purpose.CREATE)
public class BasicAgreementAddDTO {
    /** 协议名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "请填写协议名称")
    @Size(max = 160)
    private String name;

    /** 合同主体。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请填写合同主体")
    @Positive
    @SerializeAsString
    private Long partyId;

    /** 供应商。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive
    @SerializeAsString
    private Long supplierId;

    /** 加工厂。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive
    @SerializeAsString
    private Long factoryId;

    /** 生效日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请填写生效日期")
    private LocalDate beginDate;

    /** 截止日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull(message = "请填写截止日期")
    private LocalDate endDate;

    /** 协议条款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "请填写协议条款")
    @Size(max = 4000)
    private String terms;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500)
    private String remark;

    /** 与主档同一事务校验动态列。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
}
