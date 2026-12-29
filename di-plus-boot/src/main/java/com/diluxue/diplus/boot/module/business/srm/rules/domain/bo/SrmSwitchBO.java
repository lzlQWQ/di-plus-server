package com.diluxue.diplus.boot.module.business.srm.rules.domain.bo;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 按公司配置的独立开关。
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class SrmSwitchBO {
    /** 物料选商。 */
    @Schema(description = "物料选商")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean material = false;

    /** 采购选商。 */
    @Schema(description = "采购选商")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean purchase = false;

    /** 内部询价。 */
    @Schema(description = "内部询价")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean bid = false;

    /** 强制确认。 */
    @Schema(description = "强制确认")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean strict = false;

    /** 询价提醒。 */
    @Schema(description = "询价提醒")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean bidReminder = false;

    /** 自动转草稿。 */
    @Schema(description = "自动转草稿")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean bidDraft = false;

    /** 保持原评分。 */
    @Schema(description = "保持原评分")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean reviewKeep = false;

    /** 批量保持。 */
    @Schema(description = "批量保持")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean reviewBatchKeep = false;

    /** 评估提醒。 */
    @Schema(description = "评估提醒")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean reviewReminder = false;

    /** 评估补扫。 */
    @Schema(description = "评估补扫")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean reviewScan = false;

    /** 合作双审。 */
    @Schema(description = "合作双审")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean relationDual = false;

    /** 对账任务。 */
    @Schema(description = "对账任务")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean reconciliation = false;
}
