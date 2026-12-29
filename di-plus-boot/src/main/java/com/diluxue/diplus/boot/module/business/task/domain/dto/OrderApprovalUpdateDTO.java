package com.diluxue.diplus.boot.module.business.task.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 审批专用动作的共同定位信息。动作由路由确定，客户端不能指定目标状态。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
public class OrderApprovalUpdateDTO {
    /** 原单主键。 */
    @NotNull @Positive @SerializeAsString
    private Long id;
    /** 原单期望版本。 */
    @NotNull @PositiveOrZero
    private Integer version;
    /** 已读取的最后一笔审批序号，无记录时为零。 */
    @NotNull @PositiveOrZero
    private Integer revision;

    /** 同意和驳回可以附带意见，不接受抄送人员。 */
    @Getter
    @Setter
    public static class Decision extends OrderApprovalUpdateDTO {
        /** 驳回时必填并同步原单拒绝原因。 */
        @Size(max = 500)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String opinion;
    }

    /** 抄送不能改写审批结论。 */
    @Getter
    @Setter
    public static class Copy extends OrderApprovalUpdateDTO {
        /** 当前授权范围中的启用人员。 */
        @NotNull @Positive @SerializeAsString
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Long copyUserId;
    }
}
