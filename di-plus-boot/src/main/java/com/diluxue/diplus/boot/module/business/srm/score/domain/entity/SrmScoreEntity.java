package com.diluxue.diplus.boot.module.business.srm.score.domain.entity;

import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmGradeEnum;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreOperation;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.srm.score.domain.bo.SrmScoreLineBO;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 分类评分结果。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_srm_score", autoResultMap = true)
public class SrmScoreEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 供货组合。 */
    @SerializeAsString
    private Long relationId;

    /** 规则版本。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @SerializeAsString
    private Long ruleId;

    /** 开发版本。 */
    private Integer devVersion;

    /** 供应链版本。 */
    private Integer supplyVersion;

    /** 开发已人工评分。 */
    private Boolean devManual;

    /** 供应链已人工评分。 */
    private Boolean supplyManual;

    /** 开发分。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal devScore;

    /** 供应链分。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal supplyScore;

    /** 综合分。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal totalScore;

    /** 开发覆盖率。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal devCoverage;

    /** 供应链覆盖率。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal supplyCoverage;

    /** 开发备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String devRemark;

    /** 供应链备注。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String supplyRemark;

    /** 自动等级，见 {@link SrmGradeEnum}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String autoGrade;

    /** 生效等级，见 {@link SrmGradeEnum}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String effectiveGrade;

    /** 等级来源。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String gradeSource;

    /** 定级依据。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String gradeReason;

    /** 生效时间。 */
    private LocalDateTime effectiveTime;

    /** 来源申请。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @SerializeAsString
    private Long applicationId;

    /** 生效动作，见 {@link SrmScoreOperation}。 */
    private String operation;

    /** 版本。 */
    private Integer version;

    /** 迁移批次。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @SerializeAsString
    private Long batchId;

    /** 迁移来源标识。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String sourceId;

    /** 生效项目。 */
    @TableField(value = "item_values", typeHandler = JacksonTypeHandler.class)
    private List<SrmScoreLineBO> lines;

    /** 往来单位。 */
    @TableField(exist = false)
    @SerializeAsString
    private Long archiveId;

    /** 规范分类。 */
    @TableField(exist = false)
    @SerializeAsString
    private Long categoryId;

    /** 供方名称。 */
    @TableField(exist = false)
    private String archiveName;

    /** 分类路径。 */
    @TableField(exist = false)
    private String categoryName;

    /** 合作状态，见 {@link CooperationState}。 */
    @TableField(exist = false)
    private String cooperationState;

    /** 主要分类。 */
    @TableField(exist = false)
    private Boolean primaryFlag;

    /** 维护人。 */
    @TableField(exist = false)
    @SerializeAsString
    private Long ownerId;

    /** 主分类。 */
    @TableField(exist = false)
    private String mainName;

    /** 开票能力。 */
    @TableField(exist = false)
    private String invoiceAbility;

    /** 失效原因。 */
    @TableField(exist = false)
    private String invalidReason;

    /** 供方身份。 */
    @TableField(exist = false)
    private Integer archiveType;
}
