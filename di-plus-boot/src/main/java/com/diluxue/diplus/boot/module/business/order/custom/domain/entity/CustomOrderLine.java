package com.diluxue.diplus.boot.module.business.order.custom.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/** 定制与通知明细。 */
@Getter
@Setter
@TableName("order_custom_line")
public class CustomOrderLine extends BaseEntity implements DetailColumn {
    /** 主键。 */
    @TableId
    public Long id;
    /** 所属单据。 */
    public Long orderId;
    /** 行序。 */
    public Integer seq;
    /** 货品规格。 */
    public Long skuId;
    /** 件数。 */
    public BigDecimal quantity;
    /** 来源销售单。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long salesId;
    /** 销售明细。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long salesLineId;
    /** 占用销售行标记。 */
    public Boolean reserved;
    /** 当前生成的生产单。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long productionId;
    /** 明细说明。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String lineRemark;
    /** 乐观锁版本。 */
    @Version
    public Integer version;
    /** 逻辑删除标志。 */
    @TableLogic
    public Boolean deleted;
    /** 由页面设计服务按授权独立保存。 */
    @TableField(exist = false)
    public Map<String,List<String>> rowExtensions;
}
