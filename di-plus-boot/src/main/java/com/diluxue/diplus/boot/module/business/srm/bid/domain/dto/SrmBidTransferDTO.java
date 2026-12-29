package com.diluxue.diplus.boot.module.business.srm.bid.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 内部询价 · 关联外协或转价。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
public class SrmBidTransferDTO {
    /** 主键。 */
    @SerializeAsString
    @NotNull
    @Positive
    private Long id;
    /** 并发版本。 */
    @NotNull
    @PositiveOrZero
    private Integer version;
    /** 需求行。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Positive
    private Long lineId;
    /** 风险确认。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    private Boolean confirmed;
    /** 外协加工单。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    private Long cooperationId;
    /** 物料。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    private Long materialId;
    /** 规格。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 128)
    private String spec;
    /** 最小适用量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @PositiveOrZero
    @Digits(integer = 12, fraction = 8)
    private BigDecimal minQty;
    /** 最大适用量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive
    @Digits(integer = 12, fraction = 8)
    private BigDecimal maxQty;
    /** 价格起始日。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate validFrom;
    /** 价格截止日。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate validTo;
    /** 单价含税。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean taxIncluded;
    /** 扩展值。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
}
