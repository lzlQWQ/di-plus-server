package com.diluxue.diplus.boot.module.business.srm.review.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.boot.module.business.srm.review.constant.ReviewEnums;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreCenter;
import java.time.LocalDate;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 一条组合在一个合作起次、一期、一个中心的评估任务。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_srm_review")
public class SrmReviewEntity extends BaseEntity {

    /** 评估任务主键。 */
    @TableId
    private Long id;

    /** 供货组合。 */
    private Long relationId;

    /** 往来单位。 */
    private Long archiveId;

    /** 档案身份。 */
    private Integer archiveType;

    /** 发起时供方名称。 */
    private String archiveName;

    /** 发起时供货分类路径。 */
    private String categoryPath;

    /** 正式合作起次。 */
    private Integer formalRound;

    /** 评估类型。 {@link ReviewEnums.Kind} */
    private String kind;

    /** 评分中心。 {@link SrmScoreCenter} */
    private String center;

    /** 评估期起日。 */
    private LocalDate periodStart;

    /** 截止日。 */
    private LocalDate dueDate;

    /** 办理状态。 {@link ReviewEnums.Status} */
    private String status;

    /** 任务维护人。 */
    private Long ownerId;

    /** 提醒接收人。 */
    private Long receiverId;

    /** 本中心评分版本。 */
    private Integer scoreVersion;

    /** 已送达提醒阶段。 */
    private Integer noticeStage;

    /** 提醒失败。 */
    private Boolean noticeFailed;

    /** 并发版本。 */
    @Version
    private Integer version;

    /** 本次转正式时间。 */
    @TableField(exist = false)
    private LocalDateTime formalTime;

    /** 组合的合作状态。 */
    @TableField(exist = false)
    private String cooperationState;

    /** 组合有效。 */
    @TableField(exist = false)
    private Boolean enabled;

    /** 开发已人工评定。 */
    @TableField(exist = false)
    private Boolean devManual;

    /** 供应链已人工评定。 */
    @TableField(exist = false)
    private Boolean supplyManual;

    /** 开发中心当前版本。 */
    @TableField(exist = false)
    private Integer devVersion;

    /** 供应链中心当前版本。 */
    @TableField(exist = false)
    private Integer supplyVersion;

    /** 开发已有有效分数。 */
    @TableField(exist = false)
    private Boolean devValid;

    /** 供应链已有有效分数。 */
    @TableField(exist = false)
    private Boolean supplyValid;

    /** 本中心评分在审。 */
    @TableField(exist = false)
    private Boolean inApproval;

    /** 双中心已评估。 */
    @TableField(exist = false)
    private Boolean finished;

    /** 另一中心任务处于正常待评状态。 */
    @TableField(exist = false)
    private Boolean peerPending;

    /** 当前原分仍有人工依据且版本未变化。 */
    @TableField(exist = false)
    private Boolean historyValid;
}
