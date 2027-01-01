package com.diluxue.diplus.boot.module.business.finance.importbill.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 单头只提交修改项。明细按原版本整组替换，不能通过传入展示值、计算金额或状态改写来源。
 * @author DiPlus
 * @since 2026/12/31
 */
@Getter
@Setter
public class ImportBillUpdateDTO {
    /** 编辑定位。 */
    @SerializeAsString
    @Positive
    private Long id;
    /** 编辑期望版本。 */
    @PositiveOrZero
    private Integer version;
    /** 未提交时保留原报关与装箱资料。 */
    @JsonSetter(nulls = Nulls.FAIL)
    @Size(min = 1, max = 50)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Valid Line> lines;
    /** 动态字段由页面设计服务校验。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
    /** 区分未提交和显式清空。 */
    @JsonIgnore
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private final Map<String,String> values = new LinkedHashMap<>();

    /** 交由业务服务按真实提交字段核原单查看权和对应阶段写权。 */
    @JsonAnySetter
    public void put(String key, String value) {
        values.put(key, value);
    }

    /** 采购入库来源与独立申报资料。 */
    public record Line(@SerializeAsString @NotNull @Positive Long sourceId, @NotNull @PositiveOrZero Integer sourceVersion,
                       @NotBlank @Size(max = 48) String customsCode, @NotBlank @Size(max = 160) String customsName,
                       @NotBlank @Size(max = 30) String reportUnit,
                       @NotNull @Positive @Digits(integer = 12, fraction = 6) BigDecimal declareQty,
                       @NotNull @Pattern(regexp = "[A-Z]{3}") String declareCurrency,
                       @NotNull @PositiveOrZero @Digits(integer = 12, fraction = 6) BigDecimal declarePrice,
                       @NotNull @Size(max = 50) List<@NotNull @Valid Packing> packing) {
        /** 禁止客户端混入供应商、入库数量、申报金额等来源值。 */
        @JsonAnySetter
        public void reject(String key, Object value) {
            throw new IllegalArgumentException("进口报关行包含不可提交的字段");
        }
    }

    /** 同一入库批次可拆箱，一行仅表示该批次在单个箱中的体积和重量。 */
    public record Packing(@NotBlank @Size(max = 64) String containerNo, @Size(max = 64) String blNo,
                          @NotNull @Positive Integer boxQty, @NotNull @Positive @Digits(integer = 12, fraction = 6) BigDecimal volume,
                          @PositiveOrZero @Digits(integer = 12, fraction = 6) BigDecimal grossWeight,
                          @PositiveOrZero @Digits(integer = 12, fraction = 6) BigDecimal netWeight) {
        /** 不接受客户端指定行序、关联单据或分摊结果。 */
        @JsonAnySetter
        public void reject(String key, Object value) {
            throw new IllegalArgumentException("进口装箱行包含不可提交的字段");
        }
    }

    /** 审核、反审和作废只允许提交主键及版本。 */
    public record Review(@SerializeAsString @NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version) {
        /** 操作由权限绑定的接口决定。 */
        @JsonAnySetter
        public void reject(String key, Object value) {
            throw new IllegalArgumentException("进口单操作参数无效");
        }
    }

    /** 转费用仅接收项目、总额和目标扩展值，分摊批次与体积由单据生成。 */
    public record Charge(@SerializeAsString @NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version,
                         @SerializeAsString @NotNull @Positive Long feeId,
                         @AuditField(policy = AuditFieldPolicy.IGNORE)
                         @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal feeAmount,
                         @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String,List<String>> extensions) {
        /** 禁止指定其他来源或绕过原费用流程直接改写状态。 */
        @JsonAnySetter
        public void reject(String key, Object value) {
            throw new IllegalArgumentException("转进口费用包含不可提交的字段");
        }
    }
}
