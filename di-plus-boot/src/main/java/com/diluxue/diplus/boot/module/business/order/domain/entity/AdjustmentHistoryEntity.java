package com.diluxue.diplus.boot.module.business.order.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 生产订单调整的不可变业务凭据，逐动作、逐明细追加，操作日志仍由平台单独记录。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("trade_order_adjustment_history")
public class AdjustmentHistoryEntity extends BaseEntity {
    /** 轨迹主键。 */
    @TableId
    private Long id;
    /** 权限归属单据。 */
    private Long orderId;
    /** 本次动作前的单据版本，作为同一次调整的分组。 */
    private Integer orderVersion;
    /** 发生动作时的明细主键。 */
    private Long lineId;
    /** 当时的行号，明细后续重排不影响轨迹。 */
    private Integer positionNo;
    /** 审批动作。 */
    private String operation;
    /** 当时的操作人姓名。 */
    private String operatorName;
    /** 原 PO。 */
    private String oldPo;
    /** 申请 PO，空表示未调整此列。 */
    private String newPo;
    /** 原件数。 */
    private BigDecimal oldQuantity;
    /** 申请件数，空表示未调整此列。 */
    private BigDecimal newQuantity;
    /** 原币历史单价，调价前未填时为空。 */
    private BigDecimal oldPrice;
    /** 本次调整生效的原币单价，仅采购行填写。 */
    private BigDecimal newPrice;
    /** 申请原因。 */
    private String reason;
    /** 驳回说明。 */
    private String reply;
}
