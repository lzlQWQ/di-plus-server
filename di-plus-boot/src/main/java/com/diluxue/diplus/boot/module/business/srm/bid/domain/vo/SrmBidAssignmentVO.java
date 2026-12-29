package com.diluxue.diplus.boot.module.business.srm.bid.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 内部询价 · 分配记录返回字段。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmBid", name = "内部询价", purpose = FieldResource.Purpose.OUTPUT)
public class SrmBidAssignmentVO {
    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 需求行。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "需求行", editable = false, order = 38)
    private Long lineId;
    /** 供方。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供方", editable = true, order = 39)
    private Long archiveId;
    /** 轮次。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "roundNo")
    private Integer roundNo;
    /** 撤回标记。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "撤回标记", editable = false, order = 40)
    private Boolean withdrawn;
    /** 原因或意见。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原因或意见", editable = true, order = 41)
    private String reason;
    /** 风险确认。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "风险确认", editable = true, order = 42)
    private Boolean confirmed;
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
    /** 供方名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "archiveId")
    private String archiveName;
}
