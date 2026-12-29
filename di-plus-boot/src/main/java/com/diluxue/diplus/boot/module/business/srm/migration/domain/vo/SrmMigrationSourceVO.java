package com.diluxue.diplus.boot.module.business.srm.migration.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import lombok.Data;

/**
 * 来源可见值，信用代码仅提供尾号。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmMigration", purpose = FieldResource.Purpose.OUTPUT)
public class SrmMigrationSourceVO {

    /** 源记录编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "源记录编号", editable = false, order = 40)
    private String sourceId;

    /** 源更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "源更新时间", editable = false, order = 41)
    private LocalDateTime sourceTime;

    /** 对应记录。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "对应记录", editable = false, order = 42)
    private Long targetId;

    /** 对应档案。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "对应档案", editable = false, order = 43)
    private Long archiveId;

    /** 规范分类。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规范分类", editable = false, order = 44)
    private Long categoryId;

    /** 维护人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "维护人", editable = false, order = 45)
    private Long ownerId;

    /** 原编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原编码", editable = false, order = 46)
    private String code;

    /** 原名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原名称", editable = false, order = 47)
    private String name;

    /** 主分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主分类", editable = false, order = 48)
    private String mainName;

    /** 一级分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "一级分类", editable = false, order = 49)
    private String firstName;

    /** 主要分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主要分类", editable = false, order = 50)
    private Boolean primaryFlag;

    /** 原合作状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原合作状态", editable = false, order = 51)
    private String cooperationState;

    /** 原等级。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原等级", editable = false, order = 52)
    private String grade;

    /** 原开票标志。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原开票标志", editable = false, order = 53)
    private String invoice;

    /** 来源凭据编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源凭据编号", editable = false, order = 54)
    private String evidence;

    /** 原始分项。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原始分项", editable = false, order = 55)
    private Map<String, BigDecimal> scores;

    /** 源不可读。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "源不可读", editable = false, order = 56)
    private Boolean unreadable;

    /** 仅整档状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仅整档状态", editable = false, order = 57)
    private Boolean wholeOnly;

    /** 外部档案编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部档案编号", editable = false, order = 58)
    private String erpId;

    /** 信用代码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "信用代码", editable = false, order = 59)
    private String creditCode;

    /** 原采购单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原采购单位", editable = false, order = 60)
    private String purchaseUnitText;

    /** 分类别名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类别名", editable = false, order = 61)
    private String categoryAlias;
}
