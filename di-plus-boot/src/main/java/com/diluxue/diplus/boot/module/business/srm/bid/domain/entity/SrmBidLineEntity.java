package com.diluxue.diplus.boot.module.business.srm.bid.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.srm.bid.constant.SrmBidEnum;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 内部询价 · 工艺需求行。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_srm_bid_line")
public class SrmBidLineEntity extends BaseEntity {
    /** 主键。 */
    @SerializeAsString
    @TableId
    private Long id;
    /** 所属需求。 */
    @SerializeAsString
    private Long bidId;
    /** 工艺类型。见 {@link SrmBidEnum}。 */
    private String kind;
    /** 规范供货分类。 */
    @SerializeAsString
    private Long categoryId;
    /** 报价或需求数量。 */
    private BigDecimal quantity;
    /** 计量单位。 */
    private String unitName;
    /** 绣花部位。 */
    private String part;
    /** 针数。 */
    private Integer stitches;
    /** 绣花图稿。 */
    @SerializeAsString
    private Long artworkId;
    /** 规格。 */
    private String spec;
    /** 材质。 */
    private String material;
    /** 模具。 */
    private String mold;
    /** 压条宽度。 */
    private BigDecimal width;
    /** 压条工艺。 */
    private String technique;
    /** 轮次。 */
    private Integer roundNo;
    /** 报价截止时间。 */
    private LocalDateTime deadline;
    /** 单据状态（行）。见 {@link SrmBidEnum}。 */
    private String status;
    /** 已核准报价。 */
    @SerializeAsString
    private Long awardId;
    /** 审批负责人。 */
    @SerializeAsString
    private Long approverId;
    /** 待审申请。 */
    @SerializeAsString
    private Long pendingId;
    /** 采购价草稿。 */
    @SerializeAsString
    private Long pricingId;
    /** 外协加工单。 */
    @SerializeAsString
    private Long cooperationId;
}
