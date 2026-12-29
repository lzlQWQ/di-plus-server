package com.diluxue.diplus.boot.module.business.order.custom.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/** 销售订单子款明细。 */
@Getter
@Setter
@TableName("sales_order_sub_item")
public class SalesSubItem extends BaseEntity {
    /** 主键。 */
    @TableId
    public Long id;
    /** 销售订单。 */
    public Long salesId;
    /** 销售明细。 */
    public Long salesLineId;
    /** 套装规格。 */
    public Long parentSkuId;
    /** 组成行。 */
    public Long partId;
    /** 子款规格。 */
    public Long skuId;
    /** 换算件数。 */
    public BigDecimal quantity;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除标志。 */
    @TableLogic
    public Boolean deleted;
}
