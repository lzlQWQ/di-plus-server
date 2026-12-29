package com.diluxue.diplus.boot.module.business.srm.rules.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRuleItemBO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmRuleGradeBO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.List;
import java.math.BigDecimal;

/**
 * 评分规则版本与业务影响。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmRules", name = "评分与公司配置", purpose = FieldResource.Purpose.OUTPUT)
public class SrmRuleVO implements PageDesignService.Row {
    /** 规则标识。 */
    @Schema(description = "规则标识")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 并发版本。 */
    @Schema(description = "并发版本")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 规则名称。 */
    @Schema(description = "规则名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规则名称", editable = false, order = 3)
    private String name;

    /** 适用范围。 */
    @Schema(description = "适用范围")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用范围", editable = false, order = 4)
    private String scope;

    /** 生效日期。 */
    @Schema(description = "生效日期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日期", editable = false, order = 5)
    private LocalDate effectiveDate;

    /** 开发权重百分比。 */
    @Schema(description = "开发权重百分比")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发权重百分比", editable = false, order = 6)
    private BigDecimal devWeight;

    /** 供应链权重百分比。 */
    @Schema(description = "供应链权重百分比")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链权重百分比", editable = false, order = 7)
    private BigDecimal supplyWeight;

    /** 供应链最低覆盖百分比。 */
    @Schema(description = "供应链最低覆盖百分比")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链最低覆盖百分比", editable = false, order = 8)
    private BigDecimal minCoverage;

    /** 评分项目。 */
    @Schema(description = "评分项目")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评分项目", editable = false, order = 9)
    private List<SrmRuleItemBO> items;

    /** 等级门槛。 */
    @Schema(description = "等级门槛")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "等级门槛", editable = false, order = 10)
    private List<SrmRuleGradeBO> grades;

    /** 业务版本号。 */
    @Schema(description = "业务版本号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务版本号", editable = false, order = 11)
    private Integer versionNo;

    /** 版本状态。 */
    @Schema(description = "版本状态")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "版本状态", editable = false, order = 12)
    private String status;

    /** 审批依据或停用原因。 */
    @Schema(description = "审批依据或停用原因")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审批依据或停用原因", editable = true, order = 13)
    private String reason;

    /** 发布时间。 */
    @Schema(description = "发布时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发布时间", editable = false, order = 14)
    private LocalDateTime publishedTime;

    /** 创建时间。 */
    @Schema(description = "创建时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 15)
    private LocalDateTime createTime;

    /** 影响组合。 */
    @Schema(description = "影响组合")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "影响组合", editable = false, order = 16)
    private Integer affected;

    /** 升级组合。 */
    @Schema(description = "升级组合")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "升级组合", editable = false, order = 17)
    private Integer upgraded;

    /** 降级组合。 */
    @Schema(description = "降级组合")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "降级组合", editable = false, order = 18)
    private Integer downgraded;

    /** 暂停组合。 */
    @Schema(description = "暂停组合")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "暂停组合", editable = false, order = 19)
    private Integer suspended;

    /** 试算差异样本。 */
    @Schema(description = "试算差异样本")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "试算差异样本", editable = false, order = 20)
    private List<SrmRuleSampleVO> samples;

    /** 指定分值试算。 */
    @Schema(description = "指定分值试算")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "指定分值试算", editable = false, order = 21)
    private SrmGradeVO simulation;

    /** 动态字段。 */
    @Schema(description = "动态字段")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 评分规则独立新增授权目录，仅供字段权限服务登记。 */
    @FieldResource(value = "srmRulesCreate", name = "评分规则·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Creation {
        /** 规则名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规则名称", editable = true, order = 3)
        private String name;

        /** 适用范围。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用范围", editable = true, order = 4)
        private String scope;

        /** 生效日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效日期", editable = true, order = 5)
        private LocalDate effectiveDate;

        /** 开发权重百分比。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发权重百分比", editable = true, order = 6)
        private BigDecimal devWeight;

        /** 供应链权重百分比。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链权重百分比", editable = true, order = 7)
        private BigDecimal supplyWeight;

        /** 供应链最低覆盖百分比。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链最低覆盖百分比", editable = true, order = 8)
        private BigDecimal minCoverage;

        /** 评分项目。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评分项目", editable = true, order = 9)
        private List<SrmRuleItemBO> items;

        /** 等级门槛。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "等级门槛", editable = true, order = 10)
        private List<SrmRuleGradeBO> grades;
    }
}
