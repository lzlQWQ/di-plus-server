package com.diluxue.diplus.boot.module.business.stock.incoming.constant;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 客供来料加工单据类别。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public enum IncomingKind implements BaseEnum {
    /** 做板。 */
    BOARD("做板"),
    /** 收货。 */
    RECEIPT("收货"),
    /** 发货。 */
    SHIPMENT("发货"),
    /** 退货。 */
    RETURN("退货"),
    /** 加工结算。 */
    SETTLEMENT("加工结算"),
    /** 退货抵减。 */
    CREDIT("退货抵减");

    /** 业务中文名称。 */
    private final String desc;

    /** 直接以枚举名作稳定编码。 */
    @Override
    public String getValue() {
        return name();
    }
}
