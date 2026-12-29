package com.diluxue.diplus.boot.module.business.srm.bid.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 内部询价工艺、状态、事件与录入来源。按各阶段的有效子集校验。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum SrmBidEnum implements BaseEnum {
    /** 开放。 */
    OPEN("开放"),
    /** 强制结束。 */
    CLOSED("强制结束"),
    /** 作废。 */
    VOID("作废"),
    /** 绣花。 */
    EMBROIDERY("绣花"),
    /** 金属件。 */
    METAL("金属件"),
    /** 压条。 */
    TRIM("压条"),
    /** 待报价。 */
    WAITING("待报价"),
    /** 已报价。 */
    QUOTED("已报价"),
    /** 待审。 */
    PENDING("待审"),
    /** 已定标。 */
    AWARDED("已定标"),
    /** 已转出。 */
    TRANSFERRED("已转出"),
    /** 原版内部代录，可能将开模费及未含税费计入总价。 */
    INTERNAL("内部代录"),
    /** 按工艺代录，报价与开模费独立。 */
    PROCESS_QUOTE("按工艺代录"),
    /** 申请定标。 */
    AWARD("申请定标"),
    /** 申请换标。 */
    CHANGE("申请换标"),
    /** 申请重报。 */
    REOPEN("申请重报"),
    /** 通过。 */
    APPROVE("通过"),
    /** 驳回。 */
    REJECT("驳回"),
    /** 撤回分配。 */
    WITHDRAW("撤回分配"),
    /** 转价或关联外协。 */
    TRANSFER("转价或关联外协"),
    /** 结束。 */
    CLOSE("结束");

    /** 中文语义。 */
    private final String desc;

    /** 沿用稳定枚举名 -> 返回数据库编码。 */
    @Override
    public String getValue() {
        // 固定编码不受中文名调整影响。
        return name();
    }
}
