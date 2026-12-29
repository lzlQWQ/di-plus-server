package com.diluxue.diplus.boot.module.business.cutting.constant;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 裁剪与工票状态。作废代码在主单、工票含义一致。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum CuttingState {
    /** 草稿可维护唛架和拉布。 */
    DRAFT("草稿"),
    /** 已扎包计划。 */
    APPROVED("已审核"),
    /** 编码保留且不得再扫码。 */
    VOID("作废"),
    /** 未流转的扎包。 */
    READY("待扫码"),
    /** 可用于派工、计件、裁片收发。 */
    SCANNED("已扫码"),
    /** 暂停现场流转。 */
    EXCEPTION("异常");

    /** 现场中文名称。 */
    private final String label;
}
