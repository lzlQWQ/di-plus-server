package com.diluxue.diplus.boot.module.business.srm.rules.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.util.List;

/**
 * 本公司生效组织及开关。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmRules", name = "评分与公司配置", purpose = FieldResource.Purpose.OUTPUT)
public class SrmSettingsVO {
    /** 中心指定审批路线，逐人核验人员查询范围。 */
    @Schema(description = "实际评分审批路径")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实际评分审批路径", order = 60)
    private List<SrmRouteVO> routes;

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
    private Integer version;

    /** 开发部门。 */
    @Schema(description = "开发部门")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发部门", editable = true, order = 3)
    @SerializeAsString
    private Long devDepartmentId;

    /** 供应链部门。 */
    @Schema(description = "供应链部门")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链部门", editable = true, order = 4)
    @SerializeAsString
    private Long supplyDepartmentId;

    /** 开发含下级。 */
    @Schema(description = "开发含下级")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发含下级", editable = true, order = 5)
    private Boolean devIncludeChildren;

    /** 供应链含下级。 */
    @Schema(description = "供应链含下级")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链含下级", editable = true, order = 6)
    private Boolean supplyIncludeChildren;

    /** 开发评分员。 */
    @Schema(description = "开发评分员")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发评分员", editable = true, order = 7)
    @SerializeElementsAsString
    private List<Long> devScorerIds;

    /** 供应链评分员。 */
    @Schema(description = "供应链评分员")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链评分员", editable = true, order = 8)
    @SerializeElementsAsString
    private List<Long> supplyScorerIds;

    /** 开发中心评分审批人。 */
    @Schema(description = "开发中心评分审批人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开发中心评分审批人", editable = true, order = 61)
    @SerializeAsString
    private Long devApproverId;

    /** 供应链中心评分审批人。 */
    @Schema(description = "供应链中心评分审批人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链中心评分审批人", editable = true, order = 62)
    @SerializeAsString
    private Long supplyApproverId;

    /** 服务端根据环境与当前会话计算，不接受前端提交。 */
    @Schema(description = "当前管理员可在开发环境演练本人供应商流程")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean adminTrial;

    /** 供应链总监。 */
    @Schema(description = "供应链总监")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供应链总监", editable = true, order = 9)
    @SerializeAsString
    private Long firstDirectorId;

    /** 设计总监。 */
    @Schema(description = "设计总监")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "设计总监", editable = true, order = 10)
    @SerializeAsString
    private Long secondDirectorId;

    /** 财务审批人。 */
    @Schema(description = "财务审批人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财务审批人", editable = true, order = 11)
    @SerializeAsString
    private Long financeId;

    /** 接手人。 */
    @Schema(description = "接手人")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接手人", editable = true, order = 12)
    @SerializeAsString
    private Long successorId;

    /** 评估周期。 */
    @Schema(description = "评估周期")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评估周期", editable = true, order = 13)
    private String reviewMode;

    /** 截止天数。 */
    @Schema(description = "截止天数")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止天数", editable = true, order = 14)
    private Integer reviewDueDays;

    /** 物料选商。 */
    @Schema(description = "物料选商")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料选商", editable = true, order = 15)
    private Boolean material;

    /** 采购选商。 */
    @Schema(description = "采购选商")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "采购选商", editable = true, order = 16)
    private Boolean purchase;

    /** 内部询价。 */
    @Schema(description = "内部询价")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "内部询价", editable = true, order = 17)
    private Boolean bid;

    /** 强制确认。 */
    @Schema(description = "强制确认")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "强制确认", editable = true, order = 18)
    private Boolean strict;

    /** 询价提醒。 */
    @Schema(description = "询价提醒")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "询价提醒", editable = true, order = 19)
    private Boolean bidReminder;

    /** 自动转草稿。 */
    @Schema(description = "自动转草稿")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "自动转草稿", editable = true, order = 20)
    private Boolean bidDraft;

    /** 保持原评分。 */
    @Schema(description = "保持原评分")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "保持原评分", editable = true, order = 21)
    private Boolean reviewKeep;

    /** 批量保持。 */
    @Schema(description = "批量保持")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "批量保持", editable = true, order = 22)
    private Boolean reviewBatchKeep;

    /** 评估提醒。 */
    @Schema(description = "评估提醒")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评估提醒", editable = true, order = 23)
    private Boolean reviewReminder;

    /** 评估补扫。 */
    @Schema(description = "评估补扫")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评估补扫", editable = true, order = 24)
    private Boolean reviewScan;

    /** 合作双审。 */
    @Schema(description = "合作双审")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合作双审", editable = true, order = 25)
    private Boolean relationDual;

    /** 对账任务。 */
    @Schema(description = "对账任务")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "对账任务", editable = true, order = 26)
    private Boolean reconciliation;

    /** 审批依据或停用原因。 */
    @Schema(description = "审批依据或停用原因")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String reason;
}
