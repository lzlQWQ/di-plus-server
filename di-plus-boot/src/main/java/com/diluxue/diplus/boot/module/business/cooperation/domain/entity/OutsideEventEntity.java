package com.diluxue.diplus.boot.module.business.cooperation.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/**
 * 退料及核销过账、冲销的不可变快照。领料过账直接使用原有出库流水。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@TableName("cooperation_outside_event")
public class OutsideEventEntity extends BaseEntity {
    /** 与单据明细相互独立的流水主键。 */
    @TableId
    public Long id;
    /** 退料单或核销单主键。 */
    public Long documentId;
    /** 产生本次过账或冲销的单据行。 */
    public Long lineId;
    /** 原发料行，核销和退料共用此维度。 */
    public Long pickLineId;
    /** 单据流转后的版本，与本次行主键共同防重，流水自身不允许更新。 */
    public Integer version;
    /** 原始流转动作 post 表示过账，reverse 表示冲销。 */
    public String action;
    /** 退回或实际耗用的原始正向数量，方向由动作决定。 */
    public BigDecimal quantity;
    /** 仅核销登记损耗，退料始终为零。 */
    public BigDecimal lossQuantity;
}
