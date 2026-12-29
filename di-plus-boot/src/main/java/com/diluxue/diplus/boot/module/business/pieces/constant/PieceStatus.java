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
public enum PieceStatus {
    /** 草稿。 */
    DRAFT("草稿"),
    /** 已审核。 */
    APPROVED("已审核"),
    /** 已过账。 */
    POSTED("已过账"),
    /** 已冲销。 */
    REVERSED("已冲销"),
    /** 已作废。 */
    VOID("已作废");

    /** 业务中文名称。 */
    private final String title;
}
