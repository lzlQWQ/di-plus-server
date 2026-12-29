package com.diluxue.diplus.boot.module.business.stock.packing.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 成品单件码，按来源锁与计划版本串行变更。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("stock_packing_piece")
public class PackingPieceEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    public Long id;
    /** 装箱计划。 */
    public Long planId;
    /** 当前所属箱贴。 */
    public Long boxId;
    /** 来源库存行。 */
    public Long lineId;
    /** 商品单件唯一码。 */
    public String pieceCode;
    /** 已扫码装箱。 */
    public Boolean packed;
    /** 单件码停用。 */
    public Boolean stopped;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
}
