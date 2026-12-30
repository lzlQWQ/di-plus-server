package com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 显式补丁区分未提交和清空，不允许客户端写审批、来源快照和计算结果。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
public class TradeFeeUpdateDTO {
    /** 更新定位。 */
    @Positive
    @SerializeAsString
    private Long id;
    /** 编辑并发版本。 */
    @PositiveOrZero
    private Integer version;
    /** 新增引用的来源版本。 */
    @PositiveOrZero
    private Integer sourceVersion;
    /** 同一销售出库单下的多条货品行，与单行引用互斥。 */
    @Size(min = 2, max = 50)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeElementsAsString
    private List<@NotNull @Positive Long> sourceLineIds;
    /** 新建提交全部来源，编辑只提交有改动的行。与单行、同价合票、进口费用分摊互斥。 */
    @Size(min = 1, max = 50)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@Valid @NotNull InvoiceItem> invoiceItems;

    /** 来源单、版本和币种只在新建时复核。数量、单价、客户和行金额始终由服务端确定。 */
    public record InvoiceItem(@SerializeAsString @Positive Long sourceId,
                              @SerializeAsString @NotNull @Positive Long sourceLineId,
                              @PositiveOrZero Integer sourceVersion, @Size(max = 48) String currencyCode,
                              @AuditField(policy = AuditFieldPolicy.IGNORE)
                              @Positive @Digits(integer = 12, fraction = 6) BigDecimal declarePrice,
                              @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 500) String remark) {
        /** 明细拒绝非白名单字段，即使客户端回传的计算结果恰好正确。 */
        @JsonAnySetter
        public void reject(String key, Object value) {
            // 异常中不回显客户端内容。
            throw new IllegalArgumentException("分行开票包含不可提交字段");
        }
    }

    /** 缺省保留，空数组移除全部凭据。 */
    @Size(max = 10)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeElementsAsString
    private List<@NotNull @Positive Long> attachments;
    /** 一次新建各入库批次费用单，明细不可由客户端指定分摊金额。 */
    @Size(min = 2, max = 50)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@Valid @NotNull Allocation> allocations;

    /** 入库批次按立方米分摊，原单版本参与保存时的锁后核验。 */
    public record Allocation(@SerializeAsString @NotNull @Positive Long sourceId, @NotNull @PositiveOrZero Integer sourceVersion,
                             @NotNull @Positive @Digits(integer = 12, fraction = 6) BigDecimal volume) {}

    /** 已授权动态字段补丁。 */
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
    /** 严格按业务白名单处理，禁止输出原始内容。 */
    @JsonIgnore
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private final Map<String,String> values = new LinkedHashMap<>();

    /** 记录实际提交键 -> 保存时逐一检查新增或修改权。 */
    @JsonAnySetter
    public void put(String key, String value) {
        // 保留空值以支持清空。
        values.put(key, value);
    }

    /** 状态动作与财务目标参数。退回和转费按动作独立校验。 */
    public record Review(@NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version,
            @AuditField(policy=AuditFieldPolicy.IGNORE) @Size(max=300) String reason,
            @Positive Long partnerId, @Positive Long currencyId, @Positive Long subjectId,
            @AuditField(policy=AuditFieldPolicy.IGNORE) @Positive @Digits(integer=8,fraction=6) BigDecimal exchangeRate) {}
}
