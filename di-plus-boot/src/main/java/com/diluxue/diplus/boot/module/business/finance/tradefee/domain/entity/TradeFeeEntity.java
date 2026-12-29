package com.diluxue.diplus.boot.module.business.finance.tradefee.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;

/**
 * 一行出货货品、一笔入库费用或一份申请构成一个独立审核单元。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("finance_trade_fee")
public class TradeFeeEntity extends BaseEntity {
    /** 财务单主键。 */
    @TableId
    public Long id;
    /** 原建档部门。 */
    public Long departmentId;
    /** 来源初次生成时的版本。 */
    public Integer sourceVersion;
    /** 活跃来源唯一占用，作废后释放。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String claimKey;
    /** 单号。 */
    public String number;
    /** 业务类型。 */
    public String kind;
    /** 状态。 */
    public String status;
    /** 入库或出库来源。 */
    public Long sourceId;
    /** 出库货品行。 */
    public Long sourceLineId;
    /** 来源数量。 */
    public BigDecimal quantity;
    /** 出库价。 */
    public BigDecimal price;
    /** 申报价。 */
    public BigDecimal declarePrice;
    /** 开票金额。 */
    public BigDecimal amount;
    /** 已核价。 */
    public Boolean verified;
    /** 费用项目。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long feeId;
    /** 费用金额。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal feeAmount;
    /** 凭证编号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String voucher;
    /** 事由。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String remark;
    /** 退回原因。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String reason;
    /** 关联异常费用。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long expenseId;
    /** 并发版本。 */
    @Version
    public Integer version;
    /** 保留历史记录。 */
    @TableLogic
    public Boolean deleted;
}
