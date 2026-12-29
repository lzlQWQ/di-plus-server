package com.diluxue.diplus.boot.module.business.externalrecord.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;

/**
 * 外部已办明细的授权展示列。
 *
 * @author lzl
 * @since 2026/12/30
 */
@Data
@FieldResource(value = "externalRecord", purpose = FieldResource.Purpose.OUTPUT)
public class ExternalRecordLineVO {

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
