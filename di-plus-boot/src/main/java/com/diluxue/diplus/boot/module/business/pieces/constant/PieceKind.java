package com.diluxue.diplus.boot.module.business.pieces.constant;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 裁片与半成品专账，单张工票为收发与追溯的最小单位。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum PieceKind {
    /** 半成品入库。 */
    semiIn("半成品入库"),
    /** 半成品出库。 */
    semiOut("半成品出库"),
    /** 半成品调拨。 */
    semiTransfer("半成品调拨"),
    /** 半成品盘点。 */
    semiCount("半成品盘点"),
    /** 半成品调整。 */
    semiAdjust("半成品调整"),
    /** 裁片入库。 */
    cutIn("裁片入库"),
    /** 裁片出库。 */
    cutOut("裁片出库"),
    /** 裁片红单退仓。 */
    cutReturn("裁片红单退仓"),
    /** 裁片调拨。 */
    cutTransfer("裁片调拨"),
    /** 委外领裁片。 */
    cutIssue("委外领裁片");

    /** 业务中文名称。 */
    private final String title;

    /** 依据单据类别隔离两本专账。 */
    public boolean semi() {
        return this == semiIn || this == semiOut || this == semiCount || this == semiAdjust || this == semiTransfer;
    }

    /** 调拨要求两仓同类且不同仓。 */
    public boolean transfer() {
        return this == semiTransfer || this == cutTransfer;
    }

    /** 新入库占用工票可收量。 */
    public boolean receipt() {
        return this == semiIn || this == cutIn;
    }
}
