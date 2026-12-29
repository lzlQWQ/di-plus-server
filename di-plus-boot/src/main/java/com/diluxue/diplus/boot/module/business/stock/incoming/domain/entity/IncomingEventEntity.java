package com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity;

import com.diluxue.diplus.boot.module.business.stock.incoming.constant.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.Map;
import java.util.List;
import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 客供来料保管及结算流水。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("stock_incoming_event")
public class IncomingEventEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    private Long id;
    /** 单据主键。 */
    private Long documentId;
    /** 冲销标记。 */
    private Boolean reversal;
    /** 保管量变动。 */
    private BigDecimal stockDelta;
    /** 结算额变动。 */
    private BigDecimal feeDelta;
}
