package com.diluxue.diplus.boot.module.business.srm.migration.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationObject;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationSource;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationState;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 迁移清单及来源核对明细。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmMigration", purpose = FieldResource.Purpose.OUTPUT, name = "供应商迁移及异常")
public class SrmMigrationVO implements PageDesignService.Row {

    /** 批次主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 预检版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 来源批次号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次号", editable = false, order = 3)
    private String batchNo;

    /** 源系统，见 {@link MigrationSource}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "源系统", editable = false, order = 4)
    private MigrationSource sourceSystem;

    /** 对象类型，见 {@link MigrationObject}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "对象类型", editable = false, order = 5)
    private MigrationObject objectType;

    /** 模板版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "模板版本", editable = false, order = 6)
    private String templateVersion;

    /** 增量截止点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "增量截止点", editable = false, order = 7)
    private LocalDateTime cutoffTime;

    /** 处理状态，见 {@link MigrationState}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "处理状态", editable = false, order = 8)
    private MigrationState state;

    /** 源记录数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "源记录数", editable = false, order = 9)
    private Integer totalCount;

    /** 成功数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成功数", editable = false, order = 10)
    private Integer successCount;

    /** 跳过数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "跳过数", editable = false, order = 11)
    private Integer skipCount;

    /** 异常数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "异常数", editable = false, order = 12)
    private Integer failCount;

    /** 登记时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "登记时间", editable = false, order = 13)
    private LocalDateTime createTime;

    /** 公司动态字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 源记录。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "源记录", editable = false, order = 15)
    private List<SrmMigrationLineVO> lines;

    /** 独立来源登记权限，只允许在首次提交时写入。 */
    @FieldResource(value = "srmMigrationCreate", purpose = FieldResource.Purpose.OUTPUT, name = "供应商迁移·登记")
    public static class Creation {
        /** 来源批次号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源批次号", editable = true, order = 1)
        private Boolean batchNo;

        /** 源系统。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "源系统", editable = true, order = 2)
        private Boolean sourceSystem;

        /** 对象类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "对象类型", editable = true, order = 3)
        private Boolean objectType;

        /** 模板版本。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "模板版本", editable = true, order = 4)
        private Boolean templateVersion;

        /** 增量截止点。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "增量截止点", editable = true, order = 5)
        private Boolean cutoffTime;

        /** 源记录。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "源记录", editable = true, order = 6)
        private Boolean lines;

        /** 源记录编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "源记录编号", editable = true, order = 7)
        private Boolean sourceId;

        /** 源更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "源更新时间", editable = true, order = 8)
        private Boolean sourceTime;

        /** 对应记录。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "对应记录", editable = true, order = 9)
        private Boolean targetId;

        /** 对应档案。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "对应档案", editable = true, order = 10)
        private Boolean archiveId;

        /** 规范分类。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规范分类", editable = true, order = 11)
        private Boolean categoryId;

        /** 维护人。 */
        @SerializeAsString
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "维护人", editable = true, order = 12)
        private Boolean ownerId;

        /** 原编码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原编码", editable = true, order = 13)
        private Boolean code;

        /** 原名称。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原名称", editable = true, order = 14)
        private Boolean name;

        /** 主分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主分类", editable = true, order = 15)
        private Boolean mainName;

        /** 一级分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "一级分类", editable = true, order = 16)
        private Boolean firstName;

        /** 主要分类。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主要分类", editable = true, order = 17)
        private Boolean primaryFlag;

        /** 原合作状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原合作状态", editable = true, order = 18)
        private Boolean cooperationState;

        /** 原等级。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原等级", editable = true, order = 19)
        private Boolean grade;

        /** 原开票标志。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原开票标志", editable = true, order = 20)
        private Boolean invoice;

        /** 来源凭据编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源凭据编号", editable = true, order = 21)
        private Boolean evidence;

        /** 原始分项。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原始分项", editable = true, order = 22)
        private Boolean scores;

        /** 源不可读。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "源不可读", editable = true, order = 23)
        private Boolean unreadable;

        /** 仅整档状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仅整档状态", editable = true, order = 24)
        private Boolean wholeOnly;

        /** 外部档案编号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外部档案编号", editable = true, order = 25)
        private Boolean erpId;

        /** 信用代码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "信用代码", editable = true, order = 26)
        private Boolean creditCode;

        /** 原采购单位。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原采购单位", editable = true, order = 27)
        private Boolean purchaseUnitText;

        /** 分类别名。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类别名", editable = true, order = 28)
        private Boolean categoryAlias;
    }
}
