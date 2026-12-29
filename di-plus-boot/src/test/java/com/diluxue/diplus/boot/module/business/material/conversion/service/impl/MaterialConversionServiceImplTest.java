package com.diluxue.diplus.boot.module.business.material.conversion.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.vo.MaterialConversionVO;
import com.diluxue.diplus.boot.module.business.material.conversion.dao.MaterialConversionDao;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.MaterialConversionUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.query.MaterialConversionQueryDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.entity.MaterialConversionEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/**
 * 固定比例及克重幅宽公式的正反向计算。
 * @author Codex
 * @since 2026/12/23
 */
class MaterialConversionServiceImplTest {
    /** 历史原单与状态可见后才返回，不能由外部传入其他类型或记录编号。 */
    @Test
    void historyOnlyReadsTheSelectedRecord() {
        var fields = mock(FieldAccess.class);
        var service = spy(new MaterialConversionServiceImpl(fields, null));
        var logs = mock(DataChangeLogDao.class);
        ReflectionTestUtils.setField(service, "logs", logs);
        assertThrows(BusinessException.class, () -> service.history(8L));
        verifyNoInteractions(logs);
        when(fields.canView("materialConversion", "disabledFlag")).thenReturn(true);
        doReturn(new MaterialConversionVO()).when(service).queryDetail(8L);
        var record = new DataChangeLogVO();
        record.setOperation("调整单位换算顺序");
        when(logs.queryByTarget(any(), argThat(query -> query.getBusinessType() == 1095 && query.getTargetDataId().equals(8L))))
                .thenReturn(java.util.List.of(record));
        var history = service.history(8L);
        verify(service).queryDetail(8L);
        assertEquals(java.util.List.of(new MaterialConversionVO.History(null, "调整单位换算顺序")), history);
    }

    /** 顺序调整只允许授权版本，越界和重放均不触发相邻行写入。 */
    @Test
    @SuppressWarnings("unchecked")
    void requiresVisibleOrderAndMatchingVersion() {
        // 用代理捕获每一行应产生的独立审计操作。
        var fields = mock(FieldAccess.class);
        var service = new MaterialConversionServiceImpl(fields, null);
        var dao = mock(MaterialConversionDao.class);
        var writer = mock(MaterialConversionService.class);
        ObjectProvider<MaterialConversionService> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(writer);
        ReflectionTestUtils.setField(service, "audited", provider);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        var first = new MaterialConversionEntity();
        first.setId(8L);
        first.setVersion(3);
        first.setSortOrder(1);
        var second = new MaterialConversionEntity();
        second.setId(12L);
        second.setSortOrder(2);
        when(dao.lockOrdered()).thenReturn(java.util.List.of(first, second));
        var request = new MaterialConversionUpdateDTO.Position();
        request.setId(8L);
        request.setDirection("up");
        request.setVersion(3);
        assertThrows(BusinessException.class, () -> service.updatePosition(request));
        verifyNoInteractions(dao);
        when(fields.canView("materialConversion", "sortOrder")).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.updatePosition(request));
        request.setDirection("down");
        request.setVersion(2);
        assertThrows(BusinessException.class, () -> service.updatePosition(request));
        verifyNoInteractions(writer);
        request.setVersion(3);
        service.updatePosition(request);
        verify(writer).applyPosition(first, 2);
        verify(writer).applyPosition(second, 1);
    }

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
        assertEquals("0.66666667", MaterialConversionServiceImpl.convert(row, null, trial).toPlainString());
        trial.setReverse(true);
        assertEquals("6.00000000", MaterialConversionServiceImpl.convert(row, null, trial).toPlainString());
        trial.setQuantity(BigDecimal.ZERO);
        assertEquals(0, MaterialConversionServiceImpl.convert(row, null, trial).signum());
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
        var formula = MaterialConversionServiceImpl.weightFormula("公斤", "米");
        assertThrows(BusinessException.class, () -> MaterialConversionServiceImpl.convert(row, formula, trial));
        // 一米五的幅宽，每米布重三百克。
        trial.setFabricWidth(new BigDecimal("150"));
        assertEquals("10.00000000", MaterialConversionServiceImpl.convert(row, formula, trial).toPlainString());
        trial.setReverse(true);
        trial.setQuantity(BigDecimal.TEN);
        assertEquals("3.00000000", MaterialConversionServiceImpl.convert(row, formula, trial).toPlainString());
    }

    /** 步骤一 -> 对照旧公式逐一核对基数 -> 步骤二 -> 交换两端并反算，验证不重复折算。 */
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({
            "kg,码,200,150,0.27432000",
            "磅,米,200,150,0.66138000",
            "LBS,YDS,200,150,0.60476587",
            "公斤,平方米,200,,0.20000000",
            "斤,条,132,150,1.50000000",
            "斤,厘米,132,,0.01000000"
    })
    void matchesUnitSpecificFormulas(String mass, String measure, BigDecimal weight, BigDecimal width, String expected) {
        // 以单位长度或面积反算对应的采购重量，必要时输入幅宽。
        var row = new MaterialConversionEntity();
        row.setByWeight(true);
        var trial = new MaterialConversionQueryDTO.Trial();
        trial.setReverse(true);
        trial.setQuantity(BigDecimal.ONE);
        trial.setGramWeight(weight);
        trial.setFabricWidth(width);
        var forward = MaterialConversionServiceImpl.weightFormula(mass, measure);
        assertEquals(expected, MaterialConversionServiceImpl.convert(row, forward, trial).toPlainString());
        // 采购、工艺互换，正向计算应与原方向的反算一致。
        trial.setReverse(false);
        var inverse = MaterialConversionServiceImpl.weightFormula(measure, mass);
        assertEquals(expected, MaterialConversionServiceImpl.convert(row, inverse, trial).toPlainString());
        trial.setGramWeight(BigDecimal.ZERO);
        assertThrows(BusinessException.class, () -> MaterialConversionServiceImpl.convert(row, inverse, trial));
    }

    /** 单位显示名不能通过包含关系误匹配。 */
    @Test
    void rejectsUnrelatedDimensions() {
        assertThrows(BusinessException.class, () -> MaterialConversionServiceImpl.weightFormula("公斤", "厘米"));
        assertThrows(BusinessException.class, () -> MaterialConversionServiceImpl.weightFormula("公斤", "件"));
        assertThrows(BusinessException.class, () -> MaterialConversionServiceImpl.weightFormula("码", "米"));
    }
}
