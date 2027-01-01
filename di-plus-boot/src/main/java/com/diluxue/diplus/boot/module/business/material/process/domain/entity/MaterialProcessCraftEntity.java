package com.diluxue.diplus.boot.module.business.material.process.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 工艺明细，只保存真实来源键，不缓存无权回显的关联名称。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_process_craft")
public class MaterialProcessCraftEntity extends BaseEntity {
    /** 工艺明细主键。 */
    @TableId
    private Long id;
    /** 工序档案主键。 */
    private Long processId;
    /** 同档案内已保存的工序行。 */
    private Long stepId;
    /** 同组内排序，由服务器按行序维护。 */
    private Integer seq;
    /** 工艺内容。 */
    @DataChangeLogFieldLabel("工艺内容")
    private String craft;
    /** 工艺备注。 */
    @DataChangeLogFieldLabel("工艺备注")
    private String craftRemark;
    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
