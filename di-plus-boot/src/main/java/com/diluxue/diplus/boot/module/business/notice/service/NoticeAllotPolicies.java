package com.diluxue.diplus.boot.module.business.notice.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 智能调拨只响应领料通知上的手工操作。三个开关默认关闭，逐项独立授权。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Component
public final class NoticeAllotPolicies implements AutomationService.Policies {
    /** 开放自动选批，仍由操作人确认。 */
    static final Key<Boolean> ENABLED = Key.flag("noticeAutoAllot", "领料通知", "允许智能调拨",
            "生产订单领料通知草稿可从参与自动调拨的仓库补齐缺口，按调出仓生成调拨单。");
    /** 未开启该项时仅生成调拨草稿。 */
    static final Key<Boolean> APPROVE = Key.flag("noticeAutoAllotApprove", "领料通知", "自动审核调拨单",
            "逐张复核调拨审核权限，任一审核失败则全部撤回。").requires(ENABLED);
    /** 过账后才增加通知发料仓的可用库存。 */
    static final Key<Boolean> POST = Key.flag("noticeAutoAllotPost", "领料通知", "自动过账调拨单",
            "逐张复核调拨过账权限并移库，任一过账失败则全部撤回。").requires(APPROVE);

    /** 已审核通知按实际可用量自动配库并生成下游草稿。 */
    static final Key<Boolean> AUTO_ISSUE = Key.flag("noticeAutoIssue", "领料通知", "允许自动配库发料",
            "仅操作已审核的通知。配库及领料草稿一次完成，审核与过账仍须单独执行。");

    /** 按生成、审核、过账顺序展示。 */
    @Override
    public List<Key<?>> keys() {
        return List.of(ENABLED, APPROVE, POST, AUTO_ISSUE);
    }
}
