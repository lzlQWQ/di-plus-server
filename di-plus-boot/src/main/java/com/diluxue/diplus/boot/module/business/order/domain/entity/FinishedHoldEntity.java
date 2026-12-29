package com.diluxue.diplus.boot.module.business.order.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 生产订单和成品批次的一次关联，释放保留原记录。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@TableName("trade_finished_hold")
@EqualsAndHashCode(callSuper = true)
public class FinishedHoldEntity extends BaseEntity {
    /** 预留记录主键。 */
    @TableId
    private Long id;
    /** 所属生产订单。 */
    private Long orderId;
    /** 原订单版本，防止重复预留。 */
    private Integer orderVersion;
    /** 订单配码行。 */
    private Long lineId;
    /** 实物批次。 */
    private Long lotId;
    /** 正整数件数。 */
    private BigDecimal quantity;
    /** 只允许由未释放转为已释放。 */
    private Boolean released;
    /** 预留版本。 */
    @Version
    private Integer version;
}
