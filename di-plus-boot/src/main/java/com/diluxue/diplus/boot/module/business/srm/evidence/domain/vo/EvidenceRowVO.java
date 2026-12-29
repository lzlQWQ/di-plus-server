package com.diluxue.diplus.boot.module.business.srm.evidence.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.time.LocalDate;
import lombok.Data;

/**
 * 不同类别的证据行，原单据及所属列授权在投影前独立核验。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmEvidence", name = "评分证据", purpose = FieldResource.Purpose.OUTPUT)
public class EvidenceRowVO {
    /** 稳定业务行键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 来源类别。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源类别", editable = false, order = 6)
    private String source;

    /** 供客户端选择原单入口的类别编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "source")
    private String sourceKind;

    /** 原单主键，随单号授权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sourceNo")
    private Long sourceId;

    /** 来源单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单号", editable = false, order = 7)
    private String sourceNo;

    /** 业务日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = false, order = 8)
    private LocalDate businessDate;

    /** 物料名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料名称", editable = false, order = 9)
    private String itemName;

    /** 查证内容。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "查证内容", editable = false, order = 10)
    private String detail;
}
