package com.diluxue.diplus.boot.module.business.srm.bid.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.srm.bid.constant.SrmBidEnum;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 内部询价 · 审批及变更记录。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_srm_bid_event")
public class SrmBidEventEntity extends BaseEntity {
    /** 主键。 */
    @SerializeAsString
    @TableId
    private Long id;
    /** 所属需求。 */
    @SerializeAsString
    private Long bidId;
    /** 需求行。 */
    @SerializeAsString
    private Long lineId;
    /** 事件类型。见 {@link SrmBidEnum}。 */
    private String action;
    /** 所选报价。 */
    @SerializeAsString
    private Long quoteId;
    /** 原中标报价。 */
    @SerializeAsString
    private Long oldQuoteId;
    /** 原申请。 */
    @SerializeAsString
    private Long requestId;
    /** 申请人。 */
    @SerializeAsString
    private Long applicantId;
    /** 审批负责人。 */
    @SerializeAsString
    private Long approverId;
    /** 原因或意见。 */
    private String reason;
    /** 报价截止时间。 */
    private LocalDateTime deadline;
    /** 申请前状态。见 {@link SrmBidEnum}。 */
    private String previousStatus;
    /** 风险确认。 */
    private Boolean confirmed;
    /** 采购价草稿。 */
    @SerializeAsString
    private Long pricingId;
    /** 外协加工单。 */
    @SerializeAsString
    private Long cooperationId;
    /** 分配记录。 */
    @SerializeAsString
    private Long assignmentId;
}
