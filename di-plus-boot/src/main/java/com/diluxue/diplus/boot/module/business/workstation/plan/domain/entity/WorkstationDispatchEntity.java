package com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 工位方案到派工单的只追加关联，生效性取实际派工状态。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("workstation_dispatch")
public class WorkstationDispatchEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    private Long id;
    /** 派工单主键。 */
    private Long dispatchId;
    /** 人员方案主键。 */
    private Long planId;
    /** 实际取用的人员分配行。 */
    private Long lineId;
    /** 配套机台方案。 */
    private Long machinePlanId;
    /** 实际取用的机台行。 */
    private Long machineLineId;
}
