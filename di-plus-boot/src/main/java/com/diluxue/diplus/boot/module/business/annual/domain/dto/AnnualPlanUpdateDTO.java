package com.diluxue.diplus.boot.module.business.annual.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;


/**
 * 年度企划的稀疏写入。已存在的明细须保留行主键或显式提交删除清单。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
public class AnnualPlanUpdateDTO {
    /** 已有单据的主键。 */
    @Positive @SerializeAsString
    private Long id;
    /** 已有单据的版本。 */
    @PositiveOrZero
    private Integer version;
    /** 仅随导入后实际变动的已保存明细列传递，表示确认工作簿时的页面发布版本。 */
    @PositiveOrZero @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer rowImportRevision;
    /** 企划名称。 */
    @Size(max = 160) @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String name;
    /** 年度。 */
    @Min(1000) @Max(9999)
    private Integer productYear;
    /** 季节。 */
    @Positive @SerializeAsString
    private Long seasonId;
    /** 品牌。 */
    @Size(max = 100) @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String brand;
    /** 备注。 */
    @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 完整明细清单，未提交时保留原有行。 */
    @Size(min = 1, max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Valid Line> lines;
    /** 显式移除已核对的草稿行，不能用少交行隐式删除。 */
    @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Positive Long> removedIds;
    /** 仅提交本次有权编辑的公司扩展。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 拒绝额外来源文字、状态、审计账号和主键替换。 */
    @JsonAnySetter
    public void unknown(String key, Object value) {
        throw new IllegalArgumentException("年度企划存在未定义字段");
    }

    /** 原始行由主单限定，新增行不得自带外部主键。 */
    @Data
    public static class Line {
        /** 原始行主键。 */
        @Positive @SerializeAsString
        private Long id;
        /** 系列。 */
        @Positive @SerializeAsString
        private Long seriesId;
        /** 中类。 */
        @Positive @SerializeAsString
        private Long middleId;
        /** 小类。 */
        @Positive @SerializeAsString
        private Long categoryId;
        /** 企划款数。 */
        @Min(1) @Max(99999)
        private Integer quantity;
        /** 性别。 */
        @Positive @SerializeAsString
        private Long genderId;
        /** 波段。 */
        @Positive @SerializeAsString
        private Long waveId;
        /** 上市月份。 */
        @Min(1) @Max(12)
        private Integer listingMonth;
        /** 企划主题。 */
        @Size(max = 120) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String theme;
        /** 吊牌价。 */
        @PositiveOrZero @Digits(integer = 14, fraction = 4) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal tagPrice;
        /** 目标成本。 */
        @PositiveOrZero @Digits(integer = 14, fraction = 4) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal targetCost;
        /** 明细备注。 */
        @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String lineRemark;
        /** 本次由有权编辑人员明确清空的数值和可选引用。 */
        @Size(max = 5)
        private List<@NotNull @Pattern(regexp = "genderId|waveId|listingMonth|tagPrice|targetCost") String> clearKeys;
        /** 行级公司扩展值。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
        /** 禁止把只读的来源标签或引用扩展写回。 */
        @JsonAnySetter
        public void unknown(String key, Object value) {
            throw new IllegalArgumentException("企划额度行存在未定义字段");
        }
    }

    /** 仅针对一个已读取的版本执行状态动作。 */
    public record Action(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version) {}
}
