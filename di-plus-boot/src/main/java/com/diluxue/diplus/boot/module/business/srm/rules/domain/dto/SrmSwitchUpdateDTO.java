package com.diluxue.diplus.boot.module.business.srm.rules.domain.dto;

import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 单独修改公司业务开关。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmRules", purpose = FieldResource.Purpose.UPDATE)
public class SrmSwitchUpdateDTO {
    /** 规则标识。 */
    @Schema(description = "规则标识")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 并发版本。 */
    @Schema(description = "并发版本")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    private Integer version;

    /** 审批依据或停用原因。 */
    @Schema(description = "审批依据或停用原因")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank @Size(max = 500)
    private String reason;

    /** 物料选商。 */
    @Schema(description = "物料选商")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean material;

    /** 采购选商。 */
    @Schema(description = "采购选商")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean purchase;

    /** 内部询价。 */
    @Schema(description = "内部询价")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean bid;

    /** 强制确认。 */
    @Schema(description = "强制确认")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean strict;

    /** 询价提醒。 */
    @Schema(description = "询价提醒")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean bidReminder;

    /** 自动转草稿。 */
    @Schema(description = "自动转草稿")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean bidDraft;

    /** 保持原评分。 */
    @Schema(description = "保持原评分")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean reviewKeep;

    /** 批量保持。 */
    @Schema(description = "批量保持")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean reviewBatchKeep;

    /** 评估提醒。 */
    @Schema(description = "评估提醒")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean reviewReminder;

    /** 评估补扫。 */
    @Schema(description = "评估补扫")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean reviewScan;

    /** 合作双审。 */
    @Schema(description = "合作双审")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean relationDual;

    /** 对账任务。 */
    @Schema(description = "对账任务")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(groups = FieldAccess.Update.class)
    private Boolean reconciliation;
}
