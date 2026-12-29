package com.diluxue.diplus.boot.module.business.srm.migration.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationResult;
import lombok.Data;

/**
 * 按批次授权的差异行。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmMigration", purpose = FieldResource.Purpose.OUTPUT)
public class SrmMigrationLineVO {

    /** 行主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 来源行号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源行号", editable = false, order = 22)
    private Integer lineNo;

    /** 行结果，见 {@link MigrationResult}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行结果", editable = false, order = 23)
    private MigrationResult result;

    /** 核对差异。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核对差异", editable = false, order = 24)
    private String difference;

    /** 跳过原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "跳过原因", editable = true, order = 25)
    private String reason;

    /** 待同步。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待同步", editable = false, order = 26)
    private Boolean pendingSync;

    /** 核准开票能力。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "核准开票能力", editable = false, order = 27)
    private String invoiceAbility;

    /** 授权后的来源投影。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private SrmMigrationSourceVO source;
}
