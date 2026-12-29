package com.diluxue.diplus.boot.module.business.material.pricing.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 阶梯损耗与采购价持久化记录。
 * @author Codex
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_pricing")
public class MaterialPricingEntity extends BaseEntity {
    /** 规则主键。 */
    @TableId
    @SerializeAsString
    private Long id;
    /** 自动生成报价的采购单，只在建立报价时记录，不允许跟随普通编辑变更。 */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    @SerializeAsString
    private Long purchaseId;
    /** 相同档位合并后，以本单首个相同档位的采购行追踪来源。 */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    @SerializeAsString
    private Long purchaseLineId;
    /** 物料。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("物料")
    private Long materialId;
    /** 供应商。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("供应商")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long supplierId;
    /** 币种。 */
    @SerializeAsString
    @DataChangeLogFieldLabel("币种")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long currencyId;
    /** 计量单位。 */
    @DataChangeLogFieldLabel("计量单位")
    private String unitName;
    /** 规格。 */
    @DataChangeLogFieldLabel("规格")
    private String spec;
    /** 色号。 */
    @DataChangeLogFieldLabel("色号")
    private String colorCode;
    /** 供应商色号。 */
    @DataChangeLogFieldLabel("供应商色号")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String supplierColorCode;
    /** 供应商颜色。 */
    @DataChangeLogFieldLabel("供应商颜色")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String supplierColor;
    /** 最小适用量。 */
    @DataChangeLogFieldLabel("最小适用量")
    private BigDecimal minQty;
    /** 适用分类。 */
    @DataChangeLogFieldLabel("适用分类")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @SerializeAsString
    private Long categoryId;
    /** 最大适用量。 */
    @DataChangeLogFieldLabel("最大适用量")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal maxQty;
    /** 固定损耗量。 */
    @DataChangeLogFieldLabel("固定损耗量")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal fixedLoss;
    /** 损耗率（%）。 */
    @DataChangeLogFieldLabel("损耗率（%）")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal lossRate;
    /** 采购单价。 */
    @DataChangeLogFieldLabel("采购单价")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal price;
    /** 生效日期。 */
    @DataChangeLogFieldLabel("生效日期")
    private LocalDate validFrom;
    /** 截止日期。 */
    @DataChangeLogFieldLabel("截止日期")
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate validTo;
    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    private String remark;
    /** 状态。 */
    @DataChangeLogFieldLabel("状态")
    private String status;
    /** 并发版本。 */
    @Version
    private Integer version;
}
