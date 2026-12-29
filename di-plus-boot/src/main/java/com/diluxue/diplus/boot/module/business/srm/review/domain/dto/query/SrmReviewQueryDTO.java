package com.diluxue.diplus.boot.module.business.srm.review.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.srm.review.constant.ReviewEnums;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreCenter;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 我的待办及有权历史记录筛选。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "srmReview", value = {"archiveName", "categoryPath", "formalRound", "kind",
        "center", "status", "periodStart", "dueDate", "createTime"})
public class SrmReviewQueryDTO extends ExtensionQuery {

    /** 供货组合。 */
    @SerializeAsString
    private Long relationId;

    /** 往来单位。 */
    @SerializeAsString
    private Long archiveId;

    /** 评估类型。 {@link ReviewEnums.Kind} */
    private String kind;

    /** 评分中心。 {@link SrmScoreCenter} */
    private String center;

    /** 办理状态。 {@link ReviewEnums.Status} */
    private String status;

    /** 待认领。 */
    private Boolean unclaimed;

    /** 已逾期。 */
    private Boolean overdue;

    /** 站内提醒发送失败待补发。 */
    private Boolean noticeFailed;
}
