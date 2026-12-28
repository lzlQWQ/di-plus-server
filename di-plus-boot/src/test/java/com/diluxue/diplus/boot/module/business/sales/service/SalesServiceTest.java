package com.diluxue.diplus.boot.module.business.sales.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesOrderDao;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 销售单数量、金额、额度与状态的边界。 */
class SalesServiceTest {
    /** 执行流程：仅授权导出 -> 拒绝越权导入、隐藏组和失效来源 -> 恢复授权后允许草稿预览。 */
    @Test
    void rowWorkbookChecksOriginalScopeSourcesAndEditRights() {
        // 模拟真实的范围入口，允许原范围查询，不提供人员关联读取。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "sales"), SalesOrder.class);
        var orders = mock(SalesOrderDao.class);
        var scopes = mock(DataScopeOperations.class);
        var fields = mock(FieldAccess.class);
        var design = mock(PageDesignService.class);
        var sales = spy(new SalesService(orders, null, null, scopes, null, fields, null, null, design, null, null));
        when(scopes.query(ArgumentMatchers.<LambdaQueryWrapper<SalesOrder>>any(), any(), any(),
                ArgumentMatchers.<SFunction<SalesOrder, Long>>any())).thenAnswer(call -> call.getArgument(0));
        var document = new SalesOrder();
        document.id = 42L;
        document.status = "DRAFT";
        document.customerId = 51L;
        when(orders.selectOne(any())).thenReturn(document);
        // 整组授权和状态查看不代替独立导入与修改权限。
        doReturn(true).when(sales).authorized(anyString());
        doReturn(true).when(sales).granted("sales:order:query");
        doReturn(true).when(sales).granted("sales:order:export");
        var rows = List.of(orderLine());
        doReturn(rows).when(sales).children(42L);
        doNothing().when(sales).verifySources(document, rows, false, false);
        assertSame(rows, sales.rowWorkbook(42L, false).lines);
        verify(sales).verifySources(document, rows, false, false);
        verify(sales, never()).query(true);
        assertThrows(BusinessException.class, () -> sales.rowWorkbook(42L, true));
        doReturn(true).when(sales).granted("sales:order:import");
        assertThrows(BusinessException.class, () -> sales.rowWorkbook(42L, true));
        doReturn(true).when(sales).granted("sales:order:update");
        assertThrows(BusinessException.class, () -> sales.rowWorkbook(42L, true));
        // 有修改组权限后仍须复核状态和所有来源。
        when(fields.canEdit("salesOrder", "lines")).thenReturn(true);
        document.status = "APPROVED";
        assertThrows(BusinessException.class, () -> sales.rowWorkbook(42L, true));
        document.status = "DRAFT";
        doThrow(new BusinessException("来源已撤权")).doNothing().when(sales).verifySources(document, rows, true, false);
        assertThrows(BusinessException.class, () -> sales.rowWorkbook(42L, true));
        assertSame(rows, sales.rowWorkbook(42L, true).lines);
        doReturn(false).when(sales).authorized("lines");
        assertThrows(BusinessException.class, () -> sales.rowWorkbook(42L, false));
    }

    private static SalesLine orderLine() {
        var row = new SalesLine();
        row.id = 7L;
        row.skuId = 8L;
        row.po = "华东";
        row.quantity = BigDecimal.TEN;
        return row;
    }

    private static StockLine allocation(String quantity) {
        var row = new StockLine();
        row.salesLineId = 7L;
        row.skuId = 8L;
        row.po = "华东";
        row.quantity = new BigDecimal(quantity);
        return row;
    }

    @Test
    void quantitiesArePositiveAndPrecise() {
        assertEquals(new BigDecimal("0.00000001"),SalesService.decimal("0.00000001"));
        for (String text : List.of("-1","1E30","0.000000001","12345678901234567","")) {
            assertThrows(BusinessException.class,()->SalesService.decimal(text));
        }
        var row = orderLine();
        row.quantity = BigDecimal.ZERO;
        assertThrows(BusinessException.class,()->SalesService.calculate(new SalesOrder(),List.of(row)));
    }

    @Test
    void sumRoundedDetailAmountsAndPermitUnpricedLines() {
        var row = orderLine();
        row.quantity = SalesService.decimal("0.00000001");
        row.price = SalesService.decimal("1.005");
        var second = orderLine();
        var doc = new SalesOrder();
        SalesService.calculate(doc,List.of(row,second));
        assertEquals(BigDecimal.ZERO,second.price);
        assertEquals(new BigDecimal("10.00000001"),doc.totalQuantity);
        assertEquals(new BigDecimal("0.0000000101"),doc.totalAmount);
    }

    @Test
    void overflowIsRejectedBeforeInsert() {
        var row = orderLine();
        row.quantity = SalesService.decimal("9999999999999999.99999999");
        row.price = SalesService.decimal("9999999999999999.99999999");
        assertThrows(BusinessException.class,()->SalesService.calculate(new SalesOrder(),List.of(row)));
    }

    @Test
    void approvedAndClosedStatesAreDistinct() {
        assertEquals("APPROVED",SalesService.next("DRAFT","approve"));
        assertEquals("DRAFT",SalesService.next("APPROVED","unapprove"));
        assertEquals("CLOSED",SalesService.next("APPROVED","close"));
        assertEquals("APPROVED",SalesService.next("CLOSED","reopen"));
        assertEquals("VOID",SalesService.next("DRAFT","void"));
        for (String op : SalesService.TRANSITIONS) {
            assertThrows(BusinessException.class,()->SalesService.next("VOID",op));
        }
        assertThrows(BusinessException.class,()->SalesService.next("CLOSED","unapprove"));
        assertThrows(BusinessException.class,()->SalesService.next("APPROVED","void"));
    }

    @Test
    void splitReservationsShareTheSameLimitAndReleaseIsAllowed() {
        var used = Map.of(7L,new BigDecimal("4"));
        var pieces = List.of(allocation("5"),allocation("1"));
        SalesBridge.validate(pieces,List.of(orderLine()),used,true);
        pieces.getLast().quantity = new BigDecimal("1.00000001");
        assertThrows(BusinessException.class,()->SalesBridge.validate(pieces,List.of(orderLine()),used,true));
        SalesBridge.validate(pieces,List.of(orderLine()),used,false);
    }

    @Test
    void sourceCannotBeReusedOrCrossed() {
        var row = allocation("1");
        row.sourceLineId = 10L;
        assertThrows(BusinessException.class,()->SalesBridge.validate(List.of(row),List.of(orderLine()),Map.of(),true));
        row.sourceLineId = null;
        row.skuId = 9L;
        assertThrows(BusinessException.class,()->SalesBridge.validate(List.of(row),List.of(orderLine()),Map.of(),true));
        row.skuId = 8L;
        row.po = "华南";
        assertThrows(BusinessException.class,()->SalesBridge.validate(List.of(row),List.of(orderLine()),Map.of(),true));
    }
}
