package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import org.springframework.test.util.ReflectionTestUtils;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionBomAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionMeasurementAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDetail;
import java.math.BigDecimal;
import java.util.*;
import static com.diluxue.diplus.boot.module.business.sample.service.SampleProductionSections.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 样品订单技术资料映射和转产复核测试。
 * @author Codex
 * @since 2026/12/31
 */
class SampleProductionSectionsTest {
    /** 默认不复制，允许按任意顺序选择两组，拒绝未知、重复或空白组。 */
    @Test
    void groupsAreExplicitAndIndependent() {
        assertTrue(selected(null).isEmpty());
        assertEquals(Set.of(BOM), selected("productionBom"));
        assertEquals(Set.of(MEASUREMENTS), selected("measurements"));
        assertEquals(GROUPS, selected("measurements,productionBom"));
        for (var text : List.of("", "productionBom,", ",measurements", "materials", "productionBom,productionBom",
                "measurements,crafts", "productionBom, measurements")) {
            assertThrows(BusinessException.class, () -> selected(text));
        }
        assertDoesNotThrow(() -> verify(Set.of(), Map.of(), new TradeOrderAddDTO()));
    }

    /** 一组撤权不连带另一组，恢复后仍按两端真实授权重新计算。 */
    @Test
    void rechecksSourceTargetAndReferenceGrantsPerGroup() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        assertFalse(canCarry(BOM, fields, key -> !key.equals("spec")));
        assertTrue(canCarry(MEASUREMENTS, fields, key -> !key.equals("actualValue")));
        when(fields.canView("productionOrderBom", "materialName")).thenReturn(false);
        assertFalse(canCarry(BOM, fields, key -> true));
        when(fields.canView("productionOrderBom", "materialName")).thenReturn(true);
        assertTrue(canCarry(BOM, fields, key -> true));
        when(fields.canEdit("productionOrderMeasurementCreate", "tolerance")).thenReturn(false);
        assertFalse(canCarry(MEASUREMENTS, fields, key -> true));
        when(fields.canEdit("productionOrderMeasurementCreate", "tolerance")).thenReturn(true);
        when(fields.canView("productItemSize", "disabledFlag")).thenReturn(false);
        assertFalse(canCarry(MEASUREMENTS, fields, key -> true));
        when(fields.canView("productItemSize", "disabledFlag")).thenReturn(true);
        when(fields.canEdit("productionOrderCreate", "sizeUnit")).thenReturn(false);
        assertFalse(canCarry(MEASUREMENTS, fields, key -> true));
        assertTrue(canCarry(BOM, fields, key -> true));
    }

    /** 可选档案未获授权可以省略；应用会话失效及其他异常仍须中止请求。 */
    @Test
    void optionalRouteCannotHideExpiredSessionOrOtherFailures() {
        var key = "GET /openapi/product/item/{id}";
        try {
            RequestUtil.setOpenAccount(81L);
            RequestUtil.setOpenRouteVerifier(route -> { throw new BusinessException(UserErrorCode.NO_PERMISSION); });
            assertFalse(ReflectionTestUtils.<Boolean>invokeMethod(SampleService.class, "productionRoute", key));
            RequestUtil.setOpenRouteVerifier(route -> { throw new BusinessException(UserErrorCode.PARAM_ERROR); });
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(SampleService.class, "productionRoute", key));
            RequestUtil.setSessionVerifier(() -> { throw new BusinessException(UserErrorCode.NO_PERMISSION); });
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(SampleService.class, "productionRoute", key));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 样单用料只含全款单耗，模拟单耗小数、原行和动态值。 */
    private SampleDetail material(Long id) {
        var row = new SampleDetail();
        row.id = 71L;
        row.materialId = id;
        row.quantity = new BigDecimal("0.12345678");
        row.spec = "特厚";
        row.lossRate = new BigDecimal("0.00000000");
        row.lineRemark = "原样";
        row.setRowExtensions(Map.of("hidden", List.of("旧动态值")));
        return row;
    }

    /** 对应的生产订单行允许填写生产专属资料和独立动态列。 */
    private ProductionBomAddDTO submitted(Long id) {
        var row = new ProductionBomAddDTO();
        row.setItemId(91L);
        row.setMaterialId(id);
        row.setQuantity(new BigDecimal("0.12345678"));
        row.setLossRate(BigDecimal.ZERO);
        row.setSpecName("特厚");
        row.setRemark("原样");
        row.setMateSource("客供");
        row.setUnitName("米");
        row.setRowExtensions(Map.of("new", List.of("生产填报")));
        return row;
    }

    /** 物料失效时不能跳过失效行，也不能带出样单行键与动态值。 */
    @Test
    void previewIsWholeAndContainsOnlyFixedColumns() {
        var rows = List.of(material(37L), material(39L));
        var labels = Map.of(37L, "M · 面料", 39L, "A · 辅料");
        assertTrue(materials(91L, rows, Map.of(37L, "M · 面料")).isEmpty());
        var preview = materials(91L, rows, labels);
        assertEquals(2, preview.size());
        assertEquals(Map.of("itemId", "91", "materialId", "37", "quantity", "0.12345678", "materialLabel", "M · 面料",
                "lossRate", "0", "specName", "特厚", "remark", "原样"), preview.getFirst());
        rows.getLast().spec = "规".repeat(161);
        assertTrue(materials(91L, rows, labels).isEmpty());
    }

    /** 提交复核当前可见组、行数、行序、来源列以及全款适用范围。 */
    @Test
    void preventsReorderingRemovalOverwriteAndNarrowingTheWholeOrder() {
        var source = Map.of(BOM, materials(91L, List.of(material(37L), material(39L)), Map.of(37L, "M", 39L, "A")));
        var input = new TradeOrderAddDTO();
        var selected = Set.of(BOM);
        var first = submitted(37L);
        var second = submitted(39L);
        input.setProductionBom(List.of(first, second));
        assertDoesNotThrow(() -> verify(selected, source, input));
        assertThrows(BusinessException.class, () -> verify(GROUPS, source, input));
        assertThrows(BusinessException.class, () -> verify(selected, Map.of(), input));
        input.setProductionBom(List.of(first));
        assertThrows(BusinessException.class, () -> verify(selected, source, input));
        input.setProductionBom(List.of(second, first));
        assertThrows(BusinessException.class, () -> verify(selected, source, input));
        input.setProductionBom(List.of(first, second));
        first.setStyleColor("米白");
        assertThrows(BusinessException.class, () -> verify(selected, source, input));
        first.setStyleColor(null);
        first.setChildItemId(99L);
        assertThrows(BusinessException.class, () -> verify(selected, source, input));
        first.setChildItemId(null);
        first.setPo("PO1");
        assertThrows(BusinessException.class, () -> verify(selected, source, input));
        first.setPo(null);
        first.setLossRate(BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> verify(selected, source, input));
        first.setLossRate(BigDecimal.ZERO);
        first.setQuantity(BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> verify(selected, source, input));
    }

    /** 标准与实测使用不同数值，避免实测误带入生产。 */
    private SampleDetail measurement() {
        var source = new SampleDetail();
        source.measureSize = "中码";
        source.measurePart = "胸围";
        source.standardValue = new BigDecimal("75.00000000");
        source.actualValue = new BigDecimal("77.50000000");
        source.tolerance = new BigDecimal("0.20");
        return source;
    }

    /** 创建主款启用尺码。 */
    private ProductItemSizeEntity size(String name, String code) {
        var size = new ProductItemSizeEntity();
        size.setItemId(91L);
        size.setDisabledFlag(false);
        size.setName(name);
        size.setCode(code);
        return size;
    }

    /** 尺码缺失、同名、同编码、停用、跨款或同一部位重复时不做部分映射。 */
    @Test
    void measurementsNeedOneActiveUnambiguousStyleSize() {
        var source = measurement();
        var rows = List.of(source);
        var size = size("中码", "M");
        assertTrue(measurements(91L, rows, List.of()).isEmpty());
        assertTrue(measurements(91L, rows, List.of(size, size("中码", "M2"))).isEmpty());
        assertTrue(measurements(91L, rows, List.of(size, size("大码", "M"))).isEmpty());
        assertTrue(measurements(91L, List.of(source, measurement()), List.of(size)).isEmpty());
        size.setDisabledFlag(true);
        assertTrue(measurements(91L, rows, List.of(size)).isEmpty());
        size.setDisabledFlag(false);
        assertTrue(measurements(92L, rows, List.of(size)).isEmpty());
        source.standardValue = null;
        assertTrue(measurements(91L, rows, List.of(size)).isEmpty());
    }

    /** 尺寸只取标准值，单位由生产端指定。两组组合提交任一失效均失败。 */
    @Test
    void requiresSizeUnitAndRechecksBothGroupsWithOnlyStandardValues() {
        var sizes = measurements(91L, List.of(measurement()), List.of(size("中码", "M")));
        assertEquals(List.of(Map.of("itemId", "91", "position", "胸围", "sizeCode", "M", "value", "75", "tolerance", "0.2")), sizes);
        var source = Map.of(MEASUREMENTS, sizes, BOM, materials(91L, List.of(material(37L)), Map.of(37L, "M")));
        var input = new TradeOrderAddDTO();
        var row = new ProductionMeasurementAddDTO();
        row.setItemId(91L);
        row.setPosition("胸围");
        row.setSizeCode("M");
        row.setValue(new BigDecimal("75.00"));
        row.setTolerance(new BigDecimal("0.20"));
        row.setMethod("平铺");
        input.setMeasurements(List.of(row));
        input.setProductionBom(List.of(submitted(37L)));
        assertThrows(BusinessException.class, () -> verify(GROUPS, source, input));
        input.setSizeUnit("　");
        assertThrows(BusinessException.class, () -> verify(GROUPS, source, input));
        input.setSizeUnit("厘".repeat(51));
        assertThrows(BusinessException.class, () -> verify(GROUPS, source, input));
        input.setSizeUnit("厘米");
        assertDoesNotThrow(() -> verify(GROUPS, source, input));
        row.setValue(new BigDecimal("77.5"));
        assertThrows(BusinessException.class, () -> verify(GROUPS, source, input));
        row.setValue(new BigDecimal("75"));
        row.setSizeCode("L");
        assertThrows(BusinessException.class, () -> verify(GROUPS, source, input));
        assertDoesNotThrow(() -> verify(Set.of(BOM), source, input));
    }
}
