package com.diluxue.diplus.boot.module.business.partner.account.domain.vo;

import java.math.BigDecimal;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.account.constant.PartnerAccountEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 往来单位收款账户展示视图对象，统一定义 {@code partnerAccount} 字段权限目录。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerAccount", name = "收款账户", purpose = FieldResource.Purpose.OUTPUT)
public class PartnerAccountVO implements UserService.AuditRow {

    /** 收款账户主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 所属往来单位档案 ID。 */
    @Schema(description = "所属档案 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long archiveId;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 收款方名称（户名）。 */
    @Schema(description = "收款方名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收款方名称", editable = true, order = 1)
    private String payee;

    /** 所选银行目录 ID，与开户银行共用 {@code bankName} 字段权限。 */
    @Schema(description = "所选银行目录 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "bankName")
    private Long bankId;

    /** 开户银行名称。 */
    @Schema(description = "开户银行")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开户银行", editable = true, order = 2)
    private String bankName;

    /** 银行代码，按文本保留前导零。 */
    @Schema(description = "银行代码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行代码", editable = true, order = 3)
    private String bankCode;

    /** 开户行行号，按文本保留前导零。 */
    @Schema(description = "开户行行号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开户行行号", editable = true, order = 4)
    private String bankNumber;

    /** 银行账号。 */
    @Schema(description = "银行账号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行账号", editable = true, order = 5)
    private String bankAccount;

    /**
     * 账户性质，1 表示私账，2 表示公账。
     *
     * @see PartnerAccountEnum
     */
    @Schema(description = "账户性质：1私账、2公账")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账户性质", editable = true, order = 6)
    private Integer accountType;

    /**
     * 账户状态，0 表示停用，1 表示启用。
     *
     * @see PartnerAccountEnum#STATUS_DISABLED
     * @see PartnerAccountEnum#STATUS_ENABLED
     */
    @Schema(description = "账户状态：0停用、1启用")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账户状态", editable = true, order = 7)
    private Integer status;

    /** 纳税人识别号。 */
    @Schema(description = "纳税人识别号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "纳税人识别号", editable = true, order = 8)
    private String taxpayerNumber;

    /** 开票地址。 */
    @Schema(description = "开票地址")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开票地址", editable = true, order = 9)
    private String address;

    /** 开票电话。 */
    @Schema(description = "开票电话")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开票电话", editable = true, order = 10)
    private String phone;

    /** 银行国际交易代码。 */
    @Schema(description = "银行国际交易代码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "银行国际交易代码", editable = true, order = 11)
    private String swiftCode;

    /** 收款银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收款银行", editable = true, order = 21)
    private String receivingBank;

    /** 票种。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "票种", editable = true, order = 22)
    private String invoiceType;

    /** 票面税率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "票面税率（%）", editable = true, order = 23)
    private BigDecimal invoiceTaxRate;

    /** 实收税点（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实收税点（%）", editable = true, order = 24)
    private BigDecimal actualTaxRate;

    /** 备注。 */
    @Schema(description = "备注")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 12)
    private String remark;

    /** 外部系统 ID，系统只读字段。 */
    @Schema(description = "外部系统 ID")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部系统ID", editable = false, order = 13)
    private String erpId;

    /** 来源企业标识，系统只读字段。 */
    @Schema(description = "来源企业标识")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源企业标识", editable = false, order = 14)
    private String sourceTenantId;

    /** 来源记录标识，系统只读字段。 */
    @Schema(description = "来源记录标识")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源记录标识", editable = false, order = 15)
    private String sourceId;

    /**
     * 外部同步标志，0 表示本地维护，1 表示外部同步，系统只读字段。
     *
     * @see PartnerAccountEnum#EXTERNAL_SYNC_LOCAL
     * @see PartnerAccountEnum#EXTERNAL_SYNC_REMOTE
     */
    @Schema(description = "外部同步标志：0本地维护、1外部同步")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部同步标志", editable = false, order = 16)
    private Integer externalSync;

    /** 创建人用户 ID。 */
    @Schema(description = "创建人")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 17)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间。 */
    @Schema(description = "创建时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 18)
    private LocalDateTime createTime;

    /** 更新人用户 ID。 */
    @Schema(description = "更新人")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 19)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间。 */
    @Schema(description = "更新时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 20)
    private LocalDateTime updateTime;
}
