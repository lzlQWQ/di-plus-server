package com.diluxue.diplus.boot.module.business.finished.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/** 仅允许在授权单头字段筛选及排序。 */
@Getter
@Setter
@PageParam.Headers(resource = "finishedInspection", value = {"number", "status", "date", "batchQty", "inspectionQty",
        "inspectionStage", "minorQty", "majorQty", "badQty", "goodQty", "passed", "createTime", "updateTime"})
public class FinishedInspectionQueryDTO extends ExtensionQuery {
    /** 检验单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class})
    private String keyword;
    /** 生产制单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long mpsId;
    /** 样品订单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long sampleId;
    /** 是否已上传产前图片。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean hasPrenatal;
    /** 仅导出时按制单汇总有效初检。 */
    private Boolean groupByMps;
    /** 上次检验单。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Positive(groups = {Default.class, PageParam.Filter.class})
    @SerializeAsString
    private Long parentId;
    /** 检验单状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 16, groups = {Default.class, PageParam.Filter.class})
    private String status;
    /** 送检起日。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate startDate;
    /** 送检止日。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate endDate;

    /** 预览来源同样采用受控查询对象，制单、配码、送检日和复检引用不写审计原文。 */
    public record Preview(@AuditField(policy = AuditFieldPolicy.IGNORE) @Positive @SerializeAsString Long mpsId,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) @Positive @SerializeAsString Long mpsLineId,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) @Positive @SerializeAsString Long sampleId,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) @Positive @SerializeAsString Long sampleLineId,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) @Positive @SerializeAsString Long parentId,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) @NotNull LocalDate date) {}
}
