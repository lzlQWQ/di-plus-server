package com.diluxue.diplus.boot.module.business.dispatch.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.dispatch.constant.DispatchStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 一行对应一个工票工序下的员工日派工，已取消单保留追溯。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("dispatch_job")
public class DispatchEntity extends BaseEntity {
    /** 派工主键。 */
    @TableId
    private Long id;
    /** 派工单号。 */
    private String number;
    /** 派工状态，见 {@link DispatchStatus}。 */
    private String status;
    /** 建档部门。 */
    private Long departmentId;
    /** 裁剪工票。 */
    private Long ticketId;
    /** 工票号。 */
    private String ticketNumber;
    /** 生产工序。 */
    private Long processId;
    /** 工序名称。 */
    private String processName;
    /** 派工员工。 */
    private Long employeeId;
    /** 派工员工姓名。 */
    private String employeeName;
    /** 计划日期。 */
    private LocalDate planDate;
    /** 日计划件数。 */
    private BigDecimal planQuantity;
    /** 实际件数。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal quantity;
    /** 上线时间。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime onlineAt;
    /** 下线时间。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime offlineAt;
    /** 接收员工。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long receiverId;
    /** 接收员工姓名。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String receiverName;
    /** 交接发出时间。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime sentAt;
    /** 交接签收时间。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime receivedAt;
    /** 当前交接累计签收件数，全部签收后才允许向下游传递。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal receivedQuantity;
    /** 本次返工件数。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal reworkQuantity;
    /** 本轮返工累计修复件数，与质检任务同事务更新。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal repairedQuantity;
    /** 关联返工质检任务。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long qualityId;
    /** 最近操作原因。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String reason;
    /** 计划备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    /** 并发版本。 */
    @Version
    private Integer version;
}
