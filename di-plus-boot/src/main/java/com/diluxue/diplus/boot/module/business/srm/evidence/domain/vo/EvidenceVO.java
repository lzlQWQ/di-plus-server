package com.diluxue.diplus.boot.module.business.srm.evidence.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.evidence.constant.EvidenceKind;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * 受控联查摘要。不可计算的样本不补零。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmEvidence", name = "评分证据", purpose = FieldResource.Purpose.OUTPUT)
public class EvidenceVO {
    /** 证据分组，见 {@link EvidenceKind}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String kind;

    /** 固定分组标题。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String title;

    /** 本次查证截止时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本次查证截止时间", editable = false, order = 1)
    private LocalDateTime cutoff;

    /** 有效样本数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "有效样本数", editable = false, order = 2)
    private Integer sampleCount;

    /** 统计结果。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "统计结果", editable = false, order = 3)
    private String summary;

    /** 剔除理由与统计口径。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "剔除理由与统计口径", editable = false, order = 4)
    private String exclusion;

    /** 证据明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "证据明细", editable = false, order = 5)
    private List<EvidenceRowVO> rows;
}
