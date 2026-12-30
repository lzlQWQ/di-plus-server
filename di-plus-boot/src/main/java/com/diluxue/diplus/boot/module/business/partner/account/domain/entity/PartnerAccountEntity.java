package com.diluxue.diplus.boot.module.business.partner.account.domain.entity;

import java.math.BigDecimal;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.account.constant.PartnerAccountEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 往来单位收款账户持久化实体，映射 {@code partner_account} 表。
 *
 * <p>按 {@code archive_id} 归属于加工厂或供应商主档；银行名称、代码、行号以登记值独立保存，
 * 外部同步创建的账户（{@code external_sync = 1}）在本地维护时保留原始来源，沿用同一财务复核流程。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_account")
public class PartnerAccountEntity extends BaseEntity {

    /** 主键 ID，由全局雪花算法策略生成。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属往来单位档案 ID，逻辑关联 {@code partner_archive.id}。 */
    @SerializeAsString
    private Long archiveId;

    /** 收款方名称（户名），必填且最多 160 个字符。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String payee;

    /** 所选银行目录 ID，逻辑关联 {@code partner_bank.id}，手工录入或历史记录可空。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long bankId;

    /** 开户银行名称，必填且最多 160 个字符。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String bankName;

    /** 银行代码，可空，按文本保留前导零，最多 50 个字符。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String bankCode;

    /** 开户行行号，可空，按文本保留前导零，最多 50 个字符。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String bankNumber;

    /** 银行账号（去除空白与连字符后的归一值），必填且最多 100 个字符。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String bankAccount;

    /**
     * 账户性质，1 表示私账，2 表示公账。
     *
     * @see PartnerAccountEnum
     */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer accountType;

    /**
     * 账户状态，0 表示停用，1 表示启用。
     *
     * @see PartnerAccountEnum#STATUS_DISABLED
     * @see PartnerAccountEnum#STATUS_ENABLED
     */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer status;

    /** 纳税人识别号，可空，最多 100 个字符。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String taxpayerNumber;

    /** 开票地址，可空，最多 255 个字符。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String address;

    /** 开票电话，可空，最多 64 个字符。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String phone;

    /** 银行国际交易代码，可空，最多 50 个字符。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String swiftCode;

    /** 收款银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String receivingBank;

    /** 票种。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String invoiceType;

    /** 票面税率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal invoiceTaxRate;

    /** 实收税点（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private BigDecimal actualTaxRate;

    /** 备注，可空，最多 500 个字符。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;

    /** 外部系统 ID，仅授查看。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String erpId;

    /** 来源企业标识，与 {@code sourceId} 成对记录跨企业来源，仅授查看。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sourceTenantId;

    /** 来源记录标识，与 {@code sourceTenantId} 成对记录跨企业来源，仅授查看。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sourceId;

    /**
     * 外部同步标志，0 表示本地维护，1 表示外部同步。
     *
     * @see PartnerAccountEnum#EXTERNAL_SYNC_LOCAL
     * @see PartnerAccountEnum#EXTERNAL_SYNC_REMOTE
     */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer externalSync;

    /** 乐观锁版本号，由 MyBatis-Plus 乐观锁拦截器自动校验并递增。 */
    @Version
    private Integer version;

    /**
     * 逻辑删除状态，0 表示有效，1 表示已删除。
     *
     * @see DeletedEnum
     */
    @TableLogic
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer deleted;
}
