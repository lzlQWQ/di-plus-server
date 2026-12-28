package com.diluxue.diplus.boot.module.business.sales.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/** 审核时固定的两端行键。生产单作废后保留追溯，不再占用本轮转产资格。 */
@Getter
@Setter
@TableName("sales_production")
public class SalesProduction extends BaseEntity {
    /** 生产订单明细主键。 */
    @TableId
    private Long id;
    /** 生产订单主键。 */
    private Long productionId;
    /** 销售订单主键。 */
    private Long salesId;
    /** 销售订单明细主键。 */
    private Long salesLineId;
    /** 同一次审核每个销售行最多下达一次。 */
    private Integer salesVersion;
}
