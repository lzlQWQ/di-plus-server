package com.diluxue.diplus.boot.module.business.material.item.service.impl;

import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService.Ratio;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.assertThat;

/** 跨单位的中间值不提前舍入。 */
class MaterialItemConversionTest {
    @Test
    void crossMultiplyBeforeRounding() {
        var source = new Ratio(BigDecimal.ONE, BigDecimal.valueOf(3));
        var target = new Ratio(BigDecimal.ONE, BigDecimal.valueOf(6));
        assertThat(MaterialItemServiceImpl.convert(BigDecimal.ONE, source, target)).isEqualByComparingTo("2");
        assertThat(MaterialItemServiceImpl.convert(BigDecimal.ONE, target, source)).isEqualByComparingTo("0.5");
    }
}
