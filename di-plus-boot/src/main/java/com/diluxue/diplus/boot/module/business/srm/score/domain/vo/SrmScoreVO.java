package com.diluxue.diplus.boot.module.business.srm.score.domain.vo;

import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmGradeEnum;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreCenter;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreOperation;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * 分类评分版本。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmScore", name = "分类评分", purpose = FieldResource.Purpose.OUTPUT)
public class SrmScoreVO {
    /** 主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 供货组合。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供货组合", editable = false, order = 1)
    @SerializeAsString
    private Long relationId;

    /** 规则版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规则版本", editable = false, order = 2)
    @SerializeAsString
    private Long ruleId;

    /** 开发版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发版本", editable = false, order = 3)
    private Integer devVersion;

    /** 供应链版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链版本", editable = false, order = 4)
    private Integer supplyVersion;

    /** 开发已人工评分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发已人工评分", editable = false, order = 5)
    private Boolean devManual;

    /** 供应链已人工评分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链已人工评分", editable = false, order = 6)
    private Boolean supplyManual;

    /** 开发分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发分", editable = false, order = 7)
    private BigDecimal devScore;

    /** 供应链分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链分", editable = false, order = 8)
    private BigDecimal supplyScore;

    /** 综合分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "综合分", editable = false, order = 9)
    private BigDecimal totalScore;

    /** 开发覆盖率。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发覆盖率", editable = false, order = 10)
    private BigDecimal devCoverage;

    /** 供应链覆盖率。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链覆盖率", editable = false, order = 11)
    private BigDecimal supplyCoverage;

    /** 开发备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发备注", editable = false, order = 12)
    private String devRemark;

    /** 供应链备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链备注", editable = false, order = 13)
    private String supplyRemark;

    /** 自动等级，见 {@link SrmGradeEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "自动等级", editable = false, order = 14)
    private String autoGrade;

    /** 生效等级，见 {@link SrmGradeEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效等级", editable = false, order = 15)
    private String effectiveGrade;

    /** 等级来源。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "等级来源", editable = false, order = 16)
    private String gradeSource;

    /** 定级依据。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "定级依据", editable = false, order = 17)
    private String gradeReason;

    /** 生效时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效时间", editable = false, order = 18)
    private LocalDateTime effectiveTime;

    /** 来源申请。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源申请", editable = false, order = 19)
    @SerializeAsString
    private Long applicationId;

    /** 生效动作，见 {@link SrmScoreOperation}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效动作", editable = false, order = 20)
    private String operation;

    /** 版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 往来单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 21)
    @SerializeAsString
    private Long archiveId;

    /** 规范分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规范分类", editable = false, order = 22)
    @SerializeAsString
    private Long categoryId;

    /** 供方名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供方名称", editable = false, order = 23)
    private String archiveName;

    /** 分类路径。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类路径", editable = false, order = 24)
    private String categoryName;

    /** 合作状态，见 {@link CooperationState}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合作状态", editable = false, order = 25)
    private String cooperationState;

    /** 主要分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主要分类", editable = false, order = 26)
    private Boolean primaryFlag;

    /** 维护人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "维护人姓名", editable = false, order = 27)
    private String ownerName;

    /** 评分项目。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评分项目", editable = false, order = 28)
    private List<SrmScoreItemVO> items;

    /** 授权中心，见 {@link SrmScoreCenter}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private List<String> allowedCenters;

    /** 在审中心，见 {@link SrmScoreCenter}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private List<String> pendingCenters;

    /** 新建评分申请的独立填写权限。 */
    @FieldResource(value = "srmScoreCreate", name = "分类评分·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {
        /** 供货组合。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供货组合", editable = true, order = 1)
        private Boolean relationId;

        /** 评分中心，见 {@link SrmScoreCenter}。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评分中心", editable = true, order = 2)
        private Boolean center;

        /** 评价备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评价备注", editable = true, order = 3)
        private Boolean remark;

        /** 评分项目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评分项目", editable = true, order = 4)
        private Boolean items;

        /** 分值。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分值", editable = true, order = 5)
        private Boolean score;

        /** 变更说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "变更说明", editable = true, order = 6)
        private Boolean reason;
    }
}
