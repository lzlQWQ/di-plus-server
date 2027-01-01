package com.diluxue.diplus.boot.module.business.material.process.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessSource;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 加工用料，只保存真实来源键，不缓存无权回显的关联名称。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_process_line")
public class MaterialProcessLineEntity extends BaseEntity {
    /** 加工用料主键。 */
    @TableId
    private Long id;
    /** 工序档案主键。 */
    private Long processId;
    /** 同档案内已保存的工序行。 */
    private Long stepId;
    /** 同组内排序，由服务器按行序维护。 */
    private Integer seq;
    /** 原料类别，取值见 {@link MaterialProcessSource}。 */
    @DataChangeLogFieldLabel("原料类别")
    private String materialKind;
    /** 原料。 */
    @DataChangeLogFieldLabel("原料")
    private Long materialId;
    /** 款号。 */
    @DataChangeLogFieldLabel("款号")
    private Long styleId;
    /** 原料供应商。 */
    @DataChangeLogFieldLabel("原料供应商")
    private Long supplierId;
    /** 原料色号。 */
    @DataChangeLogFieldLabel("原料色号")
    private String colorCode;
    /** 原料颜色。 */
    @DataChangeLogFieldLabel("原料颜色")
    private String colorName;
    /** 原料比例。 */
    @DataChangeLogFieldLabel("原料比例")
    private BigDecimal ratio;
    /** 原料用量。 */
    @DataChangeLogFieldLabel("原料用量")
    private BigDecimal quantity;
    /** 用料单位。 */
    @DataChangeLogFieldLabel("用料单位")
    private String unit;
    /** 面料配色。 */
    @DataChangeLogFieldLabel("面料配色")
    private String fabricColorMatch;
    /** 扣具规格。 */
    @DataChangeLogFieldLabel("扣具规格")
    private String buckleSpec;
    /** 扣向。 */
    @DataChangeLogFieldLabel("扣向")
    private String orientation;
    /** 原料长度。 */
    @DataChangeLogFieldLabel("原料长度")
    private String lengthNote;
    /** 复合规格。 */
    @DataChangeLogFieldLabel("复合规格")
    private String compositeSpec;
    /** 生成采购单标记。 */
    @DataChangeLogFieldLabel("生成采购单标记")
    private Boolean generateOrder;
    /** 原料型号。 */
    @DataChangeLogFieldLabel("原料型号")
    private String model;
    /** 原料重量。 */
    @DataChangeLogFieldLabel("原料重量")
    private BigDecimal weight;
    /** 用料备注。 */
    @DataChangeLogFieldLabel("用料备注")
    private String lineRemark;
    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
