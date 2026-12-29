package com.diluxue.diplus.boot.module.business.stock.domain.vo;

/** 批次追溯只投影已授权的占用来源、合并方向和批号，不包含来源单原始对象。
 * @author DiPlus
 * @since 2026/12/29
 */
public record FinishedLotVO(String id, String sourceKind, String sourceNumber, String sourceStatus,
        String sourceQuantity, String oldBatch, String newBatch, String eventTime) {
    /** 确认窗口还需显示最新实存，但提交体不能接受调整数量。 */
    public record Preview(String id, String batch, String eventMark, String revision, String balance) {}
}
