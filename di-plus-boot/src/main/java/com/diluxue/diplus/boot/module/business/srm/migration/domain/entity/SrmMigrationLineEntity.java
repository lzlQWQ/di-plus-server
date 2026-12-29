package com.diluxue.diplus.boot.module.business.srm.migration.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationObject;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationResult;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationSource;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.bo.SrmMigrationSourceBO;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 迁移记录原值、比对与处理结果，按批次继承访问范围。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_srm_migration_line", autoResultMap = true)
public class SrmMigrationLineEntity extends BaseEntity {

    /** 明细主键。 */
    @SerializeAsString
    @TableId
    private Long id;

    /** 所属批次。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long batchId;

    /** 来源行号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer lineNo;

    /** 行结果，见 {@link MigrationResult}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private MigrationResult result;

    /** 核对差异。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String difference;

    /** 跳过原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String reason;

    /** 待同步。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean pendingSync;

    /** 核准开票能力。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String invoiceAbility;

    /** 源系统，见 {@link MigrationSource}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private MigrationSource sourceSystem;

    /** 对象类型，见 {@link MigrationObject}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private MigrationObject objectType;

    /** 源记录编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sourceId;

    /** 源更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime sourceTime;

    /** 预检原始资料。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private SrmMigrationSourceBO source;

    /** 成功标记，仅确认成功后为真。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean accepted;

    /** 核对后的映射目标。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long resolvedId;

    /** 预检时的目标版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer targetVersion;
}
