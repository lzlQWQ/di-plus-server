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
 * 内部询价 · 询价需求。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_srm_bid")
public class SrmBidEntity extends BaseEntity {
    /** 主键。 */
    @SerializeAsString
    @TableId
    private Long id;
    /** 询价单号。 */
    private String bidNo;
    /** 建档部门。 */
    @SerializeAsString
    private Long departmentId;
    /** 样单。 */
    @SerializeAsString
    private Long sampleId;
    /** 设计师。 */
    @SerializeAsString
    private Long designerId;
    /** 组别。 */
    private String teamName;
    /** 工序序号。 */
    private String processNo;
    /** 需求说明。 */
    private String description;
    /** 是否需样。 */
    private Boolean needSample;
    /** 需样日期。 */
    private LocalDate sampleDate;
    /** 报价截止时间。 */
    private LocalDateTime deadline;
    /** 单据状态。见 {@link SrmBidEnum}。 */
    private String status;
    /** 并发版本。 */
    private Integer version;
}
