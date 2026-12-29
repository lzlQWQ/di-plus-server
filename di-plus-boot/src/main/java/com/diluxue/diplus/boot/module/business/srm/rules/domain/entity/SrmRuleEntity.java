package com.diluxue.diplus.boot.module.business.srm.rules.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRuleItemBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRuleGradeBO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.math.BigDecimal;

/**
 * 规则的完整独立版本。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_srm_rule", autoResultMap = true)
public class SrmRuleEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    private Long id;

    /** 乐观锁版本。 */
    @Version
    private Integer version;

    /** 规则名称。 */
    private String name;

    /** 适用范围。 */
    private String scope;

    /** 生效日期。 */
    private LocalDate effectiveDate;

    /** 开发权重百分比。 */
    private BigDecimal devWeight;

    /** 供应链权重百分比。 */
    private BigDecimal supplyWeight;

    /** 供应链最低覆盖百分比。 */
    private BigDecimal minCoverage;

    /** 评分项目。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<SrmRuleItemBO> items;

    /** 等级门槛。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<SrmRuleGradeBO> grades;

    /** 业务版本号。 */
    private Integer versionNo;

    /** 版本状态。 */
    private String status;

    /** 审批依据或停用原因。 */
    private String reason;

    /** 发布时间。 */
    private LocalDateTime publishedTime;
}
