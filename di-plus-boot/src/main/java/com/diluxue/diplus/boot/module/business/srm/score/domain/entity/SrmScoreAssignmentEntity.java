package com.diluxue.diplus.boot.module.business.srm.score.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 评分负责人变更轨迹，按申请版本追加。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_srm_score_assignment")
public class SrmScoreAssignmentEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 来源申请。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long applicationId;

    /** 改派前负责人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long previousApproverId;

    /** 指派负责人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long approverId;

    /** 办理意见。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String opinion;

    /** 版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer version;
}
