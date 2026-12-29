package com.diluxue.diplus.boot.module.business.pieces.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 裁片与半成品专账，单张工票为收发与追溯的最小单位。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("piece_stock_flow")
public class PieceFlowEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    private Long id;
    /** 业务单据。 */
    private Long documentId;
    /** 工票。 */
    private Long ticketId;
    /** 仓库。 */
    private Long warehouseId;
    /** 是否冲销。 */
    private Boolean reversal;
    /** 收发变动。 */
    private Integer deltaQty;
    /** 版本。 */
    @Version
    private Integer version;
    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
