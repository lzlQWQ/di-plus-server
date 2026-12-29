package com.diluxue.diplus.boot.module.business.finance.domain.vo;

/**
 * 待预收候选，金额取自授权销售投影，标识和金额均以文本传递。
 * @author DiPlus
 * @since 2026/12/29
 */
public record ReceivableVO(String id, Integer version, String number, String customerId, String customerName,
                           String totalAmount, boolean closed, int poolVersion) {
    /** 仅在服务内按销售主键关联的持久化状态。 */
    public record PoolState(Long salesId, Boolean closed, Integer version) {}
    /** 批量财审或单个待收操作的受影响单据数。 */
    public record Result(int count) {}
}
