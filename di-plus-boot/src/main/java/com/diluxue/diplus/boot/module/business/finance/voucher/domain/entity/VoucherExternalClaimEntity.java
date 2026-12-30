package com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 外来凭证在使用过的每个账套中各留一笔占用，作废后保留历史。
 * @author DiPlus
 * @since 2026/12/30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("finance_voucher_external_claim")
public class VoucherExternalClaimEntity extends BaseEntity {
    /** 占用主键，由统一主键生成器分配。 */
    @TableId
    public Long id;
    /** 唯一有权释放这笔占用的记账凭证。 */
    public Long documentId;
    /** 初始账套或后续换入的账套。 */
    public Long bookId;
    /** 仅取凭证原始外来编号，不从更正请求接收。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    public String externalNo;
    /** 随所属凭证作废释放，在同一事务中更新。 */
    public Boolean released;
    /** 释放前核对的乐观锁版本。 */
    @Version
    public Integer version;
}
