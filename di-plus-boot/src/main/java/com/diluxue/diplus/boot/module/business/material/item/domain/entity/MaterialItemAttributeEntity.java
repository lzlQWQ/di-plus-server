package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 面辅料扩展属性。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_item_attribute")
public class MaterialItemAttributeEntity extends MaterialDetailEntity {

    /** 属性名称。 */
    private String name;

    /** 属性值。 */
    private String valueText;
}
