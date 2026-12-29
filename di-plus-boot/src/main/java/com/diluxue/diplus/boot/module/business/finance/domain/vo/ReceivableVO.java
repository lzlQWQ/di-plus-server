package com.diluxue.diplus.boot.module.business.finance.domain.vo;

import java.math.BigDecimal;

/**
 * 待预收候选，金额取自授权销售投影，标识和金额均以文本传递。
 * @author DiPlus
 * @since 2026/12/29
 */
public record ReceivableVO(String id, Integer version, String number, String customerId, String customerName,
                           String totalAmount, boolean closed, int poolVersion, String reservedAmount,
                           String remainingAmount, int installmentCount, String contractNo) {
    /** 仅供事务中核对状态。部分期次无权时金额为空，不向客户端暴露占用记录主键。 */
    public record PoolState(Long salesId, Boolean closed, Integer version, Long latestId,
                            Integer installments, BigDecimal reservedAmount, String contractNo) {}
    /** 批量财审或单个待收操作的受影响单据数。 */
    public record Result(int count) {}
}
