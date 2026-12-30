package com.diluxue.diplus.boot.module.business.srm.score.domain.vo;

import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmGradeEnum;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreCenter;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreKind;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreStatus;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 评分申请试算、审批与回查。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmScore", name = "分类评分", purpose = FieldResource.Purpose.OUTPUT)
public class SrmScoreApplicationVO implements PageDesignService.Row {
    /** 主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 供货组合。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    private Long relationId;

    /** 往来单位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    private Long archiveId;

    /** 供方名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String archiveName;

    /** 分类路径。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String categoryName;

    /** 申请编号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请编号", editable = false, order = 29)
    private String applicationNo;

    /** 申请部门。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请部门", editable = false, order = 30)
    private String departmentName;

    /** 规则版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    private Long ruleId;

    /** 评分中心，见 {@link SrmScoreCenter}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评分中心", editable = false, order = 31)
    private String center;

    /** 本中心原版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本中心原版本", editable = false, order = 32)
    private Integer centerVersion;

    /** 对方中心原版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "对方中心原版本", editable = false, order = 33)
    private Integer otherVersion;

    /** 评价备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评价备注", editable = false, order = 34)
    private String remark;

    /** 申请状态，见 {@link SrmScoreStatus}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请状态", editable = false, order = 35)
    private String status;

    /** 办理意见。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "办理意见", editable = true, order = 36)
    private String opinion;

    /** 开发分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private BigDecimal devScore;

    /** 供应链分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private BigDecimal supplyScore;

    /** 综合分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private BigDecimal totalScore;

    /** 生效等级，见 {@link SrmGradeEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String effectiveGrade;

    /** 办理时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "办理时间", editable = false, order = 37)
    private LocalDateTime decisionTime;

    /** 申请类型，见 {@link SrmScoreKind}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请类型", editable = false, order = 38)
    private String applicationType;

    /** 提交时结果版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "提交时结果版本", editable = false, order = 39)
    private Integer scoreVersion;

    /** 版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 申请时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请时间", editable = false, order = 40)
    private LocalDateTime createTime;

    /** 申请人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "申请人", editable = false, order = 41)
    private String applicantName;

    /** 审批人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审批人", editable = false, order = 42)
    private String approverName;

    /** 评分项目。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private List<SrmScoreItemVO> items;

    /** 新试算开发分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "devScore")
    private BigDecimal currentDevScore;

    /** 新试算供应链分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "supplyScore")
    private BigDecimal currentSupplyScore;

    /** 新试算综合分。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "totalScore")
    private BigDecimal currentTotalScore;

    /** 新试算等级，见 {@link SrmGradeEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "effectiveGrade")
    private String currentGrade;

    /** 对方现版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "otherVersion")
    private Integer currentOtherVersion;

    /** 现结果版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer currentVersion;

    /** 重新确认标记。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean needConfirm;

    /** 详情中表示当前节点可批准，仍需校验分值查看权和办理意见修改权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean canApprove;

    /** 在审详情中当前节点可退回或驳回，不授予批准、改派或撤回权。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean canReturnOrReject;

    /** 可撤回。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean canWithdraw;

    /** 原负责人失效且已配置的接管主管可办理改派。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean canReassign;

    /** 主表扩展。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String,List<String>> extensions;
}
