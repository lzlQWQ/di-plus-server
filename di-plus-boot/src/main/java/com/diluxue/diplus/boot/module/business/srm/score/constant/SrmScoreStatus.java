package com.diluxue.diplus.boot.module.business.srm.score.constant;


import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 分类评分的审批状态。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum SrmScoreStatus implements BaseEnum {
    /** 待审批。 */
    PENDING("待审批"),
    /** 批准。 */
    APPROVED("批准"),
    /** 驳回。 */
    REJECTED("驳回"),
    /** 退回。 */
    RETURNED("退回"),
    /** 撤回。 */
    WITHDRAWN("撤回"),
    /** 淘汰终止。 */
    CANCELLED("淘汰终止");

    /** 界面说明。 */
    private final String desc;

    /** 取枚举标识 -> 返回存储编码。 */
    @Override
    public String getValue() {
        // 数据库存储与接口共用编码。
        return name();
    }
}
