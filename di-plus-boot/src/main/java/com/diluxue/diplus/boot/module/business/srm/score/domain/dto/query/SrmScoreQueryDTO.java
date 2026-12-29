package com.diluxue.diplus.boot.module.business.srm.score.domain.dto.query;

import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmGradeEnum;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreCenter;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreStatus;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 分类评分结果和申请条件，业务层按入口限制表头。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "srmScore", value = {"devScore", "supplyScore", "totalScore", "effectiveGrade", "gradeSource", "effectiveTime", "applicationNo", "center", "status", "createTime", "decisionTime"})
public class SrmScoreQueryDTO extends ExtensionQuery {
    /** 往来单位。 */
    @Positive
    @SerializeAsString
    private Long archiveId;

    /** 供货组合。 */
    @Positive
    @SerializeAsString
    private Long relationId;

    /** 供方名称。 */
    @Size(max = 100)
    private String keyword;

    /** 分类路径。 */
    @Size(max = 100)
    private String categoryName;

    /** 主要分类。 */
    private Boolean primaryFlag;

    /** 维护人。 */
    @Positive
    @SerializeAsString
    private Long ownerId;

    /** 合作状态，见 {@link CooperationState}。 */
    @Size(max = 100)
    private String cooperationState;

    /** 评分中心，见 {@link SrmScoreCenter}。 */
    @Pattern(regexp = "DEV|SUPPLY")
    private String center;

    /** 生效等级，见 {@link SrmGradeEnum}。 */
    @Pattern(regexp = "[SABCDE]")
    private String effectiveGrade;

    /** 仅指派给本人。 */
    private Boolean mine;

    /** 申请状态，见 {@link SrmScoreStatus}。 */
    @Size(max = 100)
    private String status;
}
