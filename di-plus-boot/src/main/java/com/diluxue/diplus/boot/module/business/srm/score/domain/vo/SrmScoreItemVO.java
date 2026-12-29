package com.diluxue.diplus.boot.module.business.srm.score.domain.vo;

import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreCenter;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreIndex;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 规则评分项及前后值。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmScore", name = "分类评分", purpose = FieldResource.Purpose.OUTPUT)
public class SrmScoreItemVO implements DetailColumn {
    /** 主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 项目编码，见 {@link SrmScoreIndex}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目编码", editable = false, order = 43)
    private String code;

    /** 项目名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目名称", editable = false, order = 44)
    private String name;

    /** 评分标准。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评分标准", editable = false, order = 45)
    private String description;

    /** 权重。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "权重", editable = false, order = 46)
    private BigDecimal weight;

    /** 评分中心，见 {@link SrmScoreCenter}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String center;

    /** 是否必评。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否必评", editable = false, order = 47)
    private Boolean required;

    /** 原分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原分", editable = false, order = 48)
    private BigDecimal oldScore;

    /** 分值。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分值", editable = false, order = 49)
    private BigDecimal score;

    /** 变更说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变更说明", editable = false, order = 50)
    private String reason;

    /** 明细扩展。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String,List<String>> rowExtensions;
}
