package com.diluxue.diplus.boot.module.business.srm.profile.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.Action;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Email;
import lombok.Data;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 新建申请，变更时仅提交有权修改的差异，原档字段在服务端按身份复核。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmProfileChange", purpose = FieldResource.Purpose.UPDATE)
public class ProfileAddDTO {
    /** 往来单位。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Positive
    @SerializeAsString
    private Long archiveId;
    /** 档案类型。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    private Integer archiveType;
    /** 主档版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer archiveVersion;
    /** 业务版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 编码。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 60)
    private String code;
    /** 名称。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 160)
    private String name;
    /** 简称。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 100)
    private String shortName;
    /** 邮箱。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Email
    @Size(max = 255)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String email;
    /** 联系人。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String contactName;
    /** 联系电话。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 64)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String contactPhone;
    /** 联系地址。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 500)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String address;
    /** 信用代码。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 64)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String creditCode;
    /** 微信。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String wechat;
    /** 备注。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 500)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 供货类型。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Size(max = 12)
    private String supplyType;
    /** 加工类型。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Size(max = 120)
    private String processType;
    /** 加工工艺。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Size(max = 500)
    private String processCraft;
    /** 开票能力。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Size(max = 8)
    private String invoiceAbility;
    /** 票种。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Size(max = 12)
    private String invoiceKind;
    /** 票面税率。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @DecimalMin("0")
    @DecimalMax("100")
    @Digits(integer = 3, fraction = 4)
    private BigDecimal invoiceRate;
    /** 实收税点。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @DecimalMin("0")
    @DecimalMax("100")
    @Digits(integer = 3, fraction = 4)
    private BigDecimal actualRate;
    /** 联系网址。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Size(max = 512)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String website;
    /** 营业执照。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long licenseFileId;
    /** 可开票确认截图。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long invoiceFileId;
    /** 开发说明。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Size(max = 1000)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String development;
    /** 来源流程。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Size(max = 120)
    private String sourceProcess;
    /** 外部标识。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Size(max = 120)
    private String externalId;
    /** 企业税号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Size(max = 64)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String enterpriseTaxNumber;
    /** 引入人。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Positive
    @SerializeAsString
    private Long introducerId;
    /** 默认维护人。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Positive
    @SerializeAsString
    private Long ownerId;
    /** 供货分类。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Size(max = 100)
    @SerializeElementsAsString
    private List<@NotNull @Positive Long> categoryIds;
    /** 调整分类时一并校验原有及已解除组合的版本，键为供货分类主键。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile", value = "categoryIds")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<@NotNull @Positive Long, @NotNull @PositiveOrZero Integer> categoryVersions;
    /** 主要分类。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfile")
    @Positive
    @SerializeAsString
    private Long primaryCategoryId;
    /** 申请类型。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfileChangeCreate")
    @NotNull
    private Action action;
    /** 原因。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfileChangeCreate")
    @NotBlank
    @Size(max = 1000)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String reason;
    /** 证明附件。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmProfileChangeCreate")
    @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long attachmentId;
    /** 申请动态字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
    /** 档案动态字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> profileExtensions;
}
