package com.diluxue.diplus.boot.module.business.externalrecord.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 外部已办记录，与本地单据分开保存。
 *
 * @author lzl
 * @since 2026/12/30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "open_external_record", autoResultMap = true)
public class ExternalRecordEntity extends BaseEntity {

    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 来源应用专属账号。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long accountId;

    /** 业务模块。 */
    private String kind;

    /** 来源应用标识。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String appId;

    /** 来源记录唯一键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String externalId;

    /** 来源版本。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long sourceVersion;

    /** 来源单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String docNo;

    /** 来源标题。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String title;

    /** 来源办结时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime completedAt;

    /** 关联单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String referenceNo;

    /** 是否已撤回。 */
    private Boolean withdrawn;

    /** 最近一次撤销或恢复原因。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String reason;

    /** 最后受理动作。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String lastAction;

    /** 首次接收时经办人所在部门。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long departmentId;

    /** 本地乐观锁版本。 */
    @Version
    private Integer version;

    /** 来源项目明细。 */
    @TableField(value = "line_items", typeHandler = JacksonTypeHandler.class)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ExternalRecordLine> lines;
}
