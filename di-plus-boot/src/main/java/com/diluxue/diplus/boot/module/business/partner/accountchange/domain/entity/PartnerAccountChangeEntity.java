package com.diluxue.diplus.boot.module.business.partner.accountchange.domain.entity;

import java.math.BigDecimal;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 收款账户变更持久化记录。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_account_change")
public class PartnerAccountChangeEntity extends BaseEntity {

    /** 主键。 */
    @SerializeAsString
    @TableId
    @DataChangeLogFieldLabel("主键")
    private Long id;

    /** 变更单号。 */
    @DataChangeLogFieldLabel("变更单号")
    private String number;

    /** 供应商身份。 */
    @DataChangeLogFieldLabel("供应商身份")
    private Boolean supplier;

    /** 往来单位。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("往来单位")
    private Long archiveId;

    /** 原收款账户。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("原收款账户")
    private Long accountId;

    /** 来源版本。 */
    @DataChangeLogFieldLabel("来源版本")
    private Integer accountVersion;

    /** 原户名。 */
    @DataChangeLogFieldLabel("原户名")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String beforePayee;

    /** 原账号。 */
    @DataChangeLogFieldLabel("原账号")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String beforeBankAccount;

    /** 拟变更户名。 */
    @DataChangeLogFieldLabel("拟变更户名")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String payee;

    /** 拟变更账号。 */
    @DataChangeLogFieldLabel("拟变更账号")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String bankAccount;

    /** 申请时的账户版本，审核与撤审不改写。 */
    @DataChangeLogFieldLabel("申请时账户版本")
    private Integer sourceVersion;

    /** 银行手工变更撤回时恢复原目录关联，禁止浏览器指定。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long beforeBankId;

    /** 原收款银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("原收款银行")
    private String beforeReceivingBank;

    /** 拟变更收款银行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("拟变更收款银行")
    private String receivingBank;

    /** 原开户行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("原开户行")
    private String beforeBankName;

    /** 拟变更开户行。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("拟变更开户行")
    private String bankName;

    /** 原银行代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("原银行代码")
    private String beforeBankCode;

    /** 拟变更银行代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("拟变更银行代码")
    private String bankCode;

    /** 原开户行行号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("原开户行行号")
    private String beforeBankNumber;

    /** 拟变更开户行行号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("拟变更开户行行号")
    private String bankNumber;

    /** 原账户状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("原账户状态")
    private Integer beforeStatus;

    /** 拟变更账户状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("拟变更账户状态")
    private Integer status;

    /** 原账户性质。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("原账户性质")
    private Integer beforeAccountType;

    /** 拟变更账户性质。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("拟变更账户性质")
    private Integer accountType;

    /** 原国际交易代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("原国际交易代码")
    private String beforeSwiftCode;

    /** 拟变更国际交易代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("拟变更国际交易代码")
    private String swiftCode;

    /** 原纳税人识别号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("原纳税人识别号")
    private String beforeTaxpayerNumber;

    /** 拟变更纳税人识别号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("拟变更纳税人识别号")
    private String taxpayerNumber;

    /** 原开票地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("原开票地址")
    private String beforeAddress;

    /** 拟变更开票地址。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("拟变更开票地址")
    private String address;

    /** 原开票电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("原开票电话")
    private String beforePhone;

    /** 拟变更开票电话。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("拟变更开票电话")
    private String phone;

    /** 原票种。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("原票种")
    private String beforeInvoiceType;

    /** 拟变更票种。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("拟变更票种")
    private String invoiceType;

    /** 原票面税率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("原票面税率（%）")
    private BigDecimal beforeInvoiceTaxRate;

    /** 拟变更票面税率（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("拟变更票面税率（%）")
    private BigDecimal invoiceTaxRate;

    /** 原实收税点（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("原实收税点（%）")
    private BigDecimal beforeActualTaxRate;

    /** 拟变更实收税点（%）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @DataChangeLogFieldLabel("拟变更实收税点（%）")
    private BigDecimal actualTaxRate;

    /** 变更凭据。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("变更凭据")
    private Long imageId;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String remark;

    /** 已审核。 */
    @DataChangeLogFieldLabel("已审核")
    private Boolean approved;

    /** 审核人。 */
    @DataChangeLogFieldLabel("审核人")
    private String approvedName;

    /** 审核时间。 */
    @DataChangeLogFieldLabel("审核时间")
    private LocalDateTime approvedTime;

    /** 建档部门。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("建档部门")
    private Long departmentId;

    /** 版本号。 */
    @Version
    @DataChangeLogFieldLabel("版本号")
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    @DataChangeLogFieldLabel("逻辑删除")
    private Boolean deleted;
}
