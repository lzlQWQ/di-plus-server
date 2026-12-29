package com.diluxue.diplus.boot.module.business.finance.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Getter;

/** 结算明细快照，沿用原单权限，撤销产生新记录并保留原金额。 */
@Getter
@TableName("finance_settlement_line")
public class SettlementLine extends BaseEntity {
    /** 主键。 */
    @TableId
    public Long id;
    /** 来源类型。 */
    public String sourceType;
    /** 来源单据。 */
    public Long documentId;
    /** 来源明细。 */
    public Long lineId;
    /** 结算号。 */
    public String number;
    /** 结算状态。 */
    public String status;
    /** 实际动作。 */
    public String actionCode;
    /** 扣费核销单。 */
    public Long consumptionId;
    /** 实耗扣费。 */
    public BigDecimal fee;
    /** 调整额。 */
    public BigDecimal delta;
    /** 净额。 */
    public BigDecimal amount;
    /** 内部支付登记额。 */
    public BigDecimal payment;
    /** 仅当前行为真，历史为空。 */
    public Boolean currentFlag;
    /** 并发版本。 */
    @Version
    public Integer version;
}
