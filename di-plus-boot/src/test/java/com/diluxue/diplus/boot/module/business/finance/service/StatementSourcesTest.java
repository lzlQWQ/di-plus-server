package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.currency.dao.BasicCurrencyDao;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationLineDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationAllocation;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationReferences;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceLineDao;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceLine;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 普通对账的金额、来源识别、反向保护和跨旧付款入口占用。
 * @author DiPlus
 * @since 2026/12/28
 */
class StatementSourcesTest {
    private final FinanceDocumentDao documents = mock(FinanceDocumentDao.class);
    private final FinanceLineDao lines = mock(FinanceLineDao.class);
    private final SupplyDao supply = mock(SupplyDao.class);
    private final ObjectProvider<SettlementService> settlement = mock();
    private final StatementSources service = new StatementSources(documents, lines, null, null, null, null, supply, null,
            null, null, null, null, null, null, null, null, null, settlement);

    /** 只注册 MyBatis 元数据，不连接真实共享数据库。 */
    @BeforeEach
    void setup() {
        when(settlement.getObject()).thenReturn(mock(SettlementService.class));
        var metadata = new MapperBuilderAssistant(new MybatisConfiguration(), "statement");
        TableInfoHelper.initTableInfo(metadata, FinanceLine.class);
        TableInfoHelper.initTableInfo(metadata, FinanceDocument.class);
    }

    /** 建立可见本位币和真实来源范围 -> 设置测试用户各业务入口的查询权。 */
    private void prepareSources(BasicCurrencyDao currencies, DataScopeResolver resolver, FieldAccess fields) {
        // 实体映射用于构造真实 SQL 条件，不连接业务库。
        var metadata = new MapperBuilderAssistant(new MybatisConfiguration(), "statementSourceDocuments");
        for (var type : List.of(BasicCurrencyEntity.class, StockDocument.class, StockLine.class, CooperationDocument.class, CooperationLine.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) TableInfoHelper.initTableInfo(metadata, type);
        }
        // 旧库存和结算只认可见的本位币。
        var base = new BasicCurrencyEntity();
        base.setId(4L);
        base.setBaseFlag(true);
        when(currencies.selectOne(any())).thenReturn(base);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 10L, List.of()));
        // 每层必须有独立查询权限，原行和仓库另由来源服务核实。
        var grants = new UserPermission();
        grants.setPermissionList(List.of("basic:currency:query", StockKind.sale.permission + "query",
                StockKind.salereturn.permission + "query", CooperationKind.settle.permission + "query",
                CooperationKind.processin.permission + "query", CooperationKind.process.permission + "query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
    }

    /** 出库行与退货行均保留真实单头 -> 收回仓库查看权后历史追溯也不能返回。 */
    @Test
    void stockLinesOnlyExposeTheirVerifiedParent() {
        // 替代数据库和库存授权服务，保留原业务来源筛选链。
        var stock = mock(StockDocumentDao.class);
        var details = mock(StockLineDao.class);
        ObjectProvider<StockService> stockService = mock();
        ObjectProvider<StockReferences> references = mock();
        when(stockService.getObject()).thenReturn(mock(StockService.class));
        when(references.getObject()).thenReturn(mock(StockReferences.class));
        when(stockService.getObject().authorized(any(), anyString())).thenReturn(true);
        when(references.getObject().canSeeWarehouse(2L)).thenReturn(true);
        when(references.getObject().canSeeLot(3L)).thenReturn(true);
        when(references.getObject().canSeeLot(StockKind.salereturn, 3L)).thenReturn(true);
        when(references.getObject().label(any(), eq("customerId"), eq(9L))).thenReturn("客户");
        when(references.getObject().label(StockKind.salereturn, "sourceLineId", 6L)).thenReturn("原出库行");
        // 单头、明细、退货引用和批次都使用不同主键。
        var doc = new StockDocument();
        doc.id = 901L;
        doc.warehouseId = 2L;
        doc.customerId = 9L;
        doc.number = "SN";
        doc.version = 5;
        var item = new StockLine();
        item.id = 801L;
        item.documentId = doc.id;
        item.lotId = 3L;
        item.amount = BigDecimal.TEN;
        item.sequence = 2;
        when(stock.selectList(any())).thenReturn(List.of(doc));
        when(details.selectOne(any())).thenReturn(item);
        when(details.selectList(any())).thenReturn(List.of(item));
        // 使用真实的范围包装和本位币校验。
        var currencies = mock(BasicCurrencyDao.class);
        var resolver = mock(DataScopeResolver.class);
        var fields = mock(FieldAccess.class);
        var reader = new StatementSources(documents, lines, stock, details, null, null, supply, null,
                new DataScopeOperations(resolver), currencies, fields, stockService, references, null, null, null, null, settlement);
        try {
            // 两个方向只以当前受权的销售单头为准，不能改取退货所指向的原出库行。
            prepareSources(currencies, resolver, fields);
            var sale = reader.resolve("SALE", "CUSTOMER", 9L, 4L, item.id, false);
            assertEquals(item.id, sale.id());
            assertEquals(doc.id, sale.documentId());
            item.sourceLineId = 6L;
            var returned = reader.history("SALE_RETURN", "CUSTOMER", 9L, 4L, item.id);
            assertEquals(doc.id, returned.documentId());
            assertEquals(item.id, returned.id());
            assertTrue(returned.amount().signum() < 0);
            // 保留原出库批次查看权，单独收回客户退货在该批次的可见范围。
            when(references.getObject().canSeeLot(StockKind.salereturn, 3L)).thenReturn(false);
            assertNull(reader.resolve("SALE_RETURN", "CUSTOMER", 9L, 4L, item.id, true));
            assertNull(reader.history("SALE_RETURN", "CUSTOMER", 9L, 4L, item.id));
            when(references.getObject().canSeeLot(StockKind.salereturn, 3L)).thenReturn(true);
            // 仅有退货金额权不能绕过原销售出库金额权。
            when(stockService.getObject().authorized(StockKind.sale, "amount")).thenReturn(false);
            assertNull(reader.history("SALE_RETURN", "CUSTOMER", 9L, 4L, item.id));
            when(stockService.getObject().authorized(StockKind.sale, "amount")).thenReturn(true);
            // 规格字段、原配货维度、制单或其真实记录无权时，不能由负额和单号反推出退货。
            item.skuId = 71L;
            when(references.getObject().label(StockKind.salereturn, "skuId", 71L)).thenReturn("授权规格");
            assertNull(reader.history("SALE_RETURN", "CUSTOMER", 9L, 4L, item.id));
            when(references.getObject().canSeeDimension(StockKind.salereturn, item, "skuId")).thenReturn(true);
            item.mpsLineId = 72L;
            when(references.getObject().canSeeDimension(StockKind.salereturn, item, "mpsLineId")).thenReturn(true);
            assertNull(reader.resolve("SALE_RETURN", "CUSTOMER", 9L, 4L, item.id, true));
            when(references.getObject().label(StockKind.salereturn, "mpsLineId", 72L)).thenReturn("授权制单");
            assertEquals(new BigDecimal("-10.00"), reader.resolve("SALE_RETURN", "CUSTOMER", 9L, 4L, item.id, true).amount());
            when(references.getObject().label(StockKind.salereturn, "sourceLineId", 6L)).thenReturn(null);
            assertNull(reader.history("SALE_RETURN", "CUSTOMER", 9L, 4L, item.id));
            when(references.getObject().label(StockKind.salereturn, "sourceLineId", 6L)).thenReturn("原出库行");
            // 仓库不可见时整个历史来源失效。
            when(references.getObject().canSeeWarehouse(2L)).thenReturn(false);
            assertNull(reader.history("SALE_RETURN", "CUSTOMER", 9L, 4L, item.id));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 结算行沿入库和加工单验证工厂 -> 只返回结算单头 -> 原行撤权后历史引用消失。 */
    @Test
    void cooperationOriginKeepsSettlementDocumentInsteadOfReceipt() {
        // 模拟三层独立档案及可见性，结算、入库、加工单和明细键都不同。
        var docs = mock(CooperationDocumentDao.class);
        var details = mock(CooperationLineDao.class);
        var order = new CooperationDocument();
        order.id = 300L;
        order.factoryId = 9L;
        var receipt = new CooperationDocument();
        receipt.id = 200L;
        receipt.sourceId = order.id;
        receipt.warehouseId = 2L;
        var doc = new CooperationDocument();
        doc.id = 100L;
        doc.number = "JS";
        doc.sourceId = receipt.id;
        doc.version = 3;
        var item = new CooperationLine();
        item.id = 401L;
        item.documentId = doc.id;
        item.sourceLineId = 402L;
        item.seq = 1;
        item.amount = BigDecimal.TEN;
        when(docs.selectList(any())).thenReturn(List.of(doc), List.of(receipt), List.of(order),
                List.of(doc), List.of(receipt), List.of(order));
        when(details.selectOne(any())).thenReturn(item);
        when(details.selectList(any())).thenReturn(List.of(item));
        // 只有首次可以追溯到该入库行。
        ObjectProvider<CooperationService> service = mock();
        ObjectProvider<CooperationReferences> references = mock();
        ObjectProvider<CooperationAllocation> allocation = mock();
        when(service.getObject()).thenReturn(mock(CooperationService.class));
        when(references.getObject()).thenReturn(mock(CooperationReferences.class));
        when(allocation.getObject()).thenReturn(mock(CooperationAllocation.class));
        when(service.getObject().authorized(any(), anyString())).thenReturn(true);
        when(references.getObject().canSeeWarehouse(2L)).thenReturn(true);
        when(references.getObject().label(CooperationKind.process, "factoryId", 9L)).thenReturn("工厂");
        when(allocation.getObject().label(CooperationKind.settle, "sourceId", receipt.id)).thenReturn("入库单");
        when(allocation.getObject().label(CooperationKind.settle, "sourceLineId", item.sourceLineId)).thenReturn("入库行").thenReturn(null);
        // 保留原单、上游单据、本位币及工厂身份核验。
        var currencies = mock(BasicCurrencyDao.class);
        var resolver = mock(DataScopeResolver.class);
        var fields = mock(FieldAccess.class);
        var reader = new StatementSources(documents, lines, null, null, docs, details, supply, null,
                new DataScopeOperations(resolver), currencies, fields, null, null, service, references, allocation, null, settlement);
        try {
            prepareSources(currencies, resolver, fields);
            var visible = reader.resolve("COOP", "FACTORY", 9L, 4L, item.id, false);
            assertEquals(item.id, visible.id());
            assertEquals(doc.id, visible.documentId());
            assertNull(reader.history("COOP", "FACTORY", 9L, 4L, item.id));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 锁定本人名下已结案采购来源。原预付行可保留，不得增额、跨对象、跨业务权限取数。 */
    @Test
    void retainedPurchaseMustHavePermissionAndOriginalQuota() {
        var metadata = new MapperBuilderAssistant(new MybatisConfiguration(), "prepayment");
        TableInfoHelper.initTableInfo(metadata, TradeOrderEntity.class);
        TableInfoHelper.initTableInfo(metadata, BasicCurrencyEntity.class);
        var fields = mock(FieldAccess.class);
        var resolver = mock(DataScopeResolver.class);
        var purchases = mock(TradeOrderDao.class);
        var currencies = mock(BasicCurrencyDao.class);
        var reader = new StatementSources(documents, lines, null, null, null, null, supply, purchases,
                new DataScopeOperations(resolver), currencies, fields, null, null, null, null, null, null, null);
        var currency = new BasicCurrencyEntity();
        currency.setId(10L);
        currency.setCode("CNY");
        currency.setBaseFlag(true);
        when(currencies.selectOne(any())).thenReturn(currency);
        when(currencies.selectList(any())).thenReturn(List.of(currency));
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 15L, List.of()));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var doc = new FinanceDocument();
        doc.partnerType = "SUPPLIER";
        doc.partnerId = 7L;
        doc.currencyId = currency.getId();
        var row = new FinanceLine();
        row.id = 9L;
        row.sourceId = 800L;
        row.sourceType = "FABRIC_PURCHASE";
        row.amount = new BigDecimal("12.00");
        var prior = new FinanceLine();
        prior.sourceId = row.sourceId;
        prior.sourceType = row.sourceType;
        prior.amount = row.amount;
        when(lines.selectById(row.id)).thenReturn(prior);
        var purchase = new TradeOrderEntity();
        purchase.setId(800L);
        purchase.setOrderNo("FC-800");
        purchase.setTotalAmount(new BigDecimal("99.999"));
        purchase.setStatus("CLOSED");
        purchase.setVersion(3);
        when(purchases.selectList(any())).thenAnswer(call -> {
            var sql = call.getArgument(0, com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper.class).getSqlSegment();
            assertTrue(sql.contains("create_by") && sql.contains("party_id") && sql.contains("currency_id") && sql.contains("FOR UPDATE"), sql);
            return List.of(purchase);
        });
        try {
            RequestUtil.setRequestUser(mock(RequestUser.class));
            var grants = new UserPermission();
            grants.setPermissionList(List.of("order:fabricpurchase:query", "basic:currency:query"));
            RequestUtil.setPermissionSource(() -> grants);
            var origin = reader.prepaymentOrigin(doc, row, true, false);
            assertEquals(new BigDecimal("99.99"), origin.amount());
            row.amount = new BigDecimal("12.01");
            assertThrows(BusinessException.class, () -> reader.prepaymentOrigin(doc, row, true, false));
            row.amount = prior.amount;
            when(fields.canView("fabricPurchaseLine", "price")).thenReturn(false);
            assertNull(reader.prepaymentOrigin(doc, row, true, false));
            row.sourceType = "ACCESSORY_PURCHASE";
            assertNull(reader.prepaymentOrigin(doc, row, true, false));
            row.sourceType = "PROCESS";
            assertNull(reader.prepaymentOrigin(doc, row, true, false));
            verify(purchases, times(2)).selectList(any());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 原单保留十位小数，扣完已付款再转为记账精度，退货冲减应收。 */
    @Test
    void netAfterClaims() {
        assertEquals(new BigDecimal("99.99"), StatementSources.net(new BigDecimal("100"), new BigDecimal("0.005"), false));
        assertEquals(new BigDecimal("7.00"), StatementSources.net(new BigDecimal("10.006"), new BigDecimal("3.001"), false));
        assertEquals(new BigDecimal("-10.01"), StatementSources.net(new BigDecimal("10.006"), BigDecimal.ZERO, true));
        assertEquals(BigDecimal.ZERO, StatementSources.net(BigDecimal.ONE, BigDecimal.TEN, false));
        assertEquals(BigDecimal.ZERO, StatementSources.net(null, BigDecimal.ZERO, true));
    }

    /** 搜索可模糊，导入必须原文，禁止用另一行或前缀误匹配。 */
    @Test
    void identifier() {
        assertTrue(StatementSources.matches("OUT100#13", "OUT100#13", true));
        assertTrue(StatementSources.matches("OUT100#13", "OUT100", true));
        assertFalse(StatementSources.matches("OUT100#13", "OUT100#1", true));
        assertTrue(StatementSources.matches("OUT100#13", "out10", false));
        assertNull(service.find("SALE", "CUSTOMER", 1L, 2L, "  "));
        assertNull(service.resolve("SALE", "CUSTOMER", 1L, 2L, null, true));
    }

    /** 模拟已有对账，只暴露通用阻止信息。 */
    private void claimed() {
        var line = new FinanceLine();
        line.documentId = 42L;
        when(lines.selectList(any())).thenReturn(List.of(line));
        when(documents.exists(any())).thenReturn(true);
    }

    /** 无关业务不查询对账，销售及外协业务不允许删除历史行。 */
    @Test
    void removedLines() {
        service.guardRemoved(StockKind.transfer, List.of(1L));
        service.guardRemoved(CooperationKind.process, List.of(1L));
        verifyNoInteractions(lines, documents);
        claimed();
        assertThrows(BusinessException.class, () -> service.guardRemoved(StockKind.sale, List.of(1L)));
        assertThrows(BusinessException.class, () -> service.guardRemoved(StockKind.salereturn, List.of(1L)));
        assertThrows(BusinessException.class, () -> service.guardRemoved(CooperationKind.settle, List.of(1L)));
        verify(settlement.getObject()).guard("SALE", List.of(1L), true);
        verify(settlement.getObject()).guard("COOP", List.of(1L), true);
    }

    /** 支持已占用的旧付款继续流转，不允许新增、调额和冲销改变已对账余额。 */
    @Test
    void legacyPayment() {
        var settlement = new SupplyRecord();
        settlement.id = 11L;
        settlement.kind = "Settlement";
        var payment = new SupplyRecord();
        payment.id = 12L;
        payment.sourceId = 11L;
        payment.kind = "Payment";
        payment.amount = new BigDecimal("13.00");
        claimed();
        assertThrows(BusinessException.class, () -> service.guardPayment(payment, settlement));
        var stored = new SupplyRecord();
        stored.sourceId = 11L;
        stored.amount = new BigDecimal("13.0");
        when(supply.selectById(12L)).thenReturn(stored);
        assertDoesNotThrow(() -> service.guardPayment(payment, settlement));
        payment.amount = new BigDecimal("13.01");
        assertThrows(BusinessException.class, () -> service.guardPayment(payment, settlement));
        when(supply.lock(11L)).thenReturn(11L);
        assertThrows(BusinessException.class, () -> service.guardSupply(payment, false));
        verify(supply).lock(11L);
    }
}
