package com.diluxue.diplus.boot.module.business.finance.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 已过账单据之间的核销关系。撤回和作废均保留历史。
 * @author DiPlus
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("finance_match")
public class FinanceMatch extends BaseEntity {
    /** 核销行主键。 */
    @TableId
    public Long id;
    /** 来源单据，确定后禁止更换。 */
    public Long sourceId;
    /** 目标单据，确定后禁止更换。 */
    public Long targetId;
    /** 原币核销额，始终为正数。 */
    public BigDecimal amount;
    /** 核销备注，显式空字符串允许清空。 */
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    public String remark;
    /** 受控状态，参见 FinanceKind.MatchStatus。 */
    public String status;
    /** 首次确认生效，撤回时保留。旧记录不根据更新时间倒填。 */
    public LocalDateTime confirmedTime;
    /** 撤回当秒起不再抵扣。作废草稿从未生效。 */
    public LocalDateTime withdrawnTime;
    /** 核销行乐观锁。 */
    @Version
    public Integer version;
}
