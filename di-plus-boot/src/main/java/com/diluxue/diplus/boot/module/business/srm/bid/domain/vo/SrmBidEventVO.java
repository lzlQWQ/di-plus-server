package com.diluxue.diplus.boot.module.business.srm.bid.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.bid.constant.SrmBidEnum;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 内部询价 · 审批及变更记录返回字段。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmBid", name = "内部询价", purpose = FieldResource.Purpose.OUTPUT)
public class SrmBidEventVO {
    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 需求行。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "lineId")
    private Long lineId;
    /** 事件类型。见 {@link SrmBidEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "事件类型", editable = false, order = 61)
    private String action;
    /** 所选报价。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所选报价", editable = true, order = 62)
    private Long quoteId;
    /** 原中标报价。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原中标报价", editable = false, order = 63)
    private Long oldQuoteId;
    /** 原申请。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原申请", editable = false, order = 64)
    private Long requestId;
    /** 申请人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请人", editable = false, order = 65)
    private Long applicantId;
    /** 审批负责人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "approverId")
    private Long approverId;
    /** 原因或意见。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "reason")
    private String reason;
    /** 报价截止时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "deadline")
    private LocalDateTime deadline;
    /** 风险确认。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "confirmed")
    private Boolean confirmed;
    /** 采购价草稿。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "pricingId")
    private Long pricingId;
    /** 外协加工单。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "cooperationId")
    private Long cooperationId;
    /** 分配记录。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "assignmentId")
    private Long assignmentId;
    /** 经办人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private Long createBy;
    /** 经办人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;
    /** 经办时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createTime")
    private LocalDateTime createTime;
    /** 当前人可审。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "当前人可审", editable = false, order = 66)
    private Boolean canApprove;
    /** 审批结论。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审批结论", editable = true, order = 67)
    private Boolean approved;
    /** 待办负责人显示姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "approverId")
    private String approverName;
    /** 申请人显示姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "applicantId")
    private String applicantName;
}
