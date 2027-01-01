package com.diluxue.diplus.boot.module.business.cooperation.constant;

/**
 * 成品外购收退核对沿用原单据的字符串状态。冲销回到已审核，作废后解除占用。
 *
 * @author DiPlus
 * @since 2026/12/31
 */
public enum BuyReceiptState {
    /** 保存后占用上游行数量。 */
    DRAFT,
    /** 已审核未过账，仍占用对应来源。 */
    APPROVED,
    /** 计入实际入库或退货。 */
    POSTED,
    /** 已从有效收退中排除。 */
    VOID
}
