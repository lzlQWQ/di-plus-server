package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.sample.domain.dto.SampleWageBatchDTO.Source;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 样衣工价来源互斥与明细取价。
 * @author Codex
 * @since 2026/12/29
 */
class SamplePatternPriceTest {
    /** 校验原手填模式 -> 拒绝两种工价混传、缺少版次及产能记录套用版单。 */
    @Test
    void sourcesAreExclusive() {
        // 原有产能单仍可手工计价。
        var old = new Source(SampleKind.capacity, 1L, 0, BigDecimal.ONE);
        assertFalse(SampleService.usesPattern(old));
        assertEquals(BigDecimal.ONE, SampleService.batchPrice(old, "产能登记", Map.of()));
        // 错误的自动计价不能按手填价格兜底。
        assertThrows(BusinessException.class, () -> SampleService.usesPattern(new Source(SampleKind.progress, 1L, 0, BigDecimal.ONE, 7L, 1)));
        assertThrows(BusinessException.class, () -> SampleService.usesPattern(new Source(SampleKind.progress, 1L, 0, null, 7L, null)));
        assertThrows(BusinessException.class, () -> SampleService.usesPattern(new Source(SampleKind.capacity, 1L, 0, null, 7L, 0)));
    }

    /** 选择有效版次 -> 只允许同名节点正工价 -> 名称不匹配或金额越界则拒绝。 */
    @Test
    void exactNodeOnly() {
        // 版本零也是有效的受控版本。
        var choice = new Source(SampleKind.progress, 9L, 0, null, 7L, 0);
        assertTrue(SampleService.usesPattern(choice));
        // 不能使用近似名称、零价或远超过工资批量上限的价格。
        assertEquals(BigDecimal.TEN, SampleService.batchPrice(choice, "车缝", Map.of("车缝", BigDecimal.TEN)));
        assertThrows(BusinessException.class, () -> SampleService.batchPrice(choice, "车缝", Map.of("车缝组", BigDecimal.TEN)));
        assertThrows(BusinessException.class, () -> SampleService.batchPrice(choice, "车缝", Map.of("车缝", BigDecimal.ZERO)));
        assertThrows(BusinessException.class, () -> SampleService.batchPrice(choice, "车缝", Map.of("车缝", BigDecimal.TEN.pow(10))));
    }
}
