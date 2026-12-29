package com.diluxue.diplus.boot.module.business.finance.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 往来流水与余额只读投影，所有金额按原流水精度计算。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "financeLedger", purpose = FieldResource.Purpose.OUTPUT, name = "往来台账与季度对账")
public class FinanceLedgerVO {
    /** 扩展备注继承记账流水范围，动态列由统一服务按当前查看权裁剪。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private ReportNotes.Value note;

    /** 行定位标识。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String id;

    /** 明细原单主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long documentId;

    /** 原单可见动态字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 往来方向。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来方向", editable = false, order = 1)
    private Boolean payable;

    /** 往来类型，见 {@link FinanceKind.Partner}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来类型", editable = false, order = 2)
    private String partnerType;

    /** 往来单位定位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位定位", editable = false, order = 3)
    private Long partnerId;

    /** 往来单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 4)
    private String partnerName;

    /** 币种。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = false, order = 5)
    private String currencyCode;

    /** 季度。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "季度", editable = false, order = 6)
    private String quarter;

    /** 来源类型，见 {@link FinanceKind}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类型", editable = false, order = 7)
    private String kind;

    /** 财务单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财务单号", editable = false, order = 8)
    private String number;

    /** 业务日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = false, order = 9)
    private LocalDate date;

    /** 记账动作，见 {@link FinanceKind.Status}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "记账动作", editable = false, order = 10)
    private String eventType;

    /** 记账时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "记账时间", editable = false, order = 11)
    private LocalDateTime entryTime;

    /** 期初余额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(type = "string")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "期初余额", editable = false, order = 12)
    private BigDecimal opening;

    /** 增加额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(type = "string")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "增加额", editable = false, order = 13)
    private BigDecimal increase;

    /** 减少额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(type = "string")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "减少额", editable = false, order = 14)
    private BigDecimal decrease;

    /** 发生净额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(type = "string")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发生净额", editable = false, order = 15)
    private BigDecimal net;

    /** 期末余额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(type = "string")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "期末余额", editable = false, order = 16)
    private BigDecimal closing;

    /** 本币期初余额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(type = "string")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币期初余额", editable = false, order = 17)
    private BigDecimal baseOpening;

    /** 本币增加额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(type = "string")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币增加额", editable = false, order = 18)
    private BigDecimal baseIncrease;

    /** 本币减少额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(type = "string")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币减少额", editable = false, order = 19)
    private BigDecimal baseDecrease;

    /** 本币发生净额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(type = "string")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币发生净额", editable = false, order = 20)
    private BigDecimal baseNet;

    /** 本币期末余额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(type = "string")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本币期末余额", editable = false, order = 21)
    private BigDecimal baseClosing;

    /** 流水笔数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "流水笔数", editable = false, order = 22)
    private Integer entries;

    /** 过账季节。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "过账季节", editable = false, order = 23)
    private String season;

    /** 已结抵扣额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(type = "string")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已结抵扣额", editable = false, order = 24)
    private BigDecimal settledAmount;

    /** 指定时点或当前的未结额。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(type = "string")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "未结额", editable = false, order = 25)
    private BigDecimal unsettledAmount;
}
