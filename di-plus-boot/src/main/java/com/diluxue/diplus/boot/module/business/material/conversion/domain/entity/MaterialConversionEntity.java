package com.diluxue.diplus.boot.module.business.material.conversion.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 单位换算持久化记录。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "material_conversion", autoResultMap = true)
public class MaterialConversionEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 换算名称。 */
    private String name;

    /** 采购单位。 */
    @SerializeAsString
    private Long purchaseUnitId;

    /** 工艺单位。 */
    @SerializeAsString
    private Long processUnitId;

    /** 按克重幅宽换算。 */
    private Boolean byWeight;

    /** 采购数量。 */
    private BigDecimal purchaseQty;

    /** 工艺数量。 */
    private BigDecimal processQty;

    /** 备注。 */
    private String remark;

    /** 停用。 */
    private Boolean disabledFlag;

    /** 新增时排在末尾，上下移交换相邻记录的序号。 */
    private Integer sortOrder;

    /** 版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
