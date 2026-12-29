package com.diluxue.diplus.boot.module.business.task.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.task.constant.OrderApprovalAction;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * 已复核来源可见范围的审批时间线，意见与抄送人员单独授权。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "tradeApproval", name = "订单审批记录", purpose = FieldResource.Purpose.OUTPUT)
public class OrderApprovalVO {
    /** 审批记录序号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer revision;
    /** 审批动作见 {@link OrderApprovalAction}。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审批状态", editable = false, order = 1)
    private String action;
    /** 归属原单的审批意见。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审批意见", editable = true, order = 2)
    private String opinion;
    /** 只返回经过员工范围裁剪的姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "抄送人员", editable = true, order = 3)
    private String copyUserName;
    /** 发生时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审批操作时间", editable = false, order = 4)
    private LocalDateTime createTime;

    /** 当前原单版本和可办理标记仅在具备状态查看权后返回。 */
    public record History(int version, int revision, boolean restartable, boolean retryable, boolean pending,
                          @AuditField(policy = AuditFieldPolicy.IGNORE) List<OrderApprovalVO> records) {}
}
