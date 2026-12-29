package com.diluxue.diplus.boot.module.business.supply.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/**
 * 送货锁内按入库主键唯一登记的有效签收。撤签后原供货事件仍保留。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("supply_delivery_signature")
public class DeliverySignatureEntity extends BaseEntity {
    /** 复用已过账采购入库主键，禁止同一实物被二次签收。 */
    @TableId(type = IdType.INPUT)
    private Long id;
    /** 必须经收货或检验追溯至这张原送货单。 */
    private Long deliveryId;
    /** 取自持锁入库单的实际数量，撤签按原量释放。 */
    private BigDecimal quantity;
    /** 普通签收按配置联动的调拨草稿。 */
    private Long transferId;
    /** 代工直送联动的加工领料，与调拨互斥。 */
    private Long issueId;
}
