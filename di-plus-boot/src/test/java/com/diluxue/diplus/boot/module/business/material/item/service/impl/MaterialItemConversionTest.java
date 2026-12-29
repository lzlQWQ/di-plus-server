package com.diluxue.diplus.boot.module.business.material.item.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService.Ratio;
import com.diluxue.diplus.boot.module.business.material.conversion.service.impl.MaterialConversionServiceImpl;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialBatchDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemDetails;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.math.BigDecimal;
import java.util.List;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService.AuxiliaryInput;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/** 跨单位的中间值不提前舍入。 */
class MaterialItemConversionTest {
    /** 码米空差按系数或百分比独立选择。同一数字不自动切换含义，非法区间拒绝。 */
    @Test
    void choosesYardGapExplicitlyAndRejectsInvalidRanges() {
        var dict = mock(DictDataDao.class);
        when(dict.lockActiveLabel("product_unit", 1L)).thenReturn("码");
        when(dict.lockActiveLabel("product_unit", 2L)).thenReturn("米");
        var conversion = new MaterialConversionServiceImpl(mock(FieldAccess.class), dict);
        var base = new Ratio(BigDecimal.ONE, BigDecimal.ONE);
        var gap = conversion.auxiliaryRatio(1L, 2L, new AuxiliaryInput("YARD_FACTOR", null, null, null, new BigDecimal("0.95"), null));
        var percent = conversion.auxiliaryRatio(1L, 2L, new AuxiliaryInput("YARD_PERCENT", null, null, null, BigDecimal.valueOf(5), null));
        assertThat(MaterialItemServiceImpl.convert(new BigDecimal("109.36"), base, gap)).isEqualByComparingTo("95");
        assertThat(MaterialItemServiceImpl.convert(BigDecimal.valueOf(95), percent, base)).isEqualByComparingTo("109.36");
        assertThrows(BusinessException.class, () -> conversion.auxiliaryRatio(1L, 2L,
                new AuxiliaryInput("YARD_PERCENT", null, null, null, BigDecimal.valueOf(100), null)));
        assertThrows(BusinessException.class, () -> conversion.auxiliaryRatio(1L, 2L,
                new AuxiliaryInput("YARD_FACTOR", null, null, null, BigDecimal.ZERO, null)));
        when(dict.lockActiveLabel("product_unit", 1L)).thenReturn("m");
        var factor = conversion.auxiliaryRatio(1L, 2L, new AuxiliaryInput("METRE_FACTOR", null, null, null, BigDecimal.TEN, null));
        assertThat(MaterialItemServiceImpl.convert(BigDecimal.TEN, base, factor)).isEqualByComparingTo("1");
    }

    /** 以 58 英寸（147.32 厘米）加两英寸验证旧磅码公式和每码克重公式。 */
    @Test
    void distinguishesPoundsPerYardAndExtraWidth() {
        var dict = mock(DictDataDao.class);
        when(dict.lockActiveLabel("product_unit", 1L)).thenReturn("lbs");
        when(dict.lockActiveLabel("product_unit", 2L)).thenReturn("yds");
        var conversion = new MaterialConversionServiceImpl(mock(FieldAccess.class), dict);
        var base = new Ratio(BigDecimal.ONE, BigDecimal.ONE);
        var linear = conversion.auxiliaryRatio(1L, 2L, new AuxiliaryInput("GRAM_PER_YARD", BigDecimal.valueOf(200), null, null, null, null));
        var adjusted = conversion.auxiliaryRatio(1L, 2L,
                new AuxiliaryInput("INCH_ALLOWANCE", BigDecimal.valueOf(200), new BigDecimal("147.32"), null, null, null));
        assertThat(MaterialItemServiceImpl.convert(BigDecimal.TEN, linear, base)).isEqualByComparingTo("4.4092");
        assertThat(MaterialItemServiceImpl.convert(BigDecimal.TEN, adjusted, base)).isEqualByComparingTo("6.17288");
    }

    @Test
    void crossMultiplyBeforeRounding() {
        var source = new Ratio(BigDecimal.ONE, BigDecimal.valueOf(3));
        var target = new Ratio(BigDecimal.ONE, BigDecimal.valueOf(6));
        assertThat(MaterialItemServiceImpl.convert(BigDecimal.ONE, source, target)).isEqualByComparingTo("2");
        assertThat(MaterialItemServiceImpl.convert(BigDecimal.ONE, target, source)).isEqualByComparingTo("0.5");
    }

    /** 按卷试算拒绝隐藏扣重数据、错误单位和非正净重，保留原比例并核对双方向精度。 */
    @Test
    void rollConversionChecksFieldsAndUsesSavedDeductions() {
        // 锁定后的面料档案已给出单位和物理参数，独立验证档案试算分支。
        var fields = mock(FieldAccess.class);
        var details = mock(MaterialItemDetails.class);
        var dict = mock(DictDataDao.class);
        var conversion = new MaterialConversionServiceImpl(fields, dict);
        var service = new MaterialItemServiceImpl(fields, details, null, null, null, conversion, null, null, null, null);
        var item = new MaterialItemEntity();
        item.setPurchaseUnitId(1L);
        item.setGramWeight(BigDecimal.valueOf(200));
        item.setFabricWidth(BigDecimal.valueOf(150));
        var trial = new MaterialBatchDTO.Trial();
        trial.setFromUnitId(1L);
        trial.setToUnitId(2L);
        trial.setQuantity(BigDecimal.TEN);
        trial.setRollMode("NET_YARD");
        // 只有米模式可不授予纸筒字段，拒绝时不得读取明细。
        when(fields.canView(eq("materialItem"), anyString())).thenReturn(true);
        when(fields.canView("materialItem", "paperPot")).thenReturn(false);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "calculateRoll", trial, item));
        verifyNoInteractions(details);
        var values = new MaterialItemUpdateDTO();
        var unit = new MaterialItemParts.Unit();
        unit.setUnitId(2L);
        unit.setClothWeight(BigDecimal.TEN);
        unit.setSpaceDiff(BigDecimal.ONE);
        unit.setPaperPot(BigDecimal.valueOf(2));
        values.setUnits(List.of(unit));
        when(details.read(item)).thenReturn(values);
        when(dict.lockActiveLabel("product_unit", 1L)).thenReturn("公斤");
        when(dict.lockActiveLabel("product_unit", 2L)).thenReturn("米");
        // 十公斤扣一公斤空差，净九公斤。米模式不读取也不扣除纸筒。
        trial.setRollMode("NET_METRE");
        assertThat(ReflectionTestUtils.<BigDecimal>invokeMethod(service, "calculateRoll", trial, item)).isEqualByComparingTo("30");
        when(fields.canView("materialItem", "paperPot")).thenReturn(true);
        trial.setRollMode("NET_YARD");
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "calculateRoll", trial, item));
        when(dict.lockActiveLabel("product_unit", 2L)).thenReturn("码");
        // 十公斤扣三公斤，净七公斤，按每码 0.27432 公斤折算。反向输入十码。
        assertThat(ReflectionTestUtils.<BigDecimal>invokeMethod(service, "calculateRoll", trial, item))
                .isEqualByComparingTo(BigDecimal.valueOf(7).divide(new BigDecimal("0.27432"), 8, java.math.RoundingMode.HALF_UP));
        trial.setFromUnitId(2L);
        trial.setToUnitId(1L);
        assertThat(ReflectionTestUtils.<BigDecimal>invokeMethod(service, "calculateRoll", trial, item)).isEqualByComparingTo("3.91885714");
        unit.setPaperPot(BigDecimal.valueOf(9));
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "calculateRoll", trial, item));
        // 按英寸系数试算只需克重与幅宽。152.4 厘米等于 60 英寸，正反方向均只在最后一步舍入。
        trial.setRollMode("INCH_YARD_KG");
        item.setFabricWidth(new BigDecimal("152.4"));
        trial.setQuantity(BigDecimal.ONE);
        when(fields.canView("materialItem", "paperPot")).thenReturn(false);
        assertThat(ReflectionTestUtils.<BigDecimal>invokeMethod(service, "calculateRoll", trial, item)).isEqualByComparingTo("0.27896217");
        trial.setFromUnitId(1L);
        trial.setToUnitId(2L);
        assertThat(ReflectionTestUtils.<BigDecimal>invokeMethod(service, "calculateRoll", trial, item)).isEqualByComparingTo("3.58471545");
        // 米不能套用每码公斤数，隐藏原幅宽也不能试算。
        when(dict.lockActiveLabel("product_unit", 2L)).thenReturn("米");
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "calculateRoll", trial, item));
        when(dict.lockActiveLabel("product_unit", 2L)).thenReturn("码");
        when(fields.canView("materialItem", "fabricWidth")).thenReturn(false);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "calculateRoll", trial, item));
        // 恢复原扣重模式，继续验证非本档案单位拒绝。
        when(fields.canView("materialItem", "fabricWidth")).thenReturn(true);
        when(fields.canView("materialItem", "paperPot")).thenReturn(true);
        trial.setRollMode("NET_YARD");
        trial.setToUnitId(1L);
        trial.setFromUnitId(3L);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "calculateRoll", trial, item));
    }
}
