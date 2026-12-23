package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 面辅料规格明细。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_item_spec")
public class MaterialItemSpecEntity extends MaterialDetailEntity {

    /** 规格名称。 */
    private String name;

    /** 规格编码。 */
    private String code;

    /** 规格说明。 */
    private String remark;
}
