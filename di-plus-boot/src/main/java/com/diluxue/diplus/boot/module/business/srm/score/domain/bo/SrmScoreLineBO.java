package com.diluxue.diplus.boot.module.business.srm.score.domain.bo;

import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreCenter;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreIndex;
import java.math.BigDecimal;
import lombok.Data;

/**
 * 按项目编码保存的生效值及其评分时标准。
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class SrmScoreLineBO {
    /** 项目编码，见 {@link SrmScoreIndex}。 */
    private String code;

    /** 项目名称。 */
    private String name;

    /** 评分标准。 */
    private String description;

    /** 权重。 */
    private BigDecimal weight;

    /** 评分中心，见 {@link SrmScoreCenter}。 */
    private String center;

    /** 是否必评。 */
    private Boolean required;

    /** 原分。 */
    private BigDecimal oldScore;

    /** 分值。 */
    private BigDecimal score;

    /** 变更说明。 */
    private String reason;
}
