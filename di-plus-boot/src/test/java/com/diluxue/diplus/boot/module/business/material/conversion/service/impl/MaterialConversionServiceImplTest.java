package com.diluxue.diplus.boot.module.business.material.conversion.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.query.MaterialConversionQueryDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.entity.MaterialConversionEntity;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 固定比例及克重幅宽公式的正反向计算。
 * @author Codex
 * @since 2026/12/23
 */
class MaterialConversionServiceImplTest {
    /** 执行流程：输入非整除比例 -> 验证向工艺方向舍入 -> 验证反向与零数量。 */
    @Test
    void roundsOnlyAfterMultiplication() {
        // 三个采购单位对应一个工艺单位。
        var row = new MaterialConversionEntity();
        row.setByWeight(false);
        row.setPurchaseQty(new BigDecimal("3"));
        row.setProcessQty(BigDecimal.ONE);
        // 数量为二时先乘后除，避免提前舍入。
        var trial = new MaterialConversionQueryDTO.Trial();
        trial.setReverse(false);
        trial.setQuantity(new BigDecimal("2"));
        assertEquals("0.66666667", MaterialConversionServiceImpl.convert(row, trial).toPlainString());
        trial.setReverse(true);
        assertEquals("6.00000000", MaterialConversionServiceImpl.convert(row, trial).toPlainString());
        trial.setQuantity(BigDecimal.ZERO);
        assertEquals(0, MaterialConversionServiceImpl.convert(row, trial).signum());
    }

    /** 执行流程：缺幅宽时拒绝 -> 正向由公斤换米 -> 从工艺米数反算公斤。 */
    @Test
    void requiresActualFabricDimensions() {
        // 采购公斤、工艺米的物料专属参数。
        var row = new MaterialConversionEntity();
        row.setByWeight(true);
        // 每平方米 200 克，必须提供幅宽。
        var trial = new MaterialConversionQueryDTO.Trial();
        trial.setReverse(false);
        trial.setGramWeight(new BigDecimal("200"));
        trial.setQuantity(new BigDecimal("3"));
        assertThrows(BusinessException.class, () -> MaterialConversionServiceImpl.convert(row, trial));
        // 一米五的幅宽，每米布重三百克。
        trial.setFabricWidth(new BigDecimal("150"));
        assertEquals("10.00000000", MaterialConversionServiceImpl.convert(row, trial).toPlainString());
        trial.setReverse(true);
        trial.setQuantity(BigDecimal.TEN);
        assertEquals("3.00000000", MaterialConversionServiceImpl.convert(row, trial).toPlainString());
    }
}
