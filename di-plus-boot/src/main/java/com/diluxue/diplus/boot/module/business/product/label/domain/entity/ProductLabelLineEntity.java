package com.diluxue.diplus.boot.module.business.product.label.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 打印数量及来源条码，编辑时保留明细主键。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("product_label_line")
public class ProductLabelLineEntity extends BaseEntity {
    /** 明细主键。 */
    @TableId
    private Long id;
    /** 所属打印单。 */
    private Long labelId;
    /** 条码规格。 */
    private Long skuId;
    /** 来源版本。 */
    private Integer skuVersion;
    /** 条码。 */
    private String barcode;
    /** 打印数量。 */
    private Integer quantity;
    /** 明细版本。 */
    @Version
    private Integer version;
}
