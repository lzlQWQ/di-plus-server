package com.diluxue.diplus.boot.module.business.performance.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.performance.constant.PerformanceKind;
import com.diluxue.diplus.boot.module.business.performance.constant.PerformanceStatus;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.Setter;

/** 岗位绩效与工龄奖增量提交，省略保持原值。
 * @author DiPlus
 * @since 2026/12/29
 */
public class PerformanceRuleDTO {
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

    /** 规则类型，参见 {@link PerformanceKind}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 16)
    private String kind;

    /** 识别显式提交 -> 保留规则类型和清空意图。 */
    public void setKind(String value) {
        // 仅服务端固定键参与授权。
        supplied.add("kind");
        kind = value;
    }

    /** 岗位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 80)
    private String position;

    /** 识别显式提交 -> 保留岗位和清空意图。 */
    public void setPosition(String value) {
        // 仅服务端固定键参与授权。
        supplied.add("position");
        position = value;
    }

    /** 绩效等级。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 40)
    private String grade;

    /** 识别显式提交 -> 保留绩效等级和清空意图。 */
    public void setGrade(String value) {
        // 仅服务端固定键参与授权。
        supplied.add("grade");
        grade = value;
    }

    /** 工时起点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @PositiveOrZero @Digits(integer = 12, fraction = 4)
    private BigDecimal minHours;

    /** 识别显式提交 -> 保留工时起点和清空意图。 */
    public void setMinHours(BigDecimal value) {
        // 仅服务端固定键参与授权。
        supplied.add("minHours");
        minHours = value;
    }

    /** 工时终点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @PositiveOrZero @Digits(integer = 12, fraction = 4)
    private BigDecimal maxHours;

    /** 识别显式提交 -> 保留工时终点和清空意图。 */
    public void setMaxHours(BigDecimal value) {
        // 仅服务端固定键参与授权。
        supplied.add("maxHours");
        maxHours = value;
    }

    /** 绩效基数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @PositiveOrZero @Digits(integer = 14, fraction = 2)
    private BigDecimal baseAmount;

    /** 识别显式提交 -> 保留绩效基数和清空意图。 */
    public void setBaseAmount(BigDecimal value) {
        // 仅服务端固定键参与授权。
        supplied.add("baseAmount");
        baseAmount = value;
    }

    /** 满一年奖金。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @PositiveOrZero @Digits(integer = 14, fraction = 2)
    private BigDecimal firstMoney;

    /** 识别显式提交 -> 保留满一年奖金和清空意图。 */
    public void setFirstMoney(BigDecimal value) {
        // 仅服务端固定键参与授权。
        supplied.add("firstMoney");
        firstMoney = value;
    }

    /** 逐年增加。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @Getter @PositiveOrZero @Digits(integer = 14, fraction = 2)
    private BigDecimal nextMoney;

    /** 识别显式提交 -> 保留逐年增加和清空意图。 */
    public void setNextMoney(BigDecimal value) {
        // 仅服务端固定键参与授权。
        supplied.add("nextMoney");
        nextMoney = value;
    }

    /** 启用。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter
    private Boolean enabled;

    /** 识别显式提交 -> 保留启用和清空意图。 */
    public void setEnabled(Boolean value) {
        // 仅服务端固定键参与授权。
        supplied.add("enabled");
        enabled = value;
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
}
