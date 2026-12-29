package com.diluxue.diplus.boot.module.business.task.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.task.constant.OrderApprovalAction;
import lombok.Getter;
import lombok.Setter;

/**
 * 按原单归属保存不可修改的审批记录。每次重启以新记录建立下一轮。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("trade_order_approval")
public class OrderApprovalEntity extends BaseEntity {
    /** 记录主键。 */
    @TableId
    private Long id;
    /** 原单主键，归属类型从原单获取。 */
    private Long orderId;
    /** 动作完成后的原单版本，用于防止新版本误重试。 */
    private Integer orderVersion;
    /** 同一原单内单调递增的事件序号。 */
    private Integer revision;
    /** 动作见 {@link OrderApprovalAction}。 */
    private OrderApprovalAction action;
    /** 用户原始意见，不保留异常文本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String opinion;
    /** 仅抄送动作保留接收人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long copyUserId;
}
