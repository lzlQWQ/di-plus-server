package com.diluxue.diplus.boot.module.business.progress.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 采购行进度留痕。只追加，不改变原采购单或出入库记录。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("purchase_progress_event")
public class PurchaseProgressEvent extends BaseEntity {
    /** 事件主键。 */
    @TableId
    private Long id;
    /** 采购单头。 */
    private Long orderId;
    /** 采购明细。 */
    private Long purchaseId;
    /** 单行单调递增的版本。 */
    private Integer revision;
    /** 事件类型。 */
    private String action;
    /** 当前复核标志。 */
    private Boolean reviewed;
    /** 当前复核人。 */
    private Long reviewerId;
    /** 当前复核时间。 */
    private LocalDateTime reviewTime;
    /** 未交原因。 */
    private String remark1;
    /** 跟进措施。 */
    private String remark2;
    /** 承诺交期说明。 */
    private String remark3;
    /** 检验备注。 */
    private String remark4;
    /** 其他。 */
    private String remark5;
    /** 超时天数。 */
    private Integer replyOverDays;
    /** 超时扣分。 */
    private BigDecimal replyPoints;
    /** 超时原因。 */
    private String replyReason;
    /** 超时登记时间。 */
    private LocalDateTime replyRegisteredAt;
    /** 站内催复时间。 */
    private LocalDateTime replyRemindedAt;
    /** 行结案时间。 */
    private LocalDateTime lineClosedAt;
    /** 行结案人。 */
    private String lineClosedBy;
    /** 行结案说明。 */
    private String lineCloseReason;
}
