package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 有效条码随主档加锁，发码后不允许改变其规格语义。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_item_barcode")
public class MaterialBarcodeEntity extends BaseEntity {
    /** 不可复用的条码行标识。 */
    @TableId
    private Long id;
    /** 物料主键。 */
    @SerializeAsString
    private Long materialId;
    /** 色号。 */
    private String colorCode;
    /** 规格。 */
    private String spec;
    /** 物料规格条码。 */
    private String barcode;
    /** 行版本。 */
    @Version
    private Integer version;
    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
