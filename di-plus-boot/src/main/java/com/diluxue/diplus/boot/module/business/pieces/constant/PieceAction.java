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
public enum PieceAction {
    /** 审核。 */
    approve("审核"),
    /** 撤审。 */
    unapprove("撤审"),
    /** 过账。 */
    post("过账"),
    /** 冲销。 */
    reverse("冲销"),
    /** 作废。 */
    cancel("作废");

    /** 业务中文名称。 */
    private final String title;
}
