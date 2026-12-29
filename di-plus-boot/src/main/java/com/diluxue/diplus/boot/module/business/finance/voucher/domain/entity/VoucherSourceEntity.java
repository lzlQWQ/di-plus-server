package com.diluxue.diplus.boot.module.business.finance.voucher.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 由凭证拥有的原单占用。作废释放后保留追溯和当时取数。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("finance_voucher_source")
public class VoucherSourceEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    public Long id;
    /** 所属记账凭证。 */
    public Long documentId;
    /** 制证账套。 */
    public Long bookId;
    /** 原单类别，取 {@link FinanceKind} 或制造成本分摊。 */
    public String sourceType;
    /** 原单主键。 */
    public Long sourceId;
    /** 制证时锁定的原单版本。 */
    public Integer sourceVersion;
    /** 保留负调账方向的本币金额。 */
    public BigDecimal amount;
    /** 拆分应付调价差额时的原价折算金额。 */
    public BigDecimal originalAmount;
    /** 凭证已作废时释放来源。 */
    public Boolean released;
    /** 防止重复释放。 */
    @Version
    public Integer version;
}
