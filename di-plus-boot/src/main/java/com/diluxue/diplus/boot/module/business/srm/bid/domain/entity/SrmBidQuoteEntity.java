package com.diluxue.diplus.boot.module.business.srm.bid.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.srm.bid.constant.SrmBidEnum;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 内部询价 · 不可覆盖的供方报价。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_srm_bid_quote")
public class SrmBidQuoteEntity extends BaseEntity {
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
    /** 分配记录。 */
    @SerializeAsString
    private Long assignmentId;
    /** 供方。 */
    @SerializeAsString
    private Long archiveId;
    /** 轮次。 */
    private Integer roundNo;
    /** 报价单价。 */
    private BigDecimal price;
    /** 报价或需求数量。 */
    private BigDecimal quantity;
    /** 计量单位。 */
    private String unitName;
    /** 币种。 */
    @SerializeAsString
    private Long currencyId;
    /** 单价含税。 */
    private Boolean taxIncluded;
    /** 税费。 */
    private BigDecimal taxFee;
    /** 开模费。 */
    private BigDecimal moldFee;
    /** 开模费计入本批。 */
    private Boolean allocated;
    /** 预计出样日期。 */
    private LocalDate deliveryDate;
    /** 报价凭证。 */
    @SerializeAsString
    private Long proofId;
    /** 本轮质量说明，独立于量化评分。 */
    private String qualityNote;
    /** 报价备注。 */
    private String remark;
    /** 首报标识。 */
    private Boolean firstQuote;
    /** 本批总价。 */
    private BigDecimal total;
    /** 录入来源。见 {@link SrmBidEnum}。 */
    private String source;
}
