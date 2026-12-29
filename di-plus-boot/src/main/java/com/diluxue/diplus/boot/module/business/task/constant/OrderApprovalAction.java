package com.diluxue.diplus.boot.module.business.task.constant;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 按原单顺序追加的审批事件，枚举名即保存值，失败只能由服务端判定。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum OrderApprovalAction {
    /** 原单完成审核。 */
    APPROVE("同意审批"),
    /** 原单已退回草稿。 */
    REJECT("驳回审批"),
    /** 原创建人重新发起。 */
    RESTART("重启审批"),
    /** 按失败时的原单版本再次审核。 */
    RETRY("重试审核写回"),
    /** 原单审核事务回滚。 */
    FAILED("审核写回失败"),
    /** 不影响审批结果的站内抄送。 */
    COPY("审批抄送");

    /** 日志只引用固定中文名。 */
    private final String title;
}
