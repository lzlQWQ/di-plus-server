package com.diluxue.diplus.boot.module.business.srm.review.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.util.List;
import java.util.Map;
import lombok.Data;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.boot.module.business.srm.review.constant.ReviewEnums;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreCenter;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 按本人任务范围裁剪的双中心评估台账。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "srmReview", purpose = FieldResource.Purpose.OUTPUT, name = "供应商评估待办")
public class SrmReviewVO implements PageDesignService.Row {

    /** 评估任务主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 供货组合。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供货组合", editable = false, order = 2)
    private Long relationId;

    /** 往来单位。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "往来单位", editable = false, order = 3)
    private Long archiveId;

    /** 发起时供方名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发起时供方名称", editable = false, order = 4)
    private String archiveName;

    /** 发起时供货分类路径。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发起时供货分类路径", editable = false, order = 5)
    private String categoryPath;

    /** 正式合作起次。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "正式合作起次", editable = false, order = 6)
    private Integer formalRound;

    /** 评估类型。 {@link ReviewEnums.Kind} */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评估类型", editable = false, order = 7)
    private String kind;

    /** 评分中心。 {@link SrmScoreCenter} */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评分中心", editable = false, order = 8)
    private String center;

    /** 评估期起日。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评估期起日", editable = false, order = 9)
    private LocalDate periodStart;

    /** 截止日。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "截止日", editable = false, order = 10)
    private LocalDate dueDate;

    /** 办理状态。 {@link ReviewEnums.Status} */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "办理状态", editable = false, order = 11)
    private String status;

    /** 维护人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "维护人姓名", editable = false, order = 12)
    private String ownerName;

    /** 提醒接收人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "提醒接收人姓名", editable = false, order = 13)
    private String receiverName;

    /** 本中心评分版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本中心评分版本", editable = false, order = 14)
    private Integer scoreVersion;

    /** 建单时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "建单时间", editable = false, order = 15)
    private LocalDateTime createTime;

    /** 完成时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "完成时间", editable = false, order = 16)
    private LocalDateTime completedTime;

    /** 获批评分申请。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "获批评分申请", editable = false, order = 17)
    private Long applicationId;

    /** 保持依据。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "保持依据", editable = true, order = 18)
    private String reason;

    /** 待认领。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "待认领", editable = false, order = 19)
    private Boolean unclaimed;

    /** 已逾期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已逾期", editable = false, order = 20)
    private Boolean overdue;

    /** 双中心已评估。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "双中心已评估", editable = false, order = 21)
    private Boolean finished;

    /** 本中心评分在审。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本中心评分在审", editable = false, order = 22)
    private Boolean inApproval;

    /** 提醒失败。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "提醒失败", editable = false, order = 23)
    private Boolean noticeFailed;

    /** 同一合作起次和周期的另一中心是否确实处于待评分状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "另一中心待评分", editable = false, order = 24)
    private Boolean peerPending;

    /** 允许发起评估。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean canScore;

    /** 允许保持原分。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean canKeep;

    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 任务说明扩展。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 逐行处理回执，仅包含传入定位键和处理结果。 */
    public record Result(@SerializeAsString Long id, boolean success, String message) { }

    /** 补扫统计不包含任务明细。 */
    public record Scan(int processed, int failed, int sent) { }
}
