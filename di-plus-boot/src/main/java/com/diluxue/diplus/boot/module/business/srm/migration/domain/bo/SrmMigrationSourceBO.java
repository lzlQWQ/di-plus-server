package com.diluxue.diplus.boot.module.business.srm.migration.domain.bo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.Data;

/**
 * 迁移原始记录，持久化与网页输出授权隔离。
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class SrmMigrationSourceBO {

    /** 源记录编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sourceId;

    /** 源更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime sourceTime;

    /** 对应记录。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long targetId;

    /** 对应档案。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long archiveId;

    /** 规范分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long categoryId;

    /** 维护人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long ownerId;

    /** 原编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String code;

    /** 原名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String name;

    /** 主分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String mainName;

    /** 一级分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String firstName;

    /** 主要分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean primaryFlag;

    /** 原合作状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String cooperationState;

    /** 原等级。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String grade;

    /** 原开票标志。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String invoice;

    /** 来源凭据编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String evidence;

    /** 原始分项。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, BigDecimal> scores;

    /** 源不可读。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean unreadable;

    /** 仅整档状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean wholeOnly;

    /** 外部档案编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String erpId;

    /** 信用代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String creditCode;

    /** 原采购单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String purchaseUnitText;

    /** 分类别名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String categoryAlias;
}
