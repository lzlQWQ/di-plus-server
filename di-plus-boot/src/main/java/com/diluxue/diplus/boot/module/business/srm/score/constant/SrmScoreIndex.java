package com.diluxue.diplus.boot.module.business.srm.score.constant;


import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 分类评分的固定项目编码。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum SrmScoreIndex implements BaseEnum {
    /** 样品交期。 */
    ypjq("样品交期"),
    /** 价格设计。 */
    sjjg("价格设计"),
    /** 品质。 */
    pz("品质"),
    /** 开发能力。 */
    kfnl("开发能力"),
    /** 质量。 */
    zl("质量"),
    /** 交期。 */
    jq("交期"),
    /** 价格生产。 */
    scjg("价格生产"),
    /** 产能保障。 */
    cnbz("产能保障"),
    /** 响应与配合。 */
    xyph("响应与配合"),
    /** 生产灵活性。 */
    sclhx("生产灵活性");

    /** 界面说明。 */
    private final String desc;

    /** 取枚举标识 -> 返回存储编码。 */
    @Override
    public String getValue() {
        // 数据库存储与接口共用编码。
        return name();
    }
}
