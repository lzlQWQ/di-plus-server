package com.diluxue.diplus.boot.module.business.product.item.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 款号技术资料行，主档锁与分组版本共同保护整组替换。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_item_tech_line")
public class ProductItemTechLineEntity extends BaseEntity {
    /** 行主键。 */
    @TableId @SerializeAsString
    private Long id;
    /** 所属款号。 */
    @SerializeAsString
    private Long itemId;
    /** 配色分码、包装、洗唛或其他费用。 */
    private String groupCode;
    /** 组内顺序。 */
    private Integer sortOrder;
    /** 删除标记。 */
    @TableLogic
    private Boolean deleted;
    /** 配色方案。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String schemeName;
    /** 款号用料行。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long materialLineId;
    /** 款色编码。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String styleColor;
    /** 款码编码。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String styleSize;
    /** 物料色号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String colorNumber;
    /** 物料规格。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String specName;
    /** 单耗。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal quantity;
    /** 损耗率（%）。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal lossRate;
    /** 单价。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal price;
    /** 名称。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String name;
    /** 洗唛编码。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String code;
    /** 国家地区。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String country;
    /** 图片文件。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String picture;
    /** 备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
}
