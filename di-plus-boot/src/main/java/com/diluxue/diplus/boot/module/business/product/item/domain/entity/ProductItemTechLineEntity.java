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
    /** 技术资料分组代码。 */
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
    /** 每箱件数。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer pieces;
    /** 箱长（厘米）。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal boxLength;
    /** 箱宽（厘米）。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal boxWidth;
    /** 箱高（厘米）。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal boxHeight;
    /** 空箱重量（千克）。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal boxWeight;
    /** 箱内净重（千克）。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal netWeight;
    /** 尺寸单位。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String measureUnit;
    /** 实测尺寸。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal measureValue;
    /** 正公差。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal positiveError;
    /** 负公差。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal negativeError;
    /** 洗后尺寸。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal washValue;
    /** 原始尺寸。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal originalValue;
    /** 客户尺寸。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal customerValue;
    /** 前档差。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal stepBefore;
    /** 后档差。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal stepAfter;
    /** 逐码档差。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal stepOverride;
    /** 量体姓名。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String personName;
    /** 工号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String personCode;
    /** 部门。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String departmentName;
    /** 面积。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal fillArea;
    /** 充绒系数。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal fillRate;
    /** 备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
}
