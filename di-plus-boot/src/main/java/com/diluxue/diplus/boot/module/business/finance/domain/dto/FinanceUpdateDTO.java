package com.diluxue.diplus.boot.module.business.finance.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.*;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import java.util.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 只有明确提交的键进入变更集，字段类型与授权按入口独立校验。
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
public class FinanceUpdateDTO {
    /** 更新时的单据与读取版本。 */
    @Positive
    @SerializeAsString
    private Long id;
    /** 原单版本，仅编辑使用。 */
    @PositiveOrZero
    private Integer version;
    /** 新增预收时从待收来源选取，已保存不可换绑。 */
    @Positive @SerializeAsString
    private Long advanceSalesId;
    /** 生成时复核销售单版本，不能由保存方推测。 */
    @PositiveOrZero
    private Integer advanceSalesVersion;
    /** 从待预收池选取的额度版本，追加后续期次必须提交，人工预收不填。 */
    @PositiveOrZero
    private Integer advancePoolVersion;
    /** 客户外部合同编号，空值表示本次未提交。 */
    @Size(max = 80)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String contractNo;
    /** 缺省保留原明细，提交时要求完整的可见行键。 */
    @Size(min=1,max=500)
    private List<@NotNull @Valid Item> lines;
    /** 单头动态值走设计模块存储。 */
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
    /** 金额和关联档案等受控值永不作为原始请求记入日志。 */
    @JsonIgnore
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private final Map<String,String> values = new LinkedHashMap<>();

    /** 接收单头键值 -> 保留空字符串与缺键的区别。 */
    @JsonAnySetter
    public void put(String key, String value) {
        values.put(key, value);
    }

    /** 独立行键，避免按显示顺序回写无权字段。 */
    @Schema(description = "明细需填 subjectId 和非零 amount。异常费用正数增加应付，负数减少应付，异常费用及调账须逐行填写 reason。预收、预付与收付款只允许正数。对账、预付或收付款的新增行及更换来源需要 sourceType、sourceId 和整数 sourceVersion。")
    @Getter
    @Setter
    public static class Item {
        /** 原明细主键，新增行为空。 */
        @Positive
        @SerializeAsString
        private Long id;
        /** 选单时读取的来源版本。 */
        @PositiveOrZero
        private Integer sourceVersion;
        /** 按稳定行键提交的动态列。 */
        @AuditField(policy=AuditFieldPolicy.IGNORE)
        private Map<String,List<String>> rowExtensions;
        /** 实际提交的明细字段名与文本值。 */
        @JsonIgnore
        @AuditField(policy=AuditFieldPolicy.IGNORE)
        private final Map<String,String> values = new LinkedHashMap<>();

        /** 记录指定行的键值 -> 留待合并到原行前进行权限校验。 */
        @JsonAnySetter
        public void put(String key, String value) {
            values.put(key, value);
        }
    }

    /** 核销草稿，修改时不得改变关联关系，未传可选字段保持原值。 */
    public record Match(
            @Positive Long id, @PositiveOrZero Integer version,
            @Positive @NotNull Long sourceId, @PositiveOrZero @NotNull Integer sourceVersion,
            @Positive @NotNull Long targetId, @PositiveOrZero @NotNull Integer targetVersion,
            @AuditField(policy=AuditFieldPolicy.IGNORE) @Positive @Digits(integer=15,fraction=2) java.math.BigDecimal amount,
            @AuditField(policy=AuditFieldPolicy.IGNORE) @Size(max=500) String remark) {}

    /** 同动作整批推进，付款申请可带到期日。 */
    public record Review(@NotEmpty @Size(max = 100) List<@Valid @NotNull Transition> items,
                         LocalDate dueDate) {}

    /** 每张发票的号码和正数原币金额，分票不允许号码内再使用分隔符。 */
    public record InvoicePart(
            @AuditField(policy = AuditFieldPolicy.IGNORE) @NotBlank @Size(max = 64)
            @Pattern(regexp = "[^、\\p{Cc}]+", message = "分票号码不能包含顿号或控制字符") String invoiceNo,
            @AuditField(policy = AuditFieldPolicy.IGNORE) @NotNull @Positive @Digits(integer = 15, fraction = 2)
            BigDecimal invoiceAmount) {}

    /** 单票号码与金额同时提供或清空。分票只传 invoiceParts。 */
    public record Invoice(@NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(max = 64) String invoiceNo,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) @Positive @Digits(integer = 15, fraction = 2)
                          BigDecimal invoiceAmount,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) @Size(min = 2, max = 20)
                          List<@Valid @NotNull InvoicePart> invoiceParts) {
        /** 兼容单票调用方。 */
        public Invoice(Long id, Integer version, String invoiceNo, BigDecimal invoiceAmount) {
            this(id, version, invoiceNo, invoiceAmount, null);
        }
    }

    /** 只接受已保存的原行，金额仅调价时可传。 */
    public record Price(@NotNull @Positive Long id, @AuditField(policy = AuditFieldPolicy.IGNORE)
                        @Digits(integer = 12, fraction = 2) BigDecimal amount) {}

    /** 明细确认及调价独立于草稿整单编辑。 */
    public record Details(@NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version,
                          @NotEmpty @Size(max = 500) List<@NotNull @Valid Price> lines) {}

    /** 专用操作仅接收标识和版本。 */
    public record Transition(@Positive @NotNull Long id, @NotNull @PositiveOrZero Integer version) {}
}
