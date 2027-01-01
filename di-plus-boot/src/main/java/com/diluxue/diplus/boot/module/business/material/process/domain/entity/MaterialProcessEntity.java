package com.diluxue.diplus.boot.module.business.material.process.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessOwner;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessStatus;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 面料工序档案，只保存真实来源键，不缓存无权回显的关联名称。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_process")
public class MaterialProcessEntity extends BaseEntity {
    /** 面料工序档案主键。 */
    @TableId
    private Long id;
    /** 建档部门。 */
    private Long departmentId;
    /** 原档类型，取值见 {@link MaterialProcessOwner}。 */
    @DataChangeLogFieldLabel("原档类型")
    private String ownerKind;
    /** 原档。 */
    @DataChangeLogFieldLabel("原档")
    private Long ownerId;
    /** 备注。 */
    @DataChangeLogFieldLabel("备注")
    private String remark;
    /** 工序档案号。 */
    @DataChangeLogFieldLabel("工序档案号")
    private String number;
    /** 工序状态，取值见 {@link MaterialProcessStatus}。 */
    @DataChangeLogFieldLabel("工序状态")
    private String status;
    /** 审核人。 */
    @DataChangeLogFieldLabel("审核人")
    private Long approvedBy;
    /** 审核时间。 */
    @DataChangeLogFieldLabel("审核时间")
    private LocalDateTime approvedTime;
    /** 独立审核与并发版本。 */
    @Version
    private Integer version;
    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
