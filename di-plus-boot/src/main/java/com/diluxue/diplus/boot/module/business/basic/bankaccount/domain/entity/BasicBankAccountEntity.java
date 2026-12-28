package com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.entity;

import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 银行账号档案持久化记录。
 * @author Codex
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "basic_bank_account", autoResultMap = true)
public class BasicBankAccountEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 账户简称。 */
    @DataChangeLogFieldLabel("账户简称")
    private String name;

    /** 开户银行。 */
    @DataChangeLogFieldLabel("开户银行")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String bankName;

    /** 银行账号。 */
    @DataChangeLogFieldLabel("银行账号")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String bankAccount;

    /** 账户户名。 */
    @DataChangeLogFieldLabel("账户户名")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String accountOwner;

    /** 授信额度。 */
    @DataChangeLogFieldLabel("授信额度")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private java.math.BigDecimal creditLimit;

    /** 凭证科目。 */
    @DataChangeLogFieldLabel("凭证科目")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String voucherSubjectName;

    /** 凭证科目关联 ID，未关联时保留原文字。 */
    @DataChangeLogFieldLabel("凭证科目关联")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long voucherSubjectId;

    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    @AuditField(policy = AuditFieldPolicy.MASK)
    private String remark;

    /** 停用状态。 */
    @DataChangeLogFieldLabel("停用状态")
    private Boolean disabledFlag;

    /** 版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
