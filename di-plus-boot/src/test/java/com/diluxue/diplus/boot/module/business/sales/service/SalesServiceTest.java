package com.diluxue.diplus.boot.module.business.sales.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.order.custom.service.CustomOrderService;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicyService;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesCorrectionDTO;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesLineDao;
import com.diluxue.diplus.boot.module.business.sales.domain.dto.SalesUpdateDTO;
import com.diluxue.diplus.boot.module.business.sales.dao.SalesOrderDao;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesCost;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesProduction;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.UncategorizedSQLException;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 销售单数量、金额、额度与状态的边界。 */
class SalesServiceTest {
    /** 按部门模拟操作范围 -> 解析实际映射 SQL -> 验证行锁冲突和其他数据库故障分别处理。 */
    @Test
    void stockLocksSalesOrderWithoutWaitingAndPreservesScope() throws Exception {
        var config = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(config, "sales-lock"), SalesOrder.class);
        var resource = "mapper/business/sales/SalesOrderDao.xml";
        try (var stream = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(stream, config, resource, config.getSqlFragments()).parse();
        }
        var statement = config.getMappedStatement(SalesOrderDao.class.getName() + ".lockForStock", false);
        assertTrue(statement.isFlushCacheRequired());
        assertFalse(statement.isUseCache());
        var orders = mock(SalesOrderDao.class);
        var scopes = mock(DataScopeOperations.class);
        var sales = spy(new SalesService(null, orders, null, null, scopes, null, null, null, null, null, null, null, null, null));
        doReturn(false).when(sales).granted("sales:order:query");
        assertThrows(BusinessException.class, () -> sales.lockForStock(42L));
        verifyNoInteractions(orders);
        doReturn(true).when(sales).granted("sales:order:query");
        when(scopes.query(ArgumentMatchers.<LambdaQueryWrapper<SalesOrder>>any(), any(), any()))
                .thenAnswer(call -> call.<LambdaQueryWrapper<SalesOrder>>getArgument(0).eq(SalesOrder::getDepartmentId, 8L));
        var document = new SalesOrder();
        var failure = new DataAccessResourceFailureException("连接故障");
        when(orders.lockForStock(any())).thenAnswer(call -> {
            var bound = statement.getBoundSql(Map.of("ew", call.getArgument(0)));
            var sql = bound.getSql().replaceAll("\\s+", " ").trim();
            assertTrue(sql.contains("WHERE deleted = 0 AND (id = ? AND department_id = ?)"), sql);
            assertTrue(sql.endsWith("FOR UPDATE NOWAIT"), sql);
            return document;
        }).thenReturn(null)
                .thenThrow(new UncategorizedSQLException("lock", null, new SQLException("NOWAIT", "HY000", 3572)))
                .thenThrow(new PessimisticLockingFailureException("lock conflict")).thenThrow(failure);
        assertSame(document, sales.lockForStock(42L));
        assertEquals("订单不存在或不可见", assertThrows(BusinessException.class, () -> sales.lockForStock(42L)).getMessage());
        for (int i = 0; i < 2; i++) {
            assertEquals("销售订单正在办理，请刷新后重试",
                    assertThrows(BusinessException.class, () -> sales.lockForStock(42L)).getMessage());
        }
        assertSame(failure, assertThrows(DataAccessResourceFailureException.class, () -> sales.lockForStock(42L)));
    }

    /** 仅按两端实际行键追溯销售条码，目标归属、销售范围或产品失配均不得回显。 */
    @Test
    void productionSourceIsReadOnlyAndDualScoped() {
        var config = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(config, "sales-source"), SalesOrder.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(config, "sales-source-line"), SalesLine.class);
        var orders = mock(SalesOrderDao.class);
        var lines = mock(SalesLineDao.class);
        var sales = spy(new SalesService(null, orders, lines, null, null, null, null, null, null, null, null, null, null, null));
        var target = new OrderLineEntity();
        target.setId(100L);
        target.setOrderId(11L);
        target.setItemId(77L);
        doReturn(false).when(sales).canReadProductionSource();
        assertTrue(sales.productionSourceBarcodes(List.of(target)).isEmpty());
        verifyNoInteractions(lines, orders);
        doReturn(true).when(sales).canReadProductionSource();
        var link = new SalesProduction();
        link.setId(100L);
        link.setProductionId(19L);
        link.setSalesId(8L);
        link.setSalesLineId(9L);
        when(lines.productionSources(Set.of(100L))).thenReturn(List.of(link));
        assertTrue(sales.productionSourceBarcodes(List.of(target)).isEmpty());
        verifyNoInteractions(orders);
        link.setProductionId(11L);
        doAnswer(call -> new LambdaQueryWrapper<>(SalesOrder.class)).when(sales).query(true);
        var sale = new SalesOrder();
        sale.id = 8L;
        when(orders.selectList(any())).thenReturn(List.of(), List.of(sale));
        assertTrue(sales.productionSourceBarcodes(List.of(target)).isEmpty());
        var source = new SalesLine();
        source.id = 9L;
        source.orderId = 8L;
        source.skuId = 14L;
        when(lines.selectList(any())).thenReturn(List.of(source));
        var sku = new ProductCustomerPriceVO();
        sku.setSkuId(14L);
        sku.setItemId(77L);
        sku.setBarcode("000088");
        doReturn(List.of(sku)).when(sales).products(List.of(14L), null, false, false, false);
        assertEquals(Map.of(100L, "000088"), sales.productionSourceBarcodes(List.of(target)));
        assertNull(target.getSkuId());
        assertNull(target.getSkuBarcode());
        source.orderId = 88L;
        assertTrue(sales.productionSourceBarcodes(List.of(target)).isEmpty());
        source.orderId = 8L;
        sku.setItemId(88L);
        assertTrue(sales.productionSourceBarcodes(List.of(target)).isEmpty());
        sku.setItemId(77L);
        sku.setBarcode(null);
        assertTrue(sales.productionSourceBarcodes(List.of(target)).isEmpty());
    }

    /** 只按未关闭的整件订单签发，防止重号、分数件及整单超限。 */
    @Test
    void issueCodesRequiresWholeUnissuedLines() {
        var red = new SalesLine();
        red.quantity = new BigDecimal("2.000");
        var green = new SalesLine();
        green.quantity = new BigDecimal("4998");
        var rows = List.of(red, green);
        assertEquals(5000, SalesService.issueQuantity(rows));
        red.quantity = new BigDecimal("3");
        assertThrows(BusinessException.class, () -> SalesService.issueQuantity(rows));
        red.quantity = new BigDecimal("1.5");
        assertThrows(BusinessException.class, () -> SalesService.issueQuantity(rows));
        red.quantity = BigDecimal.ONE;
        red.lineClosed = true;
        assertThrows(BusinessException.class, () -> SalesService.issueQuantity(rows));
        red.lineClosed = false;
        red.pendingPieceCodes = List.of("UC01");
        assertThrows(BusinessException.class, () -> SalesService.issueQuantity(rows));
    }

    /** 分批领码后只保留尾段，禁止超领和零领。 */
    @Test
    void distributesPendingCodesExactlyOnce() {
        var row = new SalesLine();
        row.pendingPieceCodes = List.of("UC01", "UC02", "UC03");
        assertEquals(List.of("UC01", "UC02"), SalesBridge.take(row, new BigDecimal("2.0")));
        assertEquals(List.of("UC03"), row.pendingPieceCodes);
        assertThrows(BusinessException.class, () -> SalesBridge.take(row, new BigDecimal("2")));
        assertThrows(BusinessException.class, () -> SalesBridge.take(row, BigDecimal.ZERO));
        assertThrows(BusinessException.class, () -> SalesBridge.take(row, new BigDecimal("0.5")));
        assertEquals(List.of("UC03"), SalesBridge.take(row, BigDecimal.ONE));
        assertFalse(SalesService.pending(row));
    }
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

    /** 执行流程：锁定原销售行 -> 同款换码、跨款替换并增行 -> 仅核验新增关联，拒绝后终止保存。 */
    @Test
    void salesChecksNewStylesByOriginalLineBeforeMergeMutatesTheSku() {
        // 使用真实合并、计算与来源核验，模拟当前人有权修改销售草稿。
        var design = mock(PageDesignService.class);
        var sales = spy(new SalesService(null, null, null, null, null, null, null, null, null, design, null, null, null, null));
        var policy = mock(ProductItemPolicyService.class);
        org.springframework.test.util.ReflectionTestUtils.setField(sales, "itemPolicy", policy);
        doNothing().when(sales).require("update");
        doReturn(true).when(sales).authorized("status");
        doNothing().when(sales).writable(anyString(), eq(false));
        // 已锁定的草稿及其两个原始明细，合并会原地修改 SKU。
        var doc = new SalesOrder();
        doc.id = 42L;
        doc.status = "DRAFT";
        doc.version = 1;
        doc.customerId = 51L;
        doc.date = doc.dueDate = java.time.LocalDate.of(2026, 12, 31);
        doReturn(doc).when(sales).get(42L, true);
        var first = orderLine();
        var second = orderLine();
        second.id = 17L;
        second.skuId = 18L;
        doReturn(List.of(first, second)).when(sales).children(42L);
        // 客户和新旧规格均按锁定的原来源查询，禁止新增第二轮商品查询。
        doReturn(List.of(new CustomerArchiveEntity())).when(sales).clients(eq(List.of(51L)), isNull(), anyBoolean(), eq(true), eq(false));
        doReturn(List.of(skuForOrder(8L, 33L), skuForOrder(18L, 44L))).when(sales)
                .products(List.of(8L, 18L), null, false, true, false);
        doReturn(List.of(skuForOrder(9L, 33L), skuForOrder(19L, 55L), skuForOrder(28L, 44L))).when(sales)
                .products(List.of(9L, 19L, 28L), null, true, true, false);
        // 原行 7 仅换同款规格，原行 17 换款。新增行即使款号曾出现在旧单也要校验。
        var same = new SalesUpdateDTO.Item();
        same.setId(7L);
        same.put("skuId", "9");
        var changed = new SalesUpdateDTO.Item();
        changed.setId(17L);
        changed.put("skuId", "19");
        var added = new SalesUpdateDTO.Item();
        added.put("skuId", "28");
        added.put("quantity", "1");
        // 故意调序，确保按旧行标识比较。
        var input = new SalesUpdateDTO();
        input.setId(42L);
        input.setVersion(1);
        input.setLines(List.of(changed, same, added));
        // 只允许触发一次批量校验，不能将同款换码的 33 误判为换款。
        var denied = new BusinessException("款号未允许下单");
        doThrow(denied).when(policy).requireOrderable(BizOrderTypeEnum.SALES_ORDER, Set.of(44L, 55L));
        assertSame(denied, assertThrows(BusinessException.class, () -> sales.save(input, false)));
        verify(sales, times(2)).products(anyCollection(), isNull(), anyBoolean(), eq(true), eq(false));
        verifyNoInteractions(design);
    }

    /**
     * 执行流程：构造已授权规格 -> 绑定真实所属主款，模拟销售来源的最小返回值。
     * @param skuId 规格主键
     * @param itemId 主款主键
     * @return 仅用于关联校验的规格
     */
    private static ProductCustomerPriceVO skuForOrder(Long skuId, Long itemId) {
        // 省略展示字段，许可判断不能依赖 SKU 名称、条码或前端款号。
        var sku = new ProductCustomerPriceVO();
        sku.setSkuId(skuId);
        sku.setItemId(itemId);
        return sku;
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

    /** 同款不同颜色、规格与 PO 一次下达。关键信息不可见、混入未审核行或来源变化时整批拒绝。 */
    @Test
    @SuppressWarnings("unchecked")
    void styleProductionUsesVerifiedItemsAndLocksOccupiedReviewUntilRelease() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "sales-style"), SalesOrder.class);
        var orders = mock(SalesOrderDao.class);
        var lines = mock(SalesLineDao.class);
        var policies = (ObjectProvider<SalesAutomation>) mock(ObjectProvider.class);
        var automation = mock(SalesAutomation.class);
        when(policies.getObject()).thenReturn(automation);
        var custom = (ObjectProvider<CustomOrderService>) mock(ObjectProvider.class);
        var notices = mock(CustomOrderService.class);
        when(custom.getObject()).thenReturn(notices);
        var sales = spy(new SalesService(null, orders, lines, null, mock(DataScopeOperations.class), null, null,
                null, null, null, mock(SalesAudit.class), policies, mock(SalesCosts.class), custom));
        var doc = new SalesOrder();
        doc.id = 42L;
        doc.customerId = 51L;
        doc.status = "SUBMITTED";
        doc.version = 3;
        var first = orderLine();
        first.styleApproved = true;
        var sibling = orderLine();
        sibling.id = 17L;
        sibling.skuId = 18L;
        sibling.po = "异地";
        sibling.styleApproved = true;
        var other = orderLine();
        other.id = 27L;
        other.skuId = 28L;
        other.styleApproved = false;
        var rows = List.of(first, sibling, other);
        var products = List.of(skuForOrder(8L, 33L), skuForOrder(18L, 33L), skuForOrder(28L, 44L));
        doReturn(true).when(sales).authorized(anyString());
        doReturn(true).when(sales).granted(anyString());
        doReturn(doc).when(sales).get(doc.id, true);
        doReturn(rows).when(sales).children(doc.id);
        doReturn(List.of(new CustomerArchiveEntity())).when(sales).clients(eq(List.of(51L)), isNull(), anyBoolean(), eq(true), eq(false));
        doReturn(products).when(sales).products(eq(List.of(8L, 18L, 28L)), isNull(), anyBoolean(), eq(true), eq(false));
        var selected = new SalesUpdateDTO.Selection(doc.id, 3, List.of(first.id));
        doReturn(false, true).when(sales).authorized("styleApproved");
        assertThrows(BusinessException.class, () -> sales.produceStyles(selected));
        assertThrows(BusinessException.class, () -> sales.produceStyles(new SalesUpdateDTO.Selection(doc.id, 2, List.of(first.id))));
        for (var ids : List.of(List.of(7L, 7L), List.of(7L, 99L), List.of(7L, 27L), List.<Long>of())) {
            assertThrows(BusinessException.class, () -> sales.produceStyles(new SalesUpdateDTO.Selection(doc.id, 3, ids)));
        }
        sibling.styleApproved = false;
        assertThrows(BusinessException.class, () -> sales.produceStyles(selected));
        sibling.styleApproved = true;
        when(notices.occupied(doc.id)).thenReturn(true, false);
        assertThrows(BusinessException.class, () -> sales.produceStyles(selected));
        verifyNoInteractions(automation);
        assertEquals("42", sales.produceStyles(selected));
        verify(automation).produceLocked(same(doc), argThat(chosen -> chosen.size() == 2
                && chosen.get(0) == first && chosen.get(1) == sibling), isNull(), isNull());
        // 同款任一行在用，不能从另一行撤审。作废后按新版本解除，不影响其他款。
        var occupied = Set.of(first.id, sibling.id);
        when(lines.hasProduction(doc.id, occupied)).thenReturn(true, false);
        when(lines.updateById(any(SalesLine.class))).thenReturn(1);
        when(orders.update(eq(doc), any())).thenAnswer(call -> {
            doc.version++;
            return 1;
        });
        try (var session = mockStatic(RequestUtil.class)) {
            assertThrows(BusinessException.class, () -> sales.review("unapproveStyle", selected));
            verify(lines, never()).updateById(any(SalesLine.class));
            assertEquals("42", sales.review("unapproveStyle", selected));
            assertEquals(4, doc.version);
            assertFalse(first.styleApproved);
            assertFalse(sibling.styleApproved);
            // SalesLine 沿用 BaseEntity 的相等性。逐条按业务主键核实实际写入对象。
            var updated = org.mockito.ArgumentCaptor.forClass(SalesLine.class);
            verify(lines, times(2)).updateById(updated.capture());
            assertEquals(List.of(first.id, sibling.id), updated.getAllValues().stream().map(row -> row.id).toList());
            assertThrows(BusinessException.class, () -> sales.produceStyles(selected));
            // 整单直审的历史记录没有逐款标记，仍可指定款，不得退回全单。
            doc.status = "APPROVED";
            sales.produceStyles(new SalesUpdateDTO.Selection(doc.id, 4, List.of(other.id)));
            verify(automation).produceLocked(same(doc), argThat(chosen -> chosen.size() == 1
                    && chosen.get(0) == other), isNull(), isNull());
            // 旧整单入口仍校验所有销售行，已有占用时不会对未转部分静默下达。
            var actual = new SalesAutomation(null, sales, null, null, null, null, lines, null, null, null, null, null, null);
            when(policies.getObject()).thenReturn(actual);
            var all = List.of(first.id, sibling.id, other.id);
            when(lines.hasProduction(doc.id, all)).thenReturn(true);
            assertThrows(BusinessException.class, () -> sales.produce(new SalesUpdateDTO.Transition(doc.id, 4)));
            verify(lines).hasProduction(doc.id, all);
            assertEquals(4, doc.version);
            // 原通知撤销推进版本，撤销前读取的整单和按款请求均不得重放。
            sales.recordProduction(doc, true);
            assertEquals(5, doc.version);
            assertThrows(BusinessException.class, () -> sales.produce(new SalesUpdateDTO.Transition(doc.id, 4)));
            assertThrows(BusinessException.class, () -> sales.produceStyles(new SalesUpdateDTO.Selection(doc.id, 4, List.of(first.id))));
        }
    }

    /** 以同一生产关联定义判断末款自动转产和撤审占用；保留已完工记录，只释放已作废或已删除目标。 */
    @Test
    void productionLinkQueriesUseActualSalesLinesAndSameActiveTargetPredicate() throws Exception {
        var config = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(config, "sales-style-lock"), SalesLine.class);
        var resource = "mapper/business/sales/SalesLineDao.xml";
        try (var stream = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(stream, config, resource, config.getSqlFragments()).parse();
        }
        var ns = SalesLineDao.class.getName() + ".";
        var active = config.getMappedStatement(ns + "activeProductionLines", false)
                .getBoundSql(Map.of("salesId", 42L)).getSql().replaceAll("\\s+", " ").trim();
        var selected = config.getMappedStatement(ns + "hasProduction", false)
                .getBoundSql(Map.of("salesId", 42L, "ids", List.of(7L, 17L))).getSql().replaceAll("\\s+", " ");
        for (var sql : List.of(active, selected)) {
            assertTrue(sql.contains("sp.sales_id=?"));
            assertTrue(sql.contains("p.id=sp.production_id AND p.kind='PRODUCTION_ORDER'"));
            assertTrue(sql.contains("p.deleted=0 AND p.status!='CANCELLED'"));
        }
        assertTrue(active.startsWith("SELECT sp.sales_line_id"));
        assertTrue(active.endsWith("FOR UPDATE"));
        assertTrue(selected.contains("sp.sales_line_id IN"));
        assertEquals(3, selected.chars().filter(c -> c == '?').count());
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
            // 首款仍须读取授信开关，不能触发下游。
            verify(automation).creditControlled();
            verify(automation, never()).approved(any(), any());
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
            // 两次款审各查一次，过期版本和财审不再重查。
            verify(automation, times(2)).creditControlled();
            verifyNoMoreInteractions(automation);
            verify(audit, times(5)).record(eq(doc), anyString(), anyString());
            session.verify(RequestUtil::verifyCurrentSession, times(5));
        }
    }

    /** 执行流程：有待装件码时拦截 -> 两行同时结案 -> 拒绝重复 -> 恢复按调拨分组且只执行一次。 */
    @Test
    @SuppressWarnings("unchecked")
    void closeAndReopenUsePersistedTransfersAndRejectUnusedCodes() {
        // 单头版本随每次有效操作递增，无需真实库存写入。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "sales-close"), SalesOrder.class);
        var orders = mock(SalesOrderDao.class);
        var lines = mock(SalesLineDao.class);
        var policies = (ObjectProvider<SalesAutomation>) mock(ObjectProvider.class);
        var automation = mock(SalesAutomation.class);
        when(policies.getObject()).thenReturn(automation);
        // 本组无定制单或生产通知占用。
        var custom = (ObjectProvider<CustomOrderService>) mock(ObjectProvider.class);
        when(custom.getObject()).thenReturn(mock(CustomOrderService.class));
        var sales = spy(new SalesService(null, orders, lines, null, mock(DataScopeOperations.class), null, null,
                null, null, null, mock(SalesAudit.class), policies, mock(SalesCosts.class), custom));
        // 第一行有两张配货，第二行与第一行共用其中一张。
        var doc = new SalesOrder();
        doc.id = 42L;
        doc.status = "APPROVED";
        doc.version = 1;
        var first = orderLine();
        var second = orderLine();
        second.id = 8L;
        var rows = List.of(first, second);
        var keys = List.of(first.id, second.id);
        // 仅隔离本测试不使用的权限、数据库和仓库访问。
        doReturn(true).when(sales).authorized(anyString());
        doReturn(true).when(sales).granted(anyString());
        doReturn(doc).when(sales).get(doc.id, true);
        doReturn(rows).when(sales).children(doc.id);
        doNothing().when(sales).verifySources(eq(doc), eq(rows), anyBoolean(), eq(true));
        when(lines.updateById(any(SalesLine.class))).thenReturn(1);
        when(orders.update(eq(doc), any())).thenAnswer(call -> {
            doc.version++;
            return 1;
        });
        // 两张调拨必须持久化到实际关联的明细，不能只关联最后一仓。
        doAnswer(call -> {
            first.closeTransferIds = List.of(101L, 102L);
            second.closeTransferIds = List.of(102L);
            return null;
        }).when(automation).closeAllocations(rows);
        try (var session = mockStatic(RequestUtil.class)) {
            // 待装件码必须先处理，拒绝后不能先行生成库存下游。
            first.pendingPieceCodes = List.of("UC01");
            var input = new SalesUpdateDTO.Selection(doc.id, 1, keys);
            assertThrows(BusinessException.class, () -> sales.review("closeLine", input));
            verifyNoInteractions(automation);
            first.pendingPieceCodes = List.of();
            // 同单同版本重放与新版本重复关闭都不能生成第二轮调拨。
            sales.review("closeLine", input);
            assertTrue(first.lineClosed && second.lineClosed);
            assertThrows(BusinessException.class, () -> sales.review("closeLine", input));
            var restore = new SalesUpdateDTO.Selection(doc.id, 2, keys);
            assertThrows(BusinessException.class, () -> sales.review("closeLine", restore));
            verify(automation).closeAllocations(rows);
            // 重新开放行后按实际调拨分组恢复，历史调拨不再作为本轮可撤销来源。
            sales.review("reopenLine", restore);
            verify(automation).restoreAllocations(Map.of(101L, Set.of(first.id), 102L, Set.of(first.id, second.id)));
            assertNull(first.closeTransferIds);
            assertNull(second.closeTransferIds);
            assertFalse(first.lineClosed || second.lineClosed);
        }
    }

    /** 授信开启 -> 缺权不读客户 -> 整单、款审、恢复和提价超限一律不写单据或触发下游。 */
    @Test
    @SuppressWarnings("unchecked")
    void creditControlRejectsUnauthorizedAndOverLimitActionsBeforeWrites() {
        // 授信控制仅依赖公司配置和原授权，不需要用新增的对外查询接口取得欠款。
        var policies = (ObjectProvider<SalesAutomation>) mock(ObjectProvider.class);
        var automation = mock(SalesAutomation.class);
        when(policies.getObject()).thenReturn(automation);
        when(automation.creditControlled()).thenReturn(true);
        // 测试数据不与其他下游占用冲突。
        var custom = (ObjectProvider<CustomOrderService>) mock(ObjectProvider.class);
        when(custom.getObject()).thenReturn(mock(CustomOrderService.class));
        var customers = mock(CustomerArchiveDao.class);
        var orders = mock(SalesOrderDao.class);
        var lines = mock(SalesLineDao.class);
        var fields = mock(FieldAccess.class);
        var audit = mock(SalesAudit.class);
        var sales = spy(new SalesService(mock(FinanceDocumentDao.class), orders, lines, customers, null, null,
                fields, null, null, null, audit, policies, mock(SalesCosts.class), custom));
        // 十件，每件一元。所有核验使用销售单上的客户，不允许请求改客户。
        var doc = new SalesOrder();
        doc.id = 42L;
        doc.version = 1;
        doc.customerId = 9L;
        doc.status = "SUBMITTED";
        doc.totalAmount = BigDecimal.TEN;
        var row = orderLine();
        row.price = BigDecimal.ONE;
        var rows = List.of(row);
        var sku = new ProductCustomerPriceVO();
        sku.setSkuId(row.skuId);
        sku.setItemId(33L);
        // 仅授信字段缺权，其他审批及来源权限均已具备。
        doReturn(true).when(sales).authorized(anyString());
        doReturn(true).when(sales).granted(anyString());
        doReturn(doc).when(sales).get(doc.id, true);
        doReturn(rows).when(sales).children(doc.id);
        doNothing().when(sales).verifySources(eq(doc), eq(rows), anyBoolean(), eq(true));
        doReturn(List.of(sku)).when(sales).products(any(), isNull(), anyBoolean(), eq(true), eq(false));
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        var selected = new SalesUpdateDTO.Selection(doc.id, doc.version, List.of(row.id));
        assertThrows(BusinessException.class, () -> sales.review("approveStyle", selected));
        verifyNoInteractions(customers, orders);
        // 恢复授信权，客户额度为 100。整单、款审均按全单金额判断。
        when(fields.canView("customer", "creditLimit")).thenReturn(true);
        var client = new CustomerArchiveEntity();
        client.setStatus(1);
        client.setCreditLimit(new BigDecimal("100.00"));
        when(customers.selectForUpdate(doc.customerId)).thenReturn(client);
        when(orders.exceedsCredit(anyLong(), anyLong(), any(), any(), any())).thenReturn(true);
        assertThrows(BusinessException.class, () -> sales.review("approveStyle", selected));
        var action = new SalesUpdateDTO.Transition(doc.id, doc.version);
        assertThrows(BusinessException.class, () -> sales.transition("approve", action));
        verify(orders, times(2)).exceedsCredit(doc.customerId, doc.id, BigDecimal.TEN, BigDecimal.TEN, client.getCreditLimit());
        // 已结案单恢复只增加未收占用，不把已入账金额再次加到应收。
        doc.status = "CLOSED";
        assertThrows(BusinessException.class, () -> sales.transition("reopen", action));
        verify(orders).exceedsCredit(doc.customerId, doc.id, BigDecimal.TEN, BigDecimal.ZERO, client.getCreditLimit());
        // 增价 0.01 元、十件，应收新增 0.10 元，累计未收以 10.10 元替换旧值。
        doc.status = "APPROVED";
        var change = new SalesCorrectionDTO(doc.id, doc.version, row.id, null, "1.01");
        assertThrows(BusinessException.class, () -> sales.adjust(change));
        verify(orders).exceedsCredit(doc.customerId, doc.id, new BigDecimal("10.1000000000"),
                new BigDecimal("0.1000000000"), client.getCreditLimit());
        verify(customers, times(4)).selectForUpdate(doc.customerId);
        verifyNoMoreInteractions(orders);
        verifyNoInteractions(lines, audit);
        verify(automation, never()).approved(any(), any());
        verify(automation, never()).synchronize(any(), any(), anyBoolean());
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
