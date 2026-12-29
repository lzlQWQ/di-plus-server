package com.diluxue.diplus.boot.module.business.task.domain.entity;

import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

/**
 * 指派时保留来源摘要，任务只维护自己的生命周期。
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@TableName("trade_order_task")
public class OrderTaskEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    private Long id;
    /** 任务单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String number;
    /** 生产订单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long productionId;
    /** 生产单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String productionNo;
    /** 任务默认办理仓库，转单前再复核仓库用途与可操作范围。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long warehouseId;
    /** 周期节点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long milestoneId;
    /** 节点名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String nodeName;
    /** 任务名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String title;
    /** 责任人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long assigneeId;
    /** 截止日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate dueDate;
    /** 任务说明。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 任务状态。 */
    private String status;
    /** 接收时间。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime receivedAt;
    /** 完成时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime completedAt;
    /** 完成说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String result;
    /** 撤销原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String cancelReason;
    /** 撤销时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime cancelledAt;
    /** 催办次数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer remindCount;
    /** 最后催办时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime lastRemindAt;
    /** 归属部门。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long departmentId;
    /** 并发版本。 */
    @Version
    private Integer version;
    /** 逻辑删除标记。 */
    @TableLogic
    private Boolean deleted;
}
