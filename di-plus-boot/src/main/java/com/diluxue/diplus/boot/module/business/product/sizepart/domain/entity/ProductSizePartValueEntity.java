package com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 尺寸部位尺码与跳码明细持久化实体（对应表 {@code product_size_part_value}）。
 *
 * <p>合并承载单尺寸部位在各尺码下的尺寸值（非负，最多 4 位小数）与明细跳码值（允许负档差，最多 4 位小数）。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_size_part_value")
public class ProductSizePartValueEntity extends BaseEntity {

    /** 雪花主键 ID。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属尺寸部位 ID。 */
    @SerializeAsString
    private Long sizePartId;

    /** 关联尺码 ID。 */
    @SerializeAsString
    private Long sizeId;

    /** 尺寸值（非负，最多 4 位小数，可空）。 */
    private BigDecimal sizeValue;

    /** 明细跳码值（允许负档差，最多 4 位小数，可空）。 */
    private BigDecimal skipValue;

    /** 逻辑删除标记（0 有效，1 已删除）。 */
    @TableLogic
    private Integer deleted;
}
