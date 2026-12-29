package com.diluxue.diplus.boot.module.business.partner.accountchange.domain.entity;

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
