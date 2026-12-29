package com.diluxue.diplus.boot.module.business.material.pricing.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 报价分项由规则行锁和版本统一管理。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_pricing_part")
public class MaterialPricingPartEntity extends BaseEntity {
    /** 分项主键。 */
    @TableId
    @SerializeAsString
    private Long id;
    /** 所属报价。 */
    @SerializeAsString
    private Long pricingId;
    /** 分项顺序。 */
    private Integer positionNo;
    /** 类别。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String kind;
    /** 纱线编码。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String code;
    /** 纱线名称或项目。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String name;
    /** 外发工序。 */
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long processId;
    /** 加工厂。 */
    @SerializeAsString
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long factoryId;
    /** 用纱量。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal quantity;
    /** 分项单价。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal price;
    /** 材料费。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal materialCost;
    /** 损耗率（%）。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal lossRate;
    /** 备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
