package com.diluxue.diplus.boot.module.business.product.priceratio.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 物流派工确认时的计价依据，撤销后保留原值。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_dispatch_charge")
public class ProductDispatchChargeEntity extends BaseEntity {

    /** 计价主键。 */
    @TableId
    private Long id;

    /** 派工单。 */
    @DataChangeLogFieldLabel("派工单")
    private Long dispatchId;

    /** 计价规格。 */
    @DataChangeLogFieldLabel("计价规格")
    private Long skuId;

    /** 计价数量。 */
    @DataChangeLogFieldLabel("计价数量")
    private BigDecimal quantity;

    /** 计价出货价。 */
    @DataChangeLogFieldLabel("计价出货价")
    private BigDecimal basePrice;

    /** 调整单价。 */
    @DataChangeLogFieldLabel("调整单价")
    private BigDecimal adjustPrice;

    /** 计价金额。 */
    @DataChangeLogFieldLabel("计价金额")
    private BigDecimal amount;

    /** 价格系数记录。 */
    @DataChangeLogFieldLabel("价格系数记录")
    private Long ratioId;

    /** 计价规格版本。 */
    @DataChangeLogFieldLabel("计价规格版本")
    private Integer skuVersion;

    /** 价格系数。 */
    @DataChangeLogFieldLabel("价格系数")
    private BigDecimal multiple;

    /** 撤销标记。 */
    @TableLogic
    private Boolean deleted;
}
