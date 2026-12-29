package com.diluxue.diplus.boot.module.business.srm.bid.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 内部询价 · 分配记录。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_srm_bid_assignment")
public class SrmBidAssignmentEntity extends BaseEntity {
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
    /** 供方。 */
    @SerializeAsString
    private Long archiveId;
    /** 轮次。 */
    private Integer roundNo;
    /** 撤回标记。 */
    private Boolean withdrawn;
    /** 原因或意见。 */
    private String reason;
    /** 风险确认。 */
    private Boolean confirmed;
}
