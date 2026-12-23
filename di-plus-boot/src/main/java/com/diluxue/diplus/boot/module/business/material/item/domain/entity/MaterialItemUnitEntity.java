package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 面辅料多单位。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_item_unit")
public class MaterialItemUnitEntity extends MaterialDetailEntity {

    /** 辅助单位。 */
    @SerializeAsString
    private Long unitId;

    /** 采购单位基数。 */
    private BigDecimal purchaseQty;

    /** 辅助单位基数。 */
    private BigDecimal unitQty;

    /** 用途说明。 */
    private String remark;
}
