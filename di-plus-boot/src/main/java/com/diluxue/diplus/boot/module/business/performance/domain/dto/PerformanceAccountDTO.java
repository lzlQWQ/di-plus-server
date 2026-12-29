package com.diluxue.diplus.boot.module.business.performance.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.performance.constant.PerformanceKind;
import com.diluxue.diplus.boot.module.business.performance.constant.PerformanceStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.Setter;

/** 绩效与额外奖励增量提交，省略保持原值。
 * @author DiPlus
 * @since 2026/12/29
 */
public class PerformanceAccountDTO {
    /** 修改时定位原单。 */
    @Getter @Setter @Positive @SerializeAsString
    private Long id;
    /** 原单版本。 */
    @Getter @Setter @PositiveOrZero
    private Integer version;
    /** 由页面设计服务逐字段检查。 */
    @Getter @Setter @Size(max = 200)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 记录提交字段，防止清空未回传值。 */
    @JsonIgnore
    private final Set<String> supplied = new LinkedHashSet<>();

    /** 绑定后读取 -> 禁止外部修改提交痕迹。 */
    public Set<String> supplied() {
        // 限定可写键来源。
        return Set.copyOf(supplied);
    }

    /** 来源任务。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @Positive
    private Long taskId;

    /** 识别显式提交 -> 保留来源任务和清空意图。 */
    public void setTaskId(Long value) {
        // 仅服务端固定键参与授权。
        supplied.add("taskId");
        taskId = value;
    }

    /** 员工。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @Positive
    private Long employeeId;

    /** 识别显式提交 -> 保留员工和清空意图。 */
    public void setEmployeeId(Long value) {
        // 仅服务端固定键参与授权。
        supplied.add("employeeId");
        employeeId = value;
    }

    /** 核算月份。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 7) @Pattern(regexp = "[1-9][0-9]{3}-(0[1-9]|1[0-2])")
    private String period;

    /** 识别显式提交 -> 保留核算月份和清空意图。 */
    public void setPeriod(String value) {
        // 仅服务端固定键参与授权。
        supplied.add("period");
        period = value;
    }

    /** 奖励期次，省略沿用旧客户端的第一期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Positive
    private Integer bonusTerm;

    /** 记录本次提交 -> 仅新增奖励入口可指定期次。 */
    public void setBonusTerm(Integer value) {
        // 记录主动清空，不能以空值绕过期次授权。
        supplied.add("bonusTerm");
        bonusTerm = value;
    }

    /** 订单类别比例。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 4)
    private BigDecimal classRate;

    /** 识别显式提交 -> 保留订单类别比例和清空意图。 */
    public void setClassRate(BigDecimal value) {
        // 仅服务端固定键参与授权。
        supplied.add("classRate");
        classRate = value;
    }

    /** 调整比例。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 4)
    private BigDecimal adjustRate;

    /** 识别显式提交 -> 保留调整比例和清空意图。 */
    public void setAdjustRate(BigDecimal value) {
        // 仅服务端固定键参与授权。
        supplied.add("adjustRate");
        adjustRate = value;
    }

    /** 关单原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 300)
    private String closeReason;

    /** 识别显式提交 -> 保留关单原因和清空意图。 */
    public void setCloseReason(String value) {
        // 仅服务端固定键参与授权。
        supplied.add("closeReason");
        closeReason = value;
    }

    /** 计入工龄奖。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter
    private Boolean includeTenure;

    /** 识别显式提交 -> 保留计入工龄奖和清空意图。 */
    public void setIncludeTenure(Boolean value) {
        // 仅服务端固定键参与授权。
        supplied.add("includeTenure");
        includeTenure = value;
    }

    /** 培训天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Min(0) @Max(366)
    private Integer trainingBonusDays;

    /** 识别显式提交 -> 保留培训天数和清空意图。 */
    public void setTrainingBonusDays(Integer value) {
        // 仅服务端固定键参与授权。
        supplied.add("trainingBonusDays");
        trainingBonusDays = value;
    }

    /** 夜班天数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Min(0) @Max(366)
    private Integer nightSubsidyDays;

    /** 识别显式提交 -> 保留夜班天数和清空意图。 */
    public void setNightSubsidyDays(Integer value) {
        // 仅服务端固定键参与授权。
        supplied.add("nightSubsidyDays");
        nightSubsidyDays = value;
    }

    /** 报餐次数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Min(0) @Max(366)
    private Integer mealOrders;

    /** 识别显式提交 -> 保留报餐次数和清空意图。 */
    public void setMealOrders(Integer value) {
        // 仅服务端固定键参与授权。
        supplied.add("mealOrders");
        mealOrders = value;
    }

    /** 用餐次数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Min(0) @Max(366)
    private Integer mealUses;

    /** 识别显式提交 -> 保留用餐次数和清空意图。 */
    public void setMealUses(Integer value) {
        // 仅服务端固定键参与授权。
        supplied.add("mealUses");
        mealUses = value;
    }

    /** E级技术奖。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @PositiveOrZero @Digits(integer = 14, fraction = 2)
    private BigDecimal technicalAward;

    /** 识别显式提交 -> 保留E级技术奖和清空意图。 */
    public void setTechnicalAward(BigDecimal value) {
        // 仅服务端固定键参与授权。
        supplied.add("technicalAward");
        technicalAward = value;
    }

    /** 责任奖金。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @PositiveOrZero @Digits(integer = 14, fraction = 2)
    private BigDecimal responsibilityBonus;

    /** 识别显式提交 -> 保留责任奖金和清空意图。 */
    public void setResponsibilityBonus(BigDecimal value) {
        // 仅服务端固定键参与授权。
        supplied.add("responsibilityBonus");
        responsibilityBonus = value;
    }

    /** 绩效奖金。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @PositiveOrZero @Digits(integer = 14, fraction = 2)
    private BigDecimal performanceBonus;

    /** 识别显式提交 -> 保留绩效奖金和清空意图。 */
    public void setPerformanceBonus(BigDecimal value) {
        // 仅服务端固定键参与授权。
        supplied.add("performanceBonus");
        performanceBonus = value;
    }

    /** 水电费。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @PositiveOrZero @Digits(integer = 14, fraction = 2)
    private BigDecimal waterElec;

    /** 识别显式提交 -> 保留水电费和清空意图。 */
    public void setWaterElec(BigDecimal value) {
        // 仅服务端固定键参与授权。
        supplied.add("waterElec");
        waterElec = value;
    }

    /** 特殊加款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @PositiveOrZero @Digits(integer = 14, fraction = 2)
    private BigDecimal otherAddPrice;

    /** 识别显式提交 -> 保留特殊加款和清空意图。 */
    public void setOtherAddPrice(BigDecimal value) {
        // 仅服务端固定键参与授权。
        supplied.add("otherAddPrice");
        otherAddPrice = value;
    }

    /** 加款说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 300)
    private String otherAddDesc;

    /** 识别显式提交 -> 保留加款说明和清空意图。 */
    public void setOtherAddDesc(String value) {
        // 仅服务端固定键参与授权。
        supplied.add("otherAddDesc");
        otherAddDesc = value;
    }

    /** 特殊减款。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @PositiveOrZero @Digits(integer = 14, fraction = 2)
    private BigDecimal otherReducePrice;

    /** 识别显式提交 -> 保留特殊减款和清空意图。 */
    public void setOtherReducePrice(BigDecimal value) {
        // 仅服务端固定键参与授权。
        supplied.add("otherReducePrice");
        otherReducePrice = value;
    }

    /** 减款说明。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 300)
    private String otherReduceDesc;

    /** 识别显式提交 -> 保留减款说明和清空意图。 */
    public void setOtherReduceDesc(String value) {
        // 仅服务端固定键参与授权。
        supplied.add("otherReduceDesc");
        otherReduceDesc = value;
    }

    /** 社保。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @PositiveOrZero @Digits(integer = 14, fraction = 2)
    private BigDecimal socialSecurity;

    /** 识别显式提交 -> 保留社保和清空意图。 */
    public void setSocialSecurity(BigDecimal value) {
        // 仅服务端固定键参与授权。
        supplied.add("socialSecurity");
        socialSecurity = value;
    }

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 500)
    private String remark;

    /** 识别显式提交 -> 保留备注和清空意图。 */
    public void setRemark(String value) {
        // 仅服务端固定键参与授权。
        supplied.add("remark");
        remark = value;
    }

    /** 待结来源版本，生成与关单必填。 */
    @Getter @Setter @PositiveOrZero
    private Integer taskVersion;

    /** 多员工奖扣或多任务绩效采用逐行原单模型，避免另辟跳过单行校验的入口。 */
    public record Batch(@NotEmpty @Size(max = 100) @AuditField(policy = AuditFieldPolicy.IGNORE)
                        List<@NotNull @Valid PerformanceAccountDTO> rows) {
    }
}
