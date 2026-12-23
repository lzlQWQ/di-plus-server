package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 面辅料成分明细。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_item_element")
public class MaterialItemElementEntity extends MaterialDetailEntity {

    /** 层次。 */
    private String levelName;

    /** 成分名称。 */
    private String name;

    /** 英文名称。 */
    private String nameEn;

    /** 占比。 */
    private BigDecimal ratio;

    /** 备注。 */
    private String remark;
}
