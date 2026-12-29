package com.diluxue.diplus.boot.module.business.supply.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 采购入库按来源分配额度，历史空值沿用检验合格量。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum InboundMode implements BaseEnum {
    /** 供应商框按原收货框码和整框已检合格数量入库。 */
    FRAME("FRAME", "辅料整框"),
    /** 未检收货占用可检量。 */
    UNTESTED("UNTESTED", "未检收货"),
    /** 特采和不良退货争用不合格量。 */
    DEVIATION("DEVIATION", "不合格特采"),
    /** 已出库的采购退货单可重新入库。 */
    REENTRY("REENTRY", "退货红单回引");

    /** 与供货表、页面及开放接口一致的标识。 */
    private final String value;
    /** 来源处理方式中文名。 */
    private final String desc;
}
