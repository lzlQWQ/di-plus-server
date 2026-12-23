package com.diluxue.diplus.boot.module.business.product.item.domain.entity;

import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductMaterialVO;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import java.math.BigDecimal;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 款号独立拥有的面辅料快照。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "product_item_material", autoResultMap = true)
public class ProductItemMaterialEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 归属档案。 */
    @SerializeAsString
    private Long itemId;

    /** 在所属集合中的顺序。 */
    private Integer sortOrder;

    /** 持久化版本。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;

    /** 面辅料来源。 */
    @SerializeAsString
    private Long materialId;
    private Integer sourceVersion;
    /** 每款最多一条主面料。 */
    private Boolean primaryFlag;
    @TableField(typeHandler = JacksonTypeHandler.class)
    private ProductMaterialVO.Snapshot snapshot;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String usageName;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal quantity;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    /** 实际使用的物料规格。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String specName;
    /** 物料色号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String colorNumber;
    /** 款色编码。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String styleColor;
    /** 款码编码。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String styleSize;
    /** 用料损耗率。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal lossRate;

}
