package com.diluxue.diplus.boot.module.business.srm.migration.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationObject;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationSource;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationState;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 迁移批次，随业务公司数据库隔离。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "partner_srm_migration", autoResultMap = true)
public class SrmMigrationEntity extends BaseEntity {

    /** 批次主键。 */
    @SerializeAsString
    @TableId
    private Long id;

    /** 来源批次号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String batchNo;

    /** 源系统，见 {@link MigrationSource}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private MigrationSource sourceSystem;

    /** 对象类型，见 {@link MigrationObject}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private MigrationObject objectType;

    /** 模板版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String templateVersion;

    /** 增量截止点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime cutoffTime;

    /** 处理状态，见 {@link MigrationState}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private MigrationState state;

    /** 源记录数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer totalCount;

    /** 成功数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer successCount;

    /** 跳过数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer skipCount;

    /** 异常数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer failCount;

    /** 登记部门。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long departmentId;

    /** 批次请求内容摘要。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String requestDigest;

    /** 预检版本。 */
    @Version
    private Integer version;
}
