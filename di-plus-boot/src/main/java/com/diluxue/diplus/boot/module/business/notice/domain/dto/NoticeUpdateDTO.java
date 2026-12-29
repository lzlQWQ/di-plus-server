package com.diluxue.diplus.boot.module.business.notice.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 领料通知草稿，提交键按入口分别核对新增和修改权限。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
public class NoticeUpdateDTO {
    /** 编辑时定位单头，新建由后端生成。 */
    @Positive
    @SerializeAsString
    private Long id;
    /** 编辑时携带读取版本，防止覆盖并行流转。 */
    @PositiveOrZero
    private Integer version;
    /** 仅整组提交时处理明细增删，未提交时保留原行。 */
    @Size(min = 1, max = 500)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Valid Item> lines;
    /** 单头扩展字段，沿用页面设计校验。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 仅包含明确提交的单头字段，保留显式清空。 */
    @JsonIgnore
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private final Map<String, String> values = new LinkedHashMap<>();

    /** 绑定单头键值 -> 保留提交痕迹用于白名单与字段权限复核。 */
    @JsonAnySetter
    public void put(String key, String value) {
        // 服务端按原单与所提交的键合并，省略字段不进入变更集。
        values.put(key, value);
    }

    /**
     * 需求行的来源键、数量、备注及明细动态列。
     *
     * @author DiPlus
     * @since 2026/12/28
     */
    @Getter
    @Setter
    public static class Item {
        /** 编辑时的稳定行键，须属于同一单头。 */
        @Positive
        @SerializeAsString
        private Long id;
        /** 明细动态字段的独立写入值。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
        /** 仅包含明确提交的明细标量字段。 */
        @JsonIgnore
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private final Map<String, String> values = new LinkedHashMap<>();

        /** 绑定行键值 -> 交由通知服务核对原行和列权限。 */
        @JsonAnySetter
        public void put(String key, String value) {
            // 明细权限与单头字段不同，按行独立保存写入痕迹。
            values.put(key, value);
        }
    }

    /**
     * 单次批次指派，同一需求可使用多批配足。
     *
     * @author DiPlus
     * @since 2026/12/28
     */
    public record Allocation(@NotNull @Positive @SerializeAsString Long lineId,
                             @NotNull @Positive @SerializeAsString Long lotId,
                             @NotNull @Positive @Digits(integer = 16, fraction = 8) BigDecimal quantity,
                             @Size(max = 64) String dyeLot, @Size(max = 64) String caseCode,
                             @Size(max = 64) String groupCode, @Size(max = 64) String rollCode,
                             @Size(max = 64) String frameCode, @Size(max = 64) String scanCode) {
        /** 自动配库只携带库存关联 -> 不推断现场分框或扫码信息。 */
        public Allocation(Long lineId, Long lotId, BigDecimal quantity) {
            this(lineId, lotId, quantity, null, null, null, null, null, null);
        }
    }

    /** 实盘余量允许为零，按已转出批次归并。 */
    public record Residue(@NotNull @Positive @SerializeAsString Long lotId,
                          @NotNull @PositiveOrZero @Digits(integer = 16, fraction = 8) BigDecimal quantity) {}

    /**
     * 流转以当前单据版本为准，配库未传明细时由系统自动分配。
     *
     * @author DiPlus
     * @since 2026/12/28
     */
    public record Transition(@NotNull @Positive @SerializeAsString Long id,
                             @NotNull @PositiveOrZero Integer version,
                             @AuditField(policy = AuditFieldPolicy.IGNORE)
                             @Size(min = 1, max = 2000) List<@NotNull @Valid Allocation> allocations,
                             @Positive @SerializeAsString Long splitLineId,
                             @Positive @Digits(integer = 16, fraction = 8) BigDecimal splitQuantity,
                             java.time.LocalDate planDate,
                             @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 200) String forceReason,
                             @AuditField(policy = AuditFieldPolicy.IGNORE)
                             @Size(min = 1, max = 500) List<@NotNull @Valid Residue> residues) {
        /** 原整单流转入口 -> 不携带额外操作字段。 */
        public Transition(Long id, Integer version, List<Allocation> allocations) {
            this(id, version, allocations, null, null, null, null, null);
        }
    }
}
