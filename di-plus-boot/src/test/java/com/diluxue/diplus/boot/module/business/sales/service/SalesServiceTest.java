package com.diluxue.diplus.boot.module.business.sales.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesLineDao;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesUpdateDTO;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesOrderDao;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesCost;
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
        var sales = spy(new SalesService(null, orders, null, null, scopes, null, fields, null, null, design, null, null, null, null));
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
        assertEquals("SUBMITTED", SalesService.next("DRAFT", "submit"));
        assertEquals("DRAFT", SalesService.next("SUBMITTED", "withdraw"));
        assertEquals("APPROVED", SalesService.next("SUBMITTED", "approve"));
        assertEquals("APPROVED", SalesService.next("APPROVED", "finance"));
        assertThrows(BusinessException.class, () -> SalesService.next("SUBMITTED", "finance"));
        assertThrows(BusinessException.class, () -> SalesService.next("APPROVED", "withdraw"));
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

    /** 本单成本按行舍入并合计，失败时不生成利润预估。 */
    @Test
    void expenseAndMaterialRowsRequireQuantityAndRoundSeparately() {
        var cost = new SalesCost();
        cost.costItem = "面料";
        cost.costQuantity = new BigDecimal("0.00000001");
        cost.costPrice = new BigDecimal("1.005");
        var expense = new SalesCost();
        expense.costItem = "运费";
        expense.costQuantity = BigDecimal.ONE;
        expense.costPrice = new BigDecimal("1.11");
        assertEquals(new BigDecimal("1.1100000101"), SalesCosts.calculate(List.of(cost, expense)));
        expense.costQuantity = BigDecimal.ZERO;
        assertThrows(BusinessException.class, () -> SalesCosts.calculate(List.of(cost, expense)));
        expense.costQuantity = BigDecimal.ONE;
        expense.costPrice = null;
        assertThrows(BusinessException.class, () -> SalesCosts.calculate(List.of(expense)));
    }

    /** 同款的不同规格和 PO 同时审批，关行不扩选，重复、越单及越权行全部拒绝。 */
    @Test
    void selectionUsesActualStylesOnlyForStyleReview() {
        var first = orderLine();
        var second = orderLine();
        second.id = 10L;
        second.skuId = 11L;
        second.po = "华北";
        var third = orderLine();
        third.id = 12L;
        third.skuId = 13L;
        var rows = List.of(first, second, third);
        var mapping = Map.of(8L, 40L, 11L, 40L, 13L, 41L);
        assertEquals(List.of(first, second), SalesService.selection(rows, List.of(10L), mapping));
        assertEquals(List.of(second), SalesService.selection(rows, List.of(10L), null));
        assertEquals(rows, SalesService.selection(rows, List.of(10L, 12L), mapping));
        assertThrows(BusinessException.class, () -> SalesService.selection(rows, List.of(10L, 10L), mapping));
        assertThrows(BusinessException.class, () -> SalesService.selection(rows, List.of(7L, 99L), null));
        assertThrows(BusinessException.class, () -> SalesService.selection(rows, List.of(7L), Map.of(8L, 40L)));
    }

    /** 跨款分两次审核，只有最后一款执行一次自动化；财审不重复下达。 */
    @Test
    @SuppressWarnings("unchecked")
    void lastStyleOnlyRunsAutomationAndFinanceDoesNotReissue() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "sales"), SalesOrder.class);
        var orders = mock(SalesOrderDao.class);
        var lines = mock(SalesLineDao.class);
        var audit = mock(SalesAudit.class);
        var factory = (org.springframework.beans.factory.ObjectProvider<SalesAutomation>) mock(org.springframework.beans.factory.ObjectProvider.class);
        var automation = mock(SalesAutomation.class);
        when(factory.getObject()).thenReturn(automation);
        var sales = spy(new SalesService(null, orders, lines, null, mock(DataScopeOperations.class), null, null,
                null, null, null, audit, factory, mock(SalesCosts.class), null));
        var doc = new SalesOrder();
        doc.id = 42L;
        doc.status = "SUBMITTED";
        doc.version = 0;
        var first = orderLine();
        var second = orderLine();
        second.id = 17L;
        second.skuId = 18L;
        var rows = List.of(first, second);
        var firstSku = new ProductCustomerPriceVO();
        firstSku.setItemId(33L);
        firstSku.setSkuId(8L);
        var secondSku = new ProductCustomerPriceVO();
        secondSku.setItemId(44L);
        secondSku.setSkuId(18L);
        doReturn(true).when(sales).authorized(anyString());
        doReturn(true).when(sales).granted(anyString());
        doReturn(doc).when(sales).get(doc.id, true);
        doReturn(rows).when(sales).children(doc.id);
        doNothing().when(sales).verifySources(eq(doc), eq(rows), anyBoolean(), eq(true));
        doReturn(List.of(firstSku, secondSku)).when(sales).products(any(), isNull(), anyBoolean(), eq(true), eq(false));
        when(lines.updateById(any(SalesLine.class))).thenReturn(1);
        when(orders.update(eq(doc), any())).thenAnswer(call -> {
            doc.version++;
            return 1;
        });
        try (var session = mockStatic(RequestUtil.class)) {
            // 第一款审核后保持已提交，旧版本与整单直审均不可用。
            var start = new SalesUpdateDTO.Selection(doc.id, 0, List.of(first.id));
            sales.review("approveStyle", start);
            assertEquals("SUBMITTED", doc.status);
            verifyNoInteractions(automation);
            assertThrows(BusinessException.class, () -> sales.review("approveStyle", start));
            sales.review("approveStyle", new SalesUpdateDTO.Selection(doc.id, 1, List.of(second.id)));
            assertEquals("APPROVED", doc.status);
            sales.review("financeStyle", new SalesUpdateDTO.Selection(doc.id, 2, List.of(first.id)));
            assertFalse(doc.financeApproved);
            sales.review("financeStyle", new SalesUpdateDTO.Selection(doc.id, 3, List.of(second.id)));
            assertTrue(doc.financeApproved);
            sales.review("unfinanceStyle", new SalesUpdateDTO.Selection(doc.id, 4, List.of(first.id)));
            assertFalse(doc.financeApproved);
            assertFalse(first.styleFinanceApproved);
            assertTrue(second.styleFinanceApproved);
            verify(automation).approved(doc, rows);
            verifyNoMoreInteractions(automation);
            verify(audit, times(5)).record(eq(doc), anyString(), anyString());
            session.verify(RequestUtil::verifyCurrentSession, times(5));
        }
    }

    /** 关行只阻止继续消耗，保留原有库存单的反向操作。 */
    @Test
    void closedLineCannotBeConsumedButMayBeReleased() {
        var row = orderLine();
        row.lineClosed = true;
        var pieces = List.of(allocation("1"));
        assertThrows(BusinessException.class, () -> SalesBridge.validate(pieces, List.of(row), Map.of(), true));
        SalesBridge.validate(pieces, List.of(row), Map.of(), false);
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
