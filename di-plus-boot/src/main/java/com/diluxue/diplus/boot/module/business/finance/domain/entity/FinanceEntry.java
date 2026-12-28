package com.diluxue.diplus.boot.module.business.finance.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 财务往来·过账冲销流水，不直接对外序列化。
 * @author DiPlus
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("finance_entry")
public class FinanceEntry extends BaseEntity {
    /** 主键。 */
    @TableId
    public Long id;
    /** 所属财务单据。 */
    public Long documentId;
    /** 入账事件，见 {@link FinanceKind.Status}。 */
    public String eventType;
    /** 带方向的原币变动额。 */
    public BigDecimal amount;
    /** 带方向的本币变动额。 */
    public BigDecimal baseAmount;
}
