package com.diluxue.diplus.boot.module.business.stock.transport.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/**
 * 库存管理 · 预约与装运货品行
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("stock_transport_line")
public class TransportLine extends BaseEntity implements DetailColumn {
    /** 主键。 */
    @TableId
    private Long id;
    /** 装运单。 */
    private Long transportId;
    /** 来源类型。 */
    private String sourceType;
    /** 来源单据或行。 */
    private Long sourceId;
    /** 来源采购单。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceParentId;
    /** 本次数量。 */
    private BigDecimal quantity;
    /** 整箱件数。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer capacity;
    /** 预计箱数。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer boxes;
    /** 明细备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String lineRemark;
    /** 乐观锁版本。 */
    @Version
    private Integer version;
    /** 删除标记。 */
    @TableLogic
    private Boolean deleted;
    /** 仅经页面设计服务保存的动态值。 */
    @TableField(exist = false)
    private Map<String, List<String>> rowExtensions;
}
