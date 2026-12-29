package com.diluxue.diplus.boot.module.business.srm.score.domain.entity;

import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreCenter;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreIndex;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 评分申请分项。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_srm_score_item", autoResultMap = true)
public class SrmScoreItemEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 项目编码，见 {@link SrmScoreIndex}。 */
    private String code;

    /** 项目名称。 */
    private String name;

    /** 评分标准。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;

    /** 权重。 */
    private BigDecimal weight;

    /** 评分中心，见 {@link SrmScoreCenter}。 */
    private String center;

    /** 是否必评。 */
    private Boolean required;

    /** 原分。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal oldScore;

    /** 分值。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal score;

    /** 变更说明。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String reason;

    /** 来源申请。 */
    @SerializeAsString
    private Long applicationId;

}
