package com.diluxue.diplus.boot.module.business.material.pricing.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.Valid;
import java.time.LocalDate;
import jakarta.validation.constraints.*;
import java.util.List;
import lombok.Data;

/** 按已审原单引价。 */
@Data
public class MaterialPricingImportDTO {
    /** 只接受原单固定类型。 */
    @NotBlank
    @Pattern(regexp = "PRODUCTION_ORDER|FABRIC_REQUISITION|ACCESSORY_REQUISITION|FABRIC_PURCHASE|ACCESSORY_PURCHASE")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String kind;
    /** 原单号按类型精确匹配。 */
    @NotEmpty
    @Size(max = 20)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotBlank @Size(max = 64) String> orderNos;
    /** 旧调用省略该字段时仍按整单办理。显式空值和空列表不能扩大到所有行。 */
    @Valid
    @Size(min = 1, max = 100)
    @JsonSetter(nulls = Nulls.FAIL)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull SourceRow> rows;

    /** 同时校验原单、明细归属与浏览时的单头版本。价格、币种和物料只能从原单读取。 */
    @Data
    public static class SourceRow {
        /** 来源单据主键。 */
        @SerializeAsString
        @NotNull
        @Positive
        private Long orderId;
        /** 生产订单 BOM 行或申购、采购明细主键。 */
        @SerializeAsString
        @NotNull
        @Positive
        private Long lineId;
        /** 查看原单详情时的单据版本。 */
        @NotNull
        @PositiveOrZero
        private Integer version;
    }
    /** 目标供应商。 */
    @NotNull
    @Positive
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long supplierId;
    /** 生效日。 */
    @NotNull
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate validFrom;
}
