package com.diluxue.diplus.boot.module.business.product.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 款名独立流水。仅在当前公司空前缀行已锁定后分配。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_item_sequence")
public class ProductItemSequenceEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    private Long id;
    /** 组合后的款名前缀。 */
    private String prefix;
    /** 最后一次实际分配值。 */
    private Long lastNumber;
}
