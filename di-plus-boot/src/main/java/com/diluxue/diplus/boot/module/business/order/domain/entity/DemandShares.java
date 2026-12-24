package com.diluxue.diplus.boot.module.business.order.domain.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.math.BigDecimal;
import java.util.Map;
import java.util.function.BiConsumer;

/** 不可变的生产明细分摊。以十进制文本保留 8 位精度，键不经过 JS 浮点数。 */
public record DemandShares(@JsonValue Map<String,String> portions) {
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public DemandShares {
        portions = Map.copyOf(portions);
        portions.forEach((key,value) -> {
            if (Long.parseLong(key) <= 0 || new BigDecimal(value).signum() < 0)
                throw new IllegalArgumentException("生产行或分摊数无效");
        });
    }

    public void forEach(BiConsumer<String,String> visitor) {
        portions.forEach(visitor);
    }

    public String get(String key) {
        return portions.get(key);
    }
}
