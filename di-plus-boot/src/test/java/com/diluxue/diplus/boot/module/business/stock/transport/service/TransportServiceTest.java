package com.diluxue.diplus.boot.module.business.stock.transport.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.boot.module.business.stock.packing.service.PackingService;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.entity.Transport;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static org.mockito.Mockito.*;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.stock.transport.controller.admin.TransportController;
import com.diluxue.diplus.boot.module.business.stock.transport.dao.TransportLineDao;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.entity.TransportLine;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService.Kind;
import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService.State;
import com.diluxue.diplus.base.module.support.repeatsubmit.annoation.RepeatSubmit;
import cn.dev33.satoken.annotation.SaCheckPermission;
import java.math.BigDecimal;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 装运业务不调用仓库及外部设备的定向回归。
 * @author DiPlus
 * @since 2026/12/29
 */
class TransportServiceTest {
    /** 原单逆向后仅允许已作废单据读取原有行，其他状态和写入仍须通过有效来源校验。 */
    @Test
    void voidHistoryUsesOnlyItsOwnStoredSources() {
        var packing = mock(PackingService.class);
        var stock = mock(StockService.class);
        var service = new TransportService(null, null, null, null, null, null, stock, null, null,
                null, packing, null, null, null, null);
        var doc = new Transport();
        doc.setId(7L);
        doc.setStatus("VOID");
        doc.setKind("PLAN");
        var row = source("ALLOCATE", 9L);
        row.setTransportId(doc.getId());
        when(stock.transportHistoryLabel(StockKind.allocate, 9L)).thenReturn("PH1");
        when(stock.transportHistoryLabel(StockKind.sale, 9L)).thenReturn("XS1");
        when(packing.transportHistoryLabel(9L)).thenReturn("ZX1");
        assertEquals("PH1", ReflectionTestUtils.invokeMethod(service, "historyLabel", doc, row, false));
        row.setSourceType("SALE");
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "historyLabel", doc, row, false));
        doc.setKind("CABINET");
        assertEquals("XS1", ReflectionTestUtils.invokeMethod(service, "historyLabel", doc, row, false));
        row.setSourceType("PACKING");
        assertEquals("ZX1", ReflectionTestUtils.invokeMethod(service, "historyLabel", doc, row, false));
        row.setTransportId(6L);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "historyLabel", doc, row, false));
        verify(packing).transportHistoryLabel(9L);
        row.setTransportId(doc.getId());
        row.setSourceType("SALE");
        ReflectionTestUtils.invokeMethod(service, "historyLabel", doc, row, true);
        verify(stock).transportSources(StockKind.sale, null, 9L, true);
        doc.setStatus("DRAFT");
        ReflectionTestUtils.invokeMethod(service, "historyLabel", doc, row, false);
        verify(stock).transportSources(StockKind.sale, null, 9L, false);
        verify(stock).transportHistoryLabel(StockKind.sale, 9L);
    }

    /** 柜单占量复核只需要计划与来源两条读路径。 */
    private TransportService cabinet(TransportLineDao lines, PackingService packing) {
        return new TransportService(null, lines, null, null, null, null, null, null, null, null,
                packing, null, null, null, null);
    }

    /** 组装一条实际装柜量，两个来源的单据键不相同。 */
    private TransportLine source(String type, long id) {
        var row = new TransportLine();
        row.setSourceType(type);
        row.setSourceId(id);
        row.setQuantity(BigDecimal.ONE);
        return row;
    }

    /** 同柜同时提交原销售和装箱两种来源，应在读取其他柜单前拒绝。 */
    @Test
    void duplicateSalesAndPackingWithinOneCabinet() {
        var lines = mock(TransportLineDao.class);
        var packing = mock(PackingService.class);
        when(packing.transportLinks(Set.of(20L), Set.of(10L))).thenReturn(Map.of(10L, 20L));
        var service = cabinet(lines, packing);
        var rows = List.of(source("SALE", 10), source("PACKING", 20));
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifyBundles", rows));
        verifyNoInteractions(lines);
    }

    /** 两柜分别取另一种来源应互斥，原柜作废或草稿移除旧行后才能换来源。 */
    @Test
    void alternateCabinetSourceRequiresReleasedReservation() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "cabinet"), TransportLine.class);
        var packing = mock(PackingService.class);
        when(packing.transportLinks(Set.of(20L), Set.of())).thenReturn(Map.of(10L, 20L));
        when(packing.transportLinks(Set.of(), Set.of(10L))).thenReturn(Map.of(10L, 20L));
        for (boolean sale : List.of(true, false)) {
            var lines = mock(TransportLineDao.class);
            var service = cabinet(lines, packing);
            var rows = List.of(sale ? source("SALE", 10) : source("PACKING", 20));
            when(lines.exists(any())).thenAnswer(call -> {
                LambdaQueryWrapper<TransportLine> query = call.getArgument(0);
                var sql = query.getSqlSegment();
                assertTrue(sql.contains("deleted = 0 AND status <> 'VOID'"));
                assertTrue(sql.contains("source_type") && sql.contains("source_id"));
                var values = query.getParamNameValuePairs().values();
                assertTrue(values.contains(sale ? "PACKING" : "SALE"));
                assertTrue(values.contains(sale ? 20L : 10L));
                return true;
            }).thenReturn(false);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifyBundles", rows));
            ReflectionTestUtils.invokeMethod(service, "verifyBundles", rows);
            verify(lines, times(2)).exists(any());
        }
    }

    /** 逻辑删除后重加必须按同单、同源、同版本恢复，禁止覆盖历史创建信息。 */
    @Test
    void restoreDeletedSourceOnly() throws Exception {
        var config = new Configuration();
        var path = "/mapper/business/stock/transport/TransportLineDao.xml";
        try (var stream = getClass().getResourceAsStream(path)) {
            assertNotNull(stream);
            new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
        }
        var statement = config.getMappedStatement(TransportLineDao.class.getName() + ".restore");
        var sql = statement.getBoundSql(java.util.Map.of("row", new TransportLine())).getSql();
        for (var key : java.util.List.of("transport_id", "source_type", "source_id", "version")) {
            assertTrue(sql.contains("AND " + key + " = ?"));
        }
        assertTrue(sql.contains("AND deleted = 1"));
        assertTrue(sql.contains("version = version + 1"));
        assertFalse(sql.contains("create_by"));
        assertFalse(sql.contains("create_time"));
    }

    /** 同一行逐箱取整 -> 检查尾箱、非法容量、分数和超限。 */
    @Test
    void wholePiecesOnly() {
        assertEquals(3, TransportService.boxes(new BigDecimal("21.000000"), 10));
        assertEquals(2, TransportService.boxes(BigDecimal.TEN, 5));
        assertNull(TransportService.boxes(new BigDecimal("0.5"), null));
        assertThrows(BusinessException.class, () -> TransportService.boxes(BigDecimal.ONE, 0));
        assertThrows(BusinessException.class, () -> TransportService.boxes(new BigDecimal("1.00001"), 10));
        assertThrows(BusinessException.class, () -> TransportService.boxes(new BigDecimal("3000000000"), 1));
    }

    /** 任务来源互斥 -> 提交、派工、完结及逆向只能逐级进行。 */
    @Test
    void dispatchRequiresApprovalAndAssignment() {
        assertEquals(State.SUBMITTED, TransportService.next(Kind.DISPATCH, State.DRAFT, "submit"));
        assertEquals(State.APPROVED, TransportService.next(Kind.DISPATCH, State.SUBMITTED, "approve"));
        assertEquals(State.ASSIGNED, TransportService.next(Kind.DISPATCH, State.APPROVED, "dispatch"));
        assertEquals(State.FINISHED, TransportService.next(Kind.DISPATCH, State.ASSIGNED, "finish"));
        assertEquals(State.ASSIGNED, TransportService.next(Kind.DISPATCH, State.FINISHED, "reopen"));
        assertEquals(State.APPROVED, TransportService.next(Kind.DISPATCH, State.ASSIGNED, "recall"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.DISPATCH, State.APPROVED, "finish"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.CABINET, State.APPROVED, "dispatch"));
    }

    /** 转单后不能重复转或直接撤审 -> 先撤转再撤审。 */
    @Test
    void receiptConversionCannotReplay() {
        assertEquals(State.CONVERTED, TransportService.next(Kind.INBOUND, State.APPROVED, "convert"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.INBOUND, State.CONVERTED, "convert"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.INBOUND, State.CONVERTED, "unapprove"));
        assertEquals(State.APPROVED, TransportService.next(Kind.INBOUND, State.CONVERTED, "cancelConversion"));
        assertEquals(State.SUBMITTED, TransportService.next(Kind.INBOUND, State.APPROVED, "unapprove"));
        assertEquals(State.DRAFT, TransportService.next(Kind.INBOUND, State.SUBMITTED, "withdraw"));
        assertEquals(State.VOID, TransportService.next(Kind.INBOUND, State.DRAFT, "void"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.AIR, State.VOID, "submit"));
        assertThrows(BusinessException.class, () -> TransportService.next(Kind.BOOKING, State.APPROVED, "convert"));
    }

    /** 数量精度及标识长度在绑定前保持文本 -> 按白名单转换。 */
    @Test
    void numbersRemainExact() {
        assertEquals(9007199254740993L, TransportService.parse("sourceId", "9007199254740993"));
        assertEquals(new BigDecimal("123456789123.000001"), TransportService.parse("quantity", "123456789123.000001"));
        assertThrows(BusinessException.class, () -> TransportService.parse("quantity", "1.1234567"));
        assertThrows(BusinessException.class, () -> TransportService.parse("sourceId", "0"));
        assertThrows(BusinessException.class, () -> TransportService.parse("kind", "PURCHASE"));
        assertThrows(BusinessException.class, () -> TransportService.parse("date", "2026-02-29"));
    }

    /** 反射核查所有入口受查询授权保护 -> 任何写入必须具有独立权限及防重复提交。 */
    @Test
    void controllerDoesNotInheritWriteFromQuery() {
        for (var method : TransportController.class.getDeclaredMethods()) {
            var permissions = method.getAnnotation(SaCheckPermission.class);
            assertNotNull(permissions, method.getName());
            assertTrue(Arrays.asList(permissions.value()).contains("stock:transport:query"));
            if (method.isAnnotationPresent(GetMapping.class)) continue;
            assertTrue(permissions.value().length >= 2);
            assertTrue(method.isAnnotationPresent(RepeatSubmit.class));
        }
    }
}
