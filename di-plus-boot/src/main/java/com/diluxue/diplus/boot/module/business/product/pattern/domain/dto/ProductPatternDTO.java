package com.diluxue.diplus.boot.module.business.product.pattern.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.math.BigDecimal;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

/**
 * 版单与工艺库草稿，仅按请求中实际出现的键合并。
 * @author Codex
 * @since 2026/12/29
 */
public class ProductPatternDTO {
    /** 原单主键，新增不填。 */
    @Getter @Setter @Positive @SerializeAsString
    private Long id;
    /** 原版本，新增不填。 */
    @Getter @Setter @PositiveOrZero
    private Integer version;
    /** 动态字段由设计服务校验。 */
    @Getter @Setter @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 当前请求显式提供的字段。 */
    @JsonIgnore
    private final transient Set<String> supplied = new HashSet<>();

    /** 取绑定期间登记的列名 -> 返回不可修改集合。 */
    public Set<String> supplied() {
        return Set.copyOf(supplied);
    }
    /** 名称。 */
    @Getter @Size(max = 80)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String name;
    /** 登记名称提交意图 -> 保存原始输入，空值也要验权。 */
    public void setName(String value) {
        // 未提交的列沿用锁定原值。
        supplied.add("name");
        name = value;
    }
    /** 分类。 */
    @Getter @Size(max = 80)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String category;
    /** 登记分类提交意图 -> 保存原始输入，空值也要验权。 */
    public void setCategory(String value) {
        // 未提交的列沿用锁定原值。
        supplied.add("category");
        category = value;
    }
    /** 说明。 */
    @Getter @Size(max = 500)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 登记说明提交意图 -> 保存原始输入，空值也要验权。 */
    public void setRemark(String value) {
        // 未提交的列沿用锁定原值。
        supplied.add("remark");
        remark = value;
    }
    /** 工艺动作。 */
    @Getter @Valid @Size(max = 200)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull Line> actions;
    /** 登记工艺动作提交意图 -> 保存原始输入，空值也要验权。 */
    public void setActions(List<Line> value) {
        // 未提交的列沿用锁定原值。
        supplied.add("actions");
        actions = value;
    }
    /** 关联款号。 */
    @SerializeAsString
    @Getter @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long itemId;
    /** 登记关联款号提交意图 -> 保存原始输入，空值也要验权。 */
    public void setItemId(Long value) {
        // 未提交的列沿用锁定原值。
        supplied.add("itemId");
        itemId = value;
    }
    /** 版号。 */
    @Getter @Size(max = 48)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String patternCode;
    /** 登记版号提交意图 -> 保存原始输入，空值也要验权。 */
    public void setPatternCode(String value) {
        // 未提交的列沿用锁定原值。
        supplied.add("patternCode");
        patternCode = value;
    }
    /** 版次。 */
    @Getter @Size(max = 48)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String revision;
    /** 登记版次提交意图 -> 保存原始输入，空值也要验权。 */
    public void setRevision(String value) {
        // 未提交的列沿用锁定原值。
        supplied.add("revision");
        revision = value;
    }
    /** 版型。 */
    @Getter @Size(max = 80)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String shape;
    /** 登记版型提交意图 -> 保存原始输入，空值也要验权。 */
    public void setShape(String value) {
        // 未提交的列沿用锁定原值。
        supplied.add("shape");
        shape = value;
    }
    /** 样板文件。 */
    @SerializeAsString
    @Getter @Positive
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long paperId;
    /** 登记样板文件提交意图 -> 保存原始输入，空值也要验权。 */
    public void setPaperId(Long value) {
        // 未提交的列沿用锁定原值。
        supplied.add("paperId");
        paperId = value;
    }
    /** 部位尺码比例。 */
    @Getter @Valid @Size(max = 200)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull Line> sizes;
    /** 登记部位尺码比例提交意图 -> 保存原始输入，空值也要验权。 */
    public void setSizes(List<Line> value) {
        // 未提交的列沿用锁定原值。
        supplied.add("sizes");
        sizes = value;
    }

    /** 已有行保留稳定主键，新行不接受主键。 */
    public static class Line {
        /** 行主键。 */
        @Getter @Setter @Positive @SerializeAsString
        private Long id;
        /** 明细动态列。 */
        @Getter @Setter @Size(max = 100)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
        /** 当前请求显式提供的字段。 */
        @JsonIgnore
        private final transient Set<String> supplied = new HashSet<>();

        /** 取绑定期间登记的列名 -> 返回不可修改集合。 */
        public Set<String> supplied() {
            return Set.copyOf(supplied);
        }
        /** 工序序号。 */
        @Getter @Size(max = 80)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String sequence;
        /** 登记工序序号提交意图 -> 保存原始输入，空值也要验权。 */
        public void setSequence(String value) {
            // 未提交的列沿用锁定原值。
            supplied.add("sequence");
            sequence = value;
        }
        /** 工艺节点。 */
        @Getter @Size(max = 80)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String node;
        /** 登记工艺节点提交意图 -> 保存原始输入，空值也要验权。 */
        public void setNode(String value) {
            // 未提交的列沿用锁定原值。
            supplied.add("node");
            node = value;
        }
        /** 工序说明。 */
        @Getter @Size(max = 80)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String operation;
        /** 登记工序说明提交意图 -> 保存原始输入，空值也要验权。 */
        public void setOperation(String value) {
            // 未提交的列沿用锁定原值。
            supplied.add("operation");
            operation = value;
        }
        /** 动作。 */
        @Getter @Size(max = 80)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String motion;
        /** 登记动作提交意图 -> 保存原始输入，空值也要验权。 */
        public void setMotion(String value) {
            // 未提交的列沿用锁定原值。
            supplied.add("motion");
            motion = value;
        }
        /** 动作频次。 */
        @Getter @Digits(integer = 7, fraction = 5) @PositiveOrZero
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal frequency;
        /** 登记动作频次提交意图 -> 保存原始输入，空值也要验权。 */
        public void setFrequency(BigDecimal value) {
            // 未提交的列沿用锁定原值。
            supplied.add("frequency");
            frequency = value;
        }
        /** 单次秒数。 */
        @Getter @Digits(integer = 7, fraction = 5) @PositiveOrZero
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal seconds;
        /** 登记单次秒数提交意图 -> 保存原始输入，空值也要验权。 */
        public void setSeconds(BigDecimal value) {
            // 未提交的列沿用锁定原值。
            supplied.add("seconds");
            seconds = value;
        }
        /** 基准费率。 */
        @Getter @Digits(integer = 7, fraction = 5) @PositiveOrZero
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal rate;
        /** 登记基准费率提交意图 -> 保存原始输入，空值也要验权。 */
        public void setRate(BigDecimal value) {
            // 未提交的列沿用锁定原值。
            supplied.add("rate");
            rate = value;
        }
        /** 费率单位。 */
        @Getter @Size(max = 80)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String rateUnit;
        /** 登记费率单位提交意图 -> 保存原始输入，空值也要验权。 */
        public void setRateUnit(String value) {
            // 未提交的列沿用锁定原值。
            supplied.add("rateUnit");
            rateUnit = value;
        }
        /** 尺码。 */
        @Getter @Size(max = 80)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String sizeName;
        /** 登记尺码提交意图 -> 保存原始输入，空值也要验权。 */
        public void setSizeName(String value) {
            // 未提交的列沿用锁定原值。
            supplied.add("sizeName");
            sizeName = value;
        }
        /** 部位。 */
        @Getter @Size(max = 80)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String partName;
        /** 登记部位提交意图 -> 保存原始输入，空值也要验权。 */
        public void setPartName(String value) {
            // 未提交的列沿用锁定原值。
            supplied.add("partName");
            partName = value;
        }
        /** 尺寸（厘米）。 */
        @Getter @Digits(integer = 7, fraction = 5) @PositiveOrZero
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal measurement;
        /** 登记尺寸（厘米）提交意图 -> 保存原始输入，空值也要验权。 */
        public void setMeasurement(BigDecimal value) {
            // 未提交的列沿用锁定原值。
            supplied.add("measurement");
            measurement = value;
        }
        /** 版型比例。 */
        @Getter @Digits(integer = 7, fraction = 5) @PositiveOrZero
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private BigDecimal ratio;
        /** 登记版型比例提交意图 -> 保存原始输入，空值也要验权。 */
        public void setRatio(BigDecimal value) {
            // 未提交的列沿用锁定原值。
            supplied.add("ratio");
            ratio = value;
        }
    }

    /** 独立操作不能夹带业务字段。 */
    public record Action(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version) {}

    /** 由锁定单据内的稳定动作行定位整组，调用方不传审核状态、节点名或工价。 */
    public record NodeAction(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                             @NotNull @Positive @SerializeAsString Long lineId) {}

    /** 引用已审工艺时同时检查两个版本。 */
    public record Apply(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                        @NotNull @Positive @SerializeAsString Long bankId, @NotNull @PositiveOrZero Integer bankVersion) {}

    /** 工时复制只接收原单版本与行键。覆盖须逐行确认目标当前顺序，空选择从不表示全选。 */
    public record IeCopy(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                         @NotNull @Positive @SerializeAsString Long sourceId, @NotNull @PositiveOrZero Integer sourceVersion,
                         @NotEmpty @Size(max = 200) @SerializeElementsAsString List<@NotNull @Positive Long> lineIds,
                         @NotNull Boolean replace,
                         @NotNull @Size(max = 200) @SerializeElementsAsString List<@NotNull @Positive Long> targetLineIds) {}

    /** 换版仅提交新版本标识，其余资料由后端从锁定来源读取。 */
    public record Copy(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                       @NotBlank @Size(max = 80) String name, @Size(max = 48) String revision) {}
}
