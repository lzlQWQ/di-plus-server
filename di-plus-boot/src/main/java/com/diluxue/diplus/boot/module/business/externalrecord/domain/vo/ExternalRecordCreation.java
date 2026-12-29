package com.diluxue.diplus.boot.module.business.externalrecord.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * 外部已办记录的独立新增授权目录。
 *
 * @author lzl
 * @since 2026/12/30
 */
@Data
@FieldResource(value = "externalRecordCreate", purpose = FieldResource.Purpose.OUTPUT, name = "外部已办记录·新增")
public class ExternalRecordCreation {

    /** 来源记录唯一键。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源记录唯一键", editable = true, order = 5)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String externalId;

    /** 来源版本。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源版本", editable = true, order = 6)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long sourceVersion;

    /** 来源单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单号", editable = true, order = 7)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String docNo;

    /** 来源标题。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源标题", editable = true, order = 8)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String title;

    /** 来源办结时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源办结时间", editable = true, order = 9)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime completedAt;

    /** 关联单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联单号", editable = true, order = 10)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String referenceNo;

    /** 来源项目明细。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源项目明细", editable = true, order = 18)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ExternalRecordLine> lines;

    /** 来源行号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源行号", editable = true, order = 19)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String lineNo;

    /** 项目编码或款号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "项目编码或款号", editable = true, order = 20)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String itemCode;

    /** 来源数量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源数量", editable = true, order = 21)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String quantity;

    /** 来源单位。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单位", editable = true, order = 22)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String unit;

    /** 关联来源行号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关联来源行号", editable = true, order = 23)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String referenceLineNo;
}
