package com.diluxue.diplus.boot.module.business.product.pattern.constant;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 标准工时以秒为基准，按旧版单逐次除以六十、三位四舍五入。
 * @author Codex
 * @since 2026/12/29
 */
public enum PatternRateUnit {
    /** 按秒。 */
    SECOND,
    /** 按分钟。 */
    MINUTE,
    /** 按小时。 */
    HOUR;

    /** 标准秒数乘以费率 -> 按单位逐级折算 -> 得到动作工价。 */
    public BigDecimal price(BigDecimal seconds, BigDecimal rate) {
        // 秒费率不换算，分费率折算一次，小时费率折算两次。
        var amount = seconds.multiply(rate);
        if (this != SECOND) amount = amount.divide(BigDecimal.valueOf(60), 3, RoundingMode.HALF_UP);
        if (this == HOUR) amount = amount.divide(BigDecimal.valueOf(60), 3, RoundingMode.HALF_UP);
        return amount.setScale(5, RoundingMode.HALF_UP);
    }
}
