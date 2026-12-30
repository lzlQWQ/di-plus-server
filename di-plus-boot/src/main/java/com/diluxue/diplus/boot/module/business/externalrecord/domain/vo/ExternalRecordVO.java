package com.diluxue.diplus.boot.module.business.externalrecord.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * 外部已办记录展示，明细仅由详情装载。
 *
 * @author lzl
 * @since 2026/12/30
 */
@Data
@FieldResource(value = "externalRecord", purpose = FieldResource.Purpose.OUTPUT, name = "外部已办记录")
public class ExternalRecordVO {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 详情回读的本地并发版本。来源系统更正本地已修改的资料前必须核对。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 当前资料是否有待来源系统确认的本地更正，仅在详情提供。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean localEdited;

    /** 业务模块。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String kind;

    /** 来源应用标识。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源应用标识", editable = false, order = 4)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String appId;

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

    /** 是否已撤回。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean withdrawn;

    /** 最近一次撤销或恢复原因。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "最近一次撤销或恢复原因", editable = true, order = 12)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String reason;

    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDateTime createTime;

    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private LocalDateTime updateTime;

    /** 来源项目明细。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源项目明细", editable = true, order = 18)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<ExternalRecordLineVO> lines;
}
