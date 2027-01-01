package com.diluxue.diplus.boot.module.business.material.process.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessInput;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessSource;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 加工工序，只保存真实来源键，不缓存无权回显的关联名称。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_process_step")
public class MaterialProcessStepEntity extends BaseEntity {
    /** 加工工序主键。 */
    @TableId
    private Long id;
    /** 工序档案主键。 */
    private Long processId;
    /** 同组内排序，由服务器按行序维护。 */
    private Integer seq;
    /** 外发工序。 */
    @DataChangeLogFieldLabel("外发工序")
    private Long operationId;
    /** 录入方式，取值见 {@link MaterialProcessInput}。 */
    @DataChangeLogFieldLabel("录入方式")
    private Integer inputType;
    /** 加工面料。 */
    @DataChangeLogFieldLabel("加工面料")
    private Long processingMaterialId;
    /** 加工方类型，取值见 {@link MaterialProcessSource}。 */
    @DataChangeLogFieldLabel("加工方类型")
    private String recipientKind;
    /** 供应商或加工厂。 */
    @DataChangeLogFieldLabel("供应商或加工厂")
    private Long recipientId;
    /** 加工单价。 */
    @DataChangeLogFieldLabel("加工单价")
    private BigDecimal price;
    /** 损耗率。 */
    @DataChangeLogFieldLabel("损耗率")
    private BigDecimal wasteRate;
    /** 原料配比说明。 */
    @DataChangeLogFieldLabel("原料配比说明")
    private String ratioNote;
    /** 工序要求。 */
    @DataChangeLogFieldLabel("工序要求")
    private String requirement;
    /** 工序备注。 */
    @DataChangeLogFieldLabel("工序备注")
    private String stepRemark;
    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
