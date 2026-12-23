package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import java.math.BigDecimal;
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

    /** 默认规格。 */
    private Boolean defaultSpec;

    /** 规格单价。 */
    private BigDecimal specPrice;

    /** 规格克重。 */
    private BigDecimal specWeight;

    /** 长。 */
    private String specLength;

    /** 宽。 */
    private String specWidth;

    /** 高。 */
    private String specHeight;

    /** 直径。 */
    private String specDiameter;

    /** 厚度。 */
    private String specThickness;

    /** 内径。 */
    private String innerDiameter;

    /** 孔径。 */
    private String holeDiameter;

    /** 织带孔。 */
    private String webbingHole;

    /** 规格日文名。 */
    private String specNameJa;
}
