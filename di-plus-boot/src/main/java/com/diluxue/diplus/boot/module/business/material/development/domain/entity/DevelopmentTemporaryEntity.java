package com.diluxue.diplus.boot.module.business.material.development.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialColorTypeHandler;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 独立的临时面料，只有经正式建档入口生成的面料才能用于业务交易。
 * @author Codex
 * @since 2026/12/30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "material_development_temporary", autoResultMap = true)
public class DevelopmentTemporaryEntity extends BaseEntity {
    /** 临时档案标识，不能作为正式面料主键。 */
    @TableId
    private Long id;
    /** 原建档部门，范围独立于后续接收单据。 */
    private Long departmentId;
    /** 通用编号生成的临时码，转正后仍留存。 */
    private String temporaryCode;
    /** 临时面料品名。 */
    private String name;
    /** 所选面料分类。 */
    private Long categoryId;
    /** 采购单位。 */
    private Long purchaseUnitId;
    /** 工艺单位。 */
    private Long processUnitId;
    /** 试制规格。 */
    private String spec;
    /** 材质成分。 */
    private String composition;
    /** 克重，单位 g/㎡。 */
    private BigDecimal gramWeight;
    /** 幅宽，单位 cm。 */
    private BigDecimal fabricWidth;
    /** 开发面料的颜色组合，行号在正式建档时分配。 */
    @TableField(typeHandler = MaterialColorTypeHandler.class)
    private List<MaterialItemParts.Color> colors;
    /** 用于价格审批的成本价。 */
    private BigDecimal costPrice;
    /** 待开发列表选择时的来源版本。 */
    @Version
    private Integer version;
}
