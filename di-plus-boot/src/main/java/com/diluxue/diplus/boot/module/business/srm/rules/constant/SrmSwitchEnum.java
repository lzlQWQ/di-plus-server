package com.diluxue.diplus.boot.module.business.srm.rules.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.bo.SrmSwitchBO;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.function.Function;

/**
 * 下游仅可按固定入口读取开关。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum SrmSwitchEnum implements BaseEnum {
    MATERIAL("物料选商", SrmSwitchBO::getMaterial),
    PURCHASE("采购选商", SrmSwitchBO::getPurchase),
    BID("内部询价", SrmSwitchBO::getBid),
    STRICT("强制确认", SrmSwitchBO::getStrict),
    BID_REMINDER("询价提醒", SrmSwitchBO::getBidReminder),
    BID_DRAFT("自动转草稿", SrmSwitchBO::getBidDraft),
    REVIEW_KEEP("保持原评分", SrmSwitchBO::getReviewKeep),
    REVIEW_BATCH_KEEP("批量保持", SrmSwitchBO::getReviewBatchKeep),
    REVIEW_REMINDER("评估提醒", SrmSwitchBO::getReviewReminder),
    REVIEW_SCAN("评估补扫", SrmSwitchBO::getReviewScan),
    RELATION_DUAL("合作双审", SrmSwitchBO::getRelationDual),
    RECONCILIATION("对账任务", SrmSwitchBO::getReconciliation);

    /** 对应业务入口。 */
    private final String desc;
    /** 从公司设置取得对应开关。 */
    private final Function<SrmSwitchBO, Boolean> reader;

    /** 枚举入口 -> 稳定公开编码。 */
    @Override
    public String getValue() {
        // 仅使用登记过的键。
        return name();
    }
}
