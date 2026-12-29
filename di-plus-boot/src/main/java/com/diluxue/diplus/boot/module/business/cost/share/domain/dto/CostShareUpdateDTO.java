package com.diluxue.diplus.boot.module.business.cost.share.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/** 各写动作隔离输入，业务金额、审批状态及历史来源均不可覆写。 */
@Getter
@Setter
public class CostShareUpdateDTO {
    /** 分摊单。 */
    @NotNull @Positive @SerializeAsString
    private Long id;
    /** 客户端读取时并发版本。 */
    @NotNull @PositiveOrZero
    private Integer version;

    /** 待摊来源一次确定。 */
    @Getter @Setter
    public static class Add {
        /** 分摊日期。 */
        @NotNull
        private LocalDate date;
        /** 本币费用名称。 */
        @NotBlank @Size(max = 100) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String subject;
        /** 不含工资的金额。 */
        @NotNull @PositiveOrZero @Digits(integer = 16, fraction = 2) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal expense;
        /** 已结转的工资单。 */
        @Positive @SerializeAsString @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Long wageId;
        /** 初始业务说明。 */
        @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String remark;
        /** 主单动态值。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> extensions;
    }

    /** 未提交备注时保留，空字符串清空。 */
    @Getter @Setter
    public static class Edit extends CostShareUpdateDTO {
        /** 业务说明。 */
        @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String remark;
        /** 主单动态字段差异。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> extensions;
        /** 已变更的行。 */
        @Size(max = 100) @Valid @AuditField(policy = AuditFieldPolicy.IGNORE)
        private List<@NotNull Patch> projects;
    }

    /** 独立行扩展，不可改动原核算来源。 */
    @Getter @Setter
    public static class Patch implements DetailColumn {
        /** 已持久化项目主键。 */
        @NotNull @Positive @SerializeAsString
        private Long id;
        /** 行扩展差异。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }

    /** 待追加的制造项目集合。 */
    @Getter @Setter
    public static class Append extends CostShareUpdateDTO {
        /** 同一制单或同名项目不可重复。 */
        @NotEmpty @Size(max = 100) @Valid @AuditField(policy = AuditFieldPolicy.IGNORE)
        private List<@NotNull Project> projects;
    }

    /** 来源制单与独立项目二选一。 */
    @Getter @Setter
    public static class Project implements DetailColumn {
        /** 原制单主键。 */
        @Positive @SerializeAsString @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Long mpsId;
        /** 独立项目名。 */
        @Size(max = 120) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String project;
        /** 独立项目实际数量。 */
        @Positive @Digits(integer = 14, fraction = 4) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal quantity;
        /** 独立项目已归集成本。 */
        @PositiveOrZero @Digits(integer = 16, fraction = 4) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal cost;
        /** 本币对比报价。 */
        @PositiveOrZero @Digits(integer = 14, fraction = 4) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal quote;
        /** 新增行扩展。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }

    /** 独立重算。 */
    @Getter @Setter
    public static class Calculation extends CostShareUpdateDTO {
        /** 真按制造数量，假按分摊前成本。 */
        @NotNull
        private Boolean byQuantity;
    }

    /** 调账按最终调整额覆盖，避免重放累加。 */
    @Getter @Setter
    public static class Adjustment extends CostShareUpdateDTO {
        /** 对原费用与工资合计的调整。 */
        @NotNull @Digits(integer = 16, fraction = 2) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal adjustment;
        /** 必填调账说明。 */
        @NotBlank @Size(max = 300) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String reason;
    }
}
