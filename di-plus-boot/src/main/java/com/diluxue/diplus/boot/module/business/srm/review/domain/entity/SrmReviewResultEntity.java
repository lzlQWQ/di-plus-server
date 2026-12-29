package com.diluxue.diplus.boot.module.business.srm.review.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 单中心完成凭据，保持不生成评分流水。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_srm_review_result")
public class SrmReviewResultEntity extends BaseEntity {

    /** 评估任务主键。 */
    @TableId
    private Long id;

    /** 对应评估任务。 */
    private Long reviewId;

    /** 获批评分申请。 */
    private Long applicationId;

    /** 本中心评分版本。 */
    private Integer scoreVersion;

    /** 保持依据。 */
    private String reason;

    /** 完成时间。 */
    private LocalDateTime completedTime;

    /** 保持确认人。 */
    private Long completedBy;
}
