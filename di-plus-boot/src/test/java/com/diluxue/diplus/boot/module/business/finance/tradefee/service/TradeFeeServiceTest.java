package com.diluxue.diplus.boot.module.business.finance.tradefee.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.boot.module.business.basic.currency.domain.entity.BasicCurrencyEntity;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto.TradeFeeUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto.TradeFeeUpdateDTO.InvoiceItem;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import org.springframework.beans.factory.ObjectProvider;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.boot.module.business.finance.tradefee.dao.TradeFeeDao;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto.TradeFeeQueryDTO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import java.util.List;
import java.util.Set;
import java.util.ArrayList;
import java.util.Map;
import java.util.HashSet;
import java.time.LocalDate;
import static org.mockito.Mockito.*;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.entity.TradeFeeEntity;
import java.math.BigDecimal;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto.TradeFeeUpdateDTO.Allocation;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.vo.TradeFeeVO;
import com.diluxue.diplus.boot.module.business.finance.tradefee.domain.vo.TradeFeeVO.Source;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import static org.junit.jupiter.api.Assertions.*;

/** 进出口单据的审批边界、占用与计算。 */
class TradeFeeServiceTest {
    /**
     * 验证发票与费用的只读来源。执行流程：拒绝错入口和无权账号 -> 空键只核对权限 ->
     * 按部门批量查单头，撤销应用路由后不能再次查询。
     */
    @Test
    void referencesKeepDocumentScopeAndDoNotExposeInvoiceSources() {
        // 使用真实实体列和逻辑删除映射，无需数据库。
        printMetadata(TradeFeeEntity.class);
        assertTrue(TableInfoHelper.getTableInfo(TradeFeeEntity.class).isWithLogicDelete());
        // 普通部门授权不扩张为关联人员查看。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.FINANCE_TRADE_FEE)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 12L, List.of(41L)));
        // 不提供出库、入库和关联单据服务，确保不展开静态来源。
        var dao = mock(TradeFeeDao.class);
        var service = new TradeFeeService(dao, null, null, null, null, null, null, null, null, null, null, null,
                new DataScopeOperations(resolver), null, null, null, null, null, null, null, null, null, null, null);
        // 返回一个实际有权的费用单头，其他申请键视为已删除或越界。
        var row = new TradeFeeEntity();
        row.id = 101L;
        when(dao.selectList(any())).thenAnswer(call -> {
            // 只取主键，不因额外字段权限缺失读取或推断发票金额。
            LambdaQueryWrapper<TradeFeeEntity> query = call.getArgument(0);
            var sql = query.getSqlSegment();
            assertEquals("id", query.getSqlSelect());
            assertTrue(sql.contains("id IN") && sql.contains("department_id IN"), sql);
            assertTrue(query.getParamNameValuePairs().values().containsAll(List.of(101L, 102L, 41L)));
            return List.of(row);
        });
        // 当前用户最初只有其他财务操作点。
        var grants = new UserPermission();
        grants.setPermissionList(List.of("finance:voucher:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        try {
            // 展示字段之前也要求该费用模块的查询授权。
            assertEquals(Set.of(PageModule.financeTradeFee), service.referenceModules());
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.financeTradeFee, List.of()));
            grants.setPermissionList(List.of("finance:tradefee:query"));
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.financeBook, List.of(101L)));
            assertTrue(service.referenceIds(PageModule.financeTradeFee, List.of()).isEmpty());
            verifyNoInteractions(dao, resolver);
            // 多条记录一次取数，独立的开放应用授权撤销后原业务查询权不能替代。
            assertEquals(List.of(101L), service.referenceIds(PageModule.financeTradeFee, List.of(101L, 102L)));
            RequestUtil.setOpenAccount(43L);
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.financeTradeFee, List.of(101L)));
            verify(dao).selectList(any());
            verify(resolver).resolve(DataScopeTypeEnum.FINANCE_TRADE_FEE);
        } finally {
            // 释放当前请求的用户与应用信息。
            RequestUtil.remove();
        }
    }

    /** 建立测试映射 -> 仅由本地模拟 DAO 接收实际 Lambda 条件。 */
    private static void printMetadata(Class<?> type) {
        // 不需要创建数据库连接；已有映射继续沿用。
        if (TableInfoHelper.getTableInfo(type) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(),type.getSimpleName()),type);
        }
    }

    /** 单据原范围批量读取 -> 恢复请求顺序 -> 任一越界或路由撤权时拒绝。 */
    @Test @SuppressWarnings("unchecked")
    void printRequiresOriginalScopeAndCurrentApplicationDetailRights() {
        // 只有单头三项授权也能阅读无前置任务的独立申请，私有凭证、金额不进入投影。
        printMetadata(TradeFeeEntity.class);
        var fields = mock(FieldAccess.class);
        for (var key : List.of("number","kind","status")) when(fields.canView("financeTradeFee",key)).thenReturn(true);
        var dao = mock(TradeFeeDao.class);
        var scopes = mock(DataScopeOperations.class);
        when(scopes.query(any(LambdaQueryWrapper.class),eq(DataScopeTypeEnum.FINANCE_TRADE_FEE),any()))
                .thenAnswer(call -> call.getArgument(0));
        var service = new TradeFeeService(dao,null,null,null,null,null,null,null,null,null,null,null,
                scopes,null,fields,mock(PageDesignService.class),null,null,null,null,null,null,null,null);
        var first = new TradeFeeEntity();
        first.id = 1L;
        first.number = "A";
        first.kind = "费用申请";
        first.status = "草稿";
        first.voucher = "SECRET";
        first.feeAmount = BigDecimal.TEN;
        first.feeId = 11L;
        var second = new TradeFeeEntity();
        second.id = 2L;
        second.number = "B";
        second.kind = "费用申请";
        second.status = "已财审";
        second.feeId = 11L;
        second.feeAmount = BigDecimal.ONE;
        // 原范围第二次读取时缺少一张，整批失败。
        when(dao.selectList(any())).thenReturn(List.of(first,second)).thenReturn(List.of(first));
        var auth = mock(UserPermission.class);
        when(auth.getPermissionList()).thenReturn(List.of("finance:tradefee:query","finance:tradefee:export"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> auth);
        var ids = List.of(2L,1L);
        try {
            // 有导出权不能代替打印，先拦截再读数据。
            assertThrows(BusinessException.class,() -> service.print(ids));
            verifyNoInteractions(dao,scopes);
            when(auth.getPermissionList()).thenReturn(List.of("finance:tradefee:query","finance:tradefee:print"));
            var result = service.print(ids);
            assertEquals(List.of("B","A"),result.documents().stream().map(TradeFeeVO::getNumber).toList());
            assertNull(result.documents().getLast().voucher);
            assertNull(result.documents().getLast().feeAmount);
            assertFalse(result.titles().containsKey("voucher"));
            verify(scopes).query(any(LambdaQueryWrapper.class),eq(DataScopeTypeEnum.FINANCE_TRADE_FEE),any());
            verifyNoMoreInteractions(scopes);
            assertThrows(BusinessException.class,() -> service.print(ids));
            // 开放应用只有预览路由不够，详情授予后也要遵守字段限制。
            RequestUtil.setOpenAccount(45L);
            RequestUtil.setOpenRouteVerifier(key -> {
                assertEquals("GET /openapi/finance/tradefee/{id}",key);
                throw new BusinessException(UserErrorCode.NO_PERMISSION);
            });
            assertThrows(BusinessException.class,() -> service.print(ids));
            RequestUtil.setOpenRouteVerifier(key -> when(fields.canView("financeTradeFee","status")).thenReturn(false));
            assertThrows(BusinessException.class,() -> service.print(ids));
            verify(dao,times(2)).selectList(any());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 相同编码跨两个汇率期间 -> 复核出库、币种和应用路由 -> 非首行撤权或来源变动时整批拦截。 */
    @Test @SuppressWarnings("unchecked")
    void printRequiresEveryPostedLineAndTheCurrentCurrency() {
        // 加载单据投影所需的列映射，使测试实际生成来源查询。
        for (var type : List.of(TradeFeeEntity.class,StockDocument.class,StockLine.class,BasicCurrencyEntity.class)) {
            printMetadata(type);
        }
        var invoice = itemized(liveRows().get("82"));
        invoice.id = 9L;
        invoice.number = "EX-9";
        invoice.status = "已审核";
        var dao = mock(TradeFeeDao.class);
        when(dao.selectList(any())).thenReturn(List.of(invoice));
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        var scopes = mock(DataScopeOperations.class);
        when(scopes.query(any(LambdaQueryWrapper.class),any(),any())).thenAnswer(call -> call.getArgument(0));
        // 伪造最小的两张已过账销售单及其出库行，财务计算和权限裁剪均走实际代码。
        var docs = new ArrayList<StockDocument>();
        var rows = new ArrayList<StockLine>();
        var currencies = new ArrayList<BasicCurrencyEntity>();
        for (var source : List.of(firstRow(),liveRows().get("82"))) {
            var doc = new StockDocument();
            doc.id = Long.valueOf(source.sourceId());
            doc.number = "SO" + doc.id;
            doc.status = "POSTED";
            doc.date = LocalDate.parse(source.sourceDate());
            doc.version = source.sourceVersion();
            doc.warehouseId = doc.id;
            doc.customerId = 31L;
            docs.add(doc);
            var line = new StockLine();
            line.documentId = doc.id;
            line.id = Long.valueOf(source.sourceLineId());
            line.lotId = line.id;
            line.styleId = 99L;
            line.unit = source.unit();
            line.quantity = source.quantity();
            line.price = source.price();
            line.sequence = 1;
            rows.add(line);
            // 同编码、不同主键，各自覆盖对应出库日。
            var currency = new BasicCurrencyEntity();
            currency.setId(source.currencyId());
            currency.setCode("CNY");
            currency.setName("人民币");
            currency.setBaseFlag(true);
            currency.setBeginDate(doc.date);
            currency.setEndDate(doc.date);
            currencies.add(currency);
        }
        var stock = mock(StockDocumentDao.class);
        var lines = mock(StockLineDao.class);
        var currencyService = mock(BasicCurrencyService.class);
        when(stock.selectList(any())).thenReturn(docs);
        when(lines.selectList(any())).thenReturn(rows);
        when(currencyService.list(any(LambdaQueryWrapper.class))).thenReturn(currencies);
        ObjectProvider<StockService> inventory = mock(ObjectProvider.class);
        var sales = mock(StockService.class);
        when(inventory.getObject()).thenReturn(sales);
        when(sales.authorized(any(),anyString())).thenReturn(true);
        ObjectProvider<StockReferences> references = mock(ObjectProvider.class);
        var refs = mock(StockReferences.class);
        when(references.getObject()).thenReturn(refs);
        when(refs.label(any(),anyString(),any())).thenReturn("可见名称");
        when(refs.canSeeDimension(any(),any(),eq("unit"))).thenReturn(true);
        when(refs.canSeeLot(anyLong())).thenReturn(true);
        when(refs.canSeeWarehouse(anyLong())).thenReturn(true);
        var service = new TradeFeeService(dao,stock,lines,inventory,references,null,null,null,null,null,null,null,
                scopes,null,fields,mock(PageDesignService.class),null,null,null,null,null,null,null,currencyService);
        // 以应用身份验证预览需取得的实际依赖，不能绕过来源路由字段限制。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        RequestUtil.setOpenAccount(45L);
        var auth = new UserPermission();
        auth.setFieldPermissions(List.of(new UserPermission.FieldGrant("stockSale","unit",true,false)));
        RequestUtil.setPermissionSource(() -> auth);
        var routes = new ArrayList<String>();
        RequestUtil.setOpenRouteVerifier(routes::add);
        try {
            var ids = List.of(9L);
            var result = service.print(ids).documents().getFirst();
            assertEquals(2,result.invoiceItems.size());
            assertEquals(new BigDecimal("0.03"),result.amount);
            assertEquals(List.of("GET /openapi/finance/tradefee/{id}","GET /openapi/stock/sale/{id}",
                    "GET /openapi/basic/currency/page"),routes);
            // 第二张出库的仓库或币种发生变化时，不得仅预览第一张出库单。
            when(refs.canSeeWarehouse(20L)).thenReturn(false);
            assertThrows(BusinessException.class,() -> service.print(ids));
            when(refs.canSeeWarehouse(20L)).thenReturn(true);
            currencies.getLast().setCode("USD");
            assertThrows(BusinessException.class,() -> service.print(ids));
            currencies.getLast().setCode("CNY");
            // 后置接口改变有效授权快照时重新核验前面读到的仓库，不能沿用第一次投影的名称。
            when(refs.canSeeWarehouse(20L)).thenReturn(true,false);
            RequestUtil.setOpenRouteVerifier(key -> {
                if (key.contains("/currency/")) auth.setFieldPermissions(List.of());
            });
            assertThrows(BusinessException.class,() -> service.print(ids));
            when(refs.canSeeWarehouse(20L)).thenReturn(true);
            // 依赖路由隐藏金额后，不再允许读取已缓存的价格明细。
            RequestUtil.setOpenRouteVerifier(key -> {
                if (key.contains("/currency/")) when(fields.canView("financeTradeFee","amount")).thenReturn(false);
            });
            assertThrows(BusinessException.class,() -> service.print(ids));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 对比来源量价 -> 拒绝实际业务值变化 -> 允许未关联检验的独立费用申请。 */
    @Test
    void printRechecksLegacyPriceQuantityAndWorkshopSources() {
        var doc = new TradeFeeEntity();
        doc.kind = "出口发票";
        doc.sourceId = 10L;
        doc.sourceVersion = 3;
        doc.quantity = BigDecimal.ONE;
        doc.price = firstRow().price();
        var visible = new TradeFeeVO();
        visible.number = "T-1";
        visible.kind = doc.kind;
        visible.status = "草稿";
        visible.sourceId = doc.sourceId;
        visible.sourceNumber = "SO10";
        TradeFeeService.verifyPrintSource(doc,visible,firstRow(),null);
        doc.price = BigDecimal.TEN;
        assertThrows(BusinessException.class,() -> TradeFeeService.verifyPrintSource(doc,visible,firstRow(),null));
        doc.kind = visible.kind = "进口费用";
        TradeFeeService.verifyPrintSource(doc,visible,firstRow(),null);
        doc.quantity = BigDecimal.TEN;
        assertThrows(BusinessException.class,() -> TradeFeeService.verifyPrintSource(doc,visible,firstRow(),null));
        doc.kind = visible.kind = "费用申请";
        TradeFeeService.verifyPrintSource(doc,visible,null,"10");
        assertThrows(BusinessException.class,() -> TradeFeeService.verifyPrintSource(doc,visible,null,"11"));
        assertThrows(BusinessException.class,() -> TradeFeeService.verifyPrintSource(doc,visible,null,null));
        doc.sourceId = null;
        TradeFeeService.verifyPrintSource(doc,visible,null,null);
    }

    /** 两张出库单跨币种期间，档案编号不同，币种编码相同。 */
    private static Source firstRow() {
        return new Source("10","81",3,"SO10#1","面料 A",BigDecimal.ONE,new BigDecimal("0.005"),"件",
                "31","客户甲","CNY",null,null,null,101L,"2026-12-30");
    }

    private static Source secondRow(String customer, String currency, String unit, int version) {
        return new Source("20","82",version,"SO20#1","面料 B",BigDecimal.ONE,new BigDecimal("0.015"),unit,
                customer,"客户乙",currency,null,null,null,102L,"2027-01-01");
    }

    private static Map<String,Source> liveRows() {
        return Map.of("81",firstRow(),"82",secondRow("31","CNY","件",4));
    }

    private static TradeFeeEntity itemized(Source second) {
        return itemized(firstRow(),second);
    }

    private static TradeFeeEntity itemized(Source first, Source second) {
        var invoice = new TradeFeeEntity();
        invoice.kind = "出口发票";
        var selection = List.of(new InvoiceItem(20L,82L,4,second.currencyCode(),null,null),
                new InvoiceItem(10L,81L,3,"CNY",null,null));
        TradeFeeService.createItems(invoice,selection,Map.of("81",first,"82",second));
        TradeFeeService.calculate(invoice);
        return invoice;
    }

    @Test void itemizedTotalsRoundEachLineAndKeepUniformInvoiceSemantics() {
        var invoice = itemized(liveRows().get("82"));
        assertEquals(List.of(81L,82L),invoice.invoiceLineIds);
        assertEquals(10L,invoice.sourceId);
        assertEquals("S:81",invoice.claimKey);
        assertNull(invoice.price);
        assertNull(invoice.declarePrice);
        assertEquals(new BigDecimal("0.01"),invoice.invoiceItems.getFirst().amount());
        assertEquals(new BigDecimal("0.02"),invoice.invoiceItems.getLast().amount());
        assertEquals(new BigDecimal("0.03"),invoice.amount);
        var old = new TradeFeeEntity();
        old.kind = "出口发票";
        old.sourceLineId = 81L;
        old.invoiceLineIds = List.of(81L,82L);
        old.quantity = BigDecimal.valueOf(2);
        old.declarePrice = new BigDecimal("0.005");
        TradeFeeService.calculate(old);
        assertEquals(new BigDecimal("0.01"),old.amount);
    }

    @Test void itemizedSelectionRejectsMixedDimensionsStaleVersionOrInvalidPrice() {
        assertThrows(BusinessException.class,() -> itemized(secondRow("32","CNY","件",4)));
        assertThrows(BusinessException.class,() -> itemized(secondRow("31","USD","件",4)));
        assertThrows(BusinessException.class,() -> itemized(secondRow("31",null,"件",4)));
        assertThrows(BusinessException.class,() -> itemized(secondRow("31","CNY","箱",4)));
        assertThrows(BusinessException.class,() -> itemized(secondRow("31","CNY"," ",4)));
        assertThrows(BusinessException.class,() -> itemized(secondRow("31","CNY","件",5)));
        var invoice = itemized(liveRows().get("82"));
        assertThrows(BusinessException.class,() -> TradeFeeService.updateItems(invoice,
                List.of(new InvoiceItem(null,82L,null,null,new BigDecimal("0.004"),null)),false));
    }

    @Test void missingOrChangedNonFirstSourceSuppressesWholeInvoiceIncludingExport() {
        var invoice = itemized(liveRows().get("82"));
        assertTrue(TradeFeeService.itemDetails(invoice,Map.of("81",firstRow()),true).isEmpty());
        assertTrue(TradeFeeService.itemDetails(invoice,Map.of("81",firstRow(),"82",secondRow("31","CNY","件",3)),true).isEmpty());
        assertTrue(TradeFeeService.itemDetails(invoice,Map.of("81",firstRow(),"82",secondRow("32","CNY","件",5)),true).isEmpty());
        var newer = TradeFeeService.itemDetails(invoice,Map.of("81",firstRow(),"82",secondRow("31","CNY","件",5)),true);
        assertEquals(2,newer.size());
        assertEquals(4,newer.getLast().sourceVersion());
        assertEquals(4,invoice.invoiceItems.getLast().sourceVersion());
        var all = TradeFeeService.itemDetails(invoice,liveRows(),true);
        assertEquals(2,all.size());
        String exported = TradeFeeService.itemText(all,false);
        assertTrue(exported.contains("SO10#1") && exported.contains("SO20#1") && exported.contains("0.02"));
        assertFalse(exported.contains("sourceId"));
        invoice.amount = BigDecimal.TEN;
        assertTrue(TradeFeeService.itemDetails(invoice,liveRows(),true).isEmpty());
    }

    @Test void reversedSaleCanOnlyBeReadForTheExactLinesOfAVoidedInvoice() {
        var docs = List.of(21L);
        var lines = List.of(32L);
        assertEquals(List.of("POSTED","APPROVED","DRAFT","VOID"), TradeFeeService.saleStates(true,true,false,docs,lines));
        var posted = List.of("POSTED");
        assertEquals(posted, TradeFeeService.saleStates(false,true,false,docs,lines));
        assertEquals(posted, TradeFeeService.saleStates(true,true,true,docs,lines));
        assertEquals(posted, TradeFeeService.saleStates(true,false,false,docs,lines));
        assertEquals(posted, TradeFeeService.saleStates(true,true,false,null,lines));
        assertEquals(posted, TradeFeeService.saleStates(true,true,false,docs,List.of()));
    }

    @Test void voidHistoryStillRequiresAllSourcesAndCurrentCurrencyAssignment() {
        var invoice = itemized(liveRows().get("82"));
        invoice.status = "已作废";
        invoice.claimKey = null;
        var latest = secondRow("31","CNY","件",7);
        var visible = Map.of("81",firstRow(),"82",latest);
        assertEquals(2,TradeFeeService.itemDetails(invoice,visible,false).size());
        assertTrue(TradeFeeService.itemDetails(invoice,Map.of("81",firstRow()),true).isEmpty());
        var altered = new Source(latest.sourceId(),latest.sourceLineId(),latest.sourceVersion(),latest.sourceNumber(),
                latest.goods(),latest.quantity(),latest.price(),latest.unit(),latest.customerId(),latest.customerName(),
                latest.currencyCode(),null,null,null,103L,latest.sourceDate());
        assertTrue(TradeFeeService.itemDetails(invoice,Map.of("81",firstRow(),"82",altered),true).isEmpty());
    }

    private static Source valued(Source source, String quantity, String price) {
        return new Source(source.sourceId(),source.sourceLineId(),source.sourceVersion(),source.sourceNumber(),source.goods(),
                new BigDecimal(quantity),new BigDecimal(price),source.unit(),source.customerId(),source.customerName(),
                source.currencyCode(),null,null,null,source.currencyId(),source.sourceDate());
    }

    @Test void itemizedQuantityMustFitHeaderExactlyButRawPriceAndRowsKeepStockPrecision() {
        var first = valued(firstRow(),"1.0000001000","123456789012345.1234567890");
        var second = liveRows().get("82");
        assertThrows(BusinessException.class,() -> itemized(first,second));
        var offset = valued(second,"0.9999999000","1.1234567890");
        var doc = itemized(first,offset);
        assertEquals(0,BigDecimal.valueOf(2).compareTo(doc.quantity));
        assertEquals(first.price(),doc.invoiceItems.getFirst().declarePrice());
        assertEquals(offset.price(),doc.invoiceItems.getLast().declarePrice());
        doc.quantity = doc.quantity.setScale(6);
        assertEquals(2,TradeFeeService.itemDetails(doc,Map.of("81",first,"82",offset),true).size());
        assertTrue(TradeFeeService.itemDetails(doc,Map.of("81",first,"82",valued(offset,"1","1.1234567890")),true).isEmpty());
        assertTrue(TradeFeeService.itemDetails(doc,Map.of("81",first,"82",valued(offset,"0.9999999000","1.1234567891")),true).isEmpty());
    }

    @Test void uniformHeaderRejectsLossOfQuantityOrEitherPriceBeforeClaiming() {
        var doc = new TradeFeeEntity();
        doc.kind = "出口发票";
        doc.sourceLineId = 81L;
        doc.quantity = new BigDecimal("1.0000000000");
        doc.price = new BigDecimal("99999999999999.1234560000");
        doc.declarePrice = doc.price;
        TradeFeeService.calculate(doc);
        assertEquals(new BigDecimal("99999999999999.12"),doc.amount);
        for (var raw : List.of("1.0000001","100000000000000")) {
            doc.quantity = new BigDecimal(raw);
            assertThrows(BusinessException.class,() -> TradeFeeService.calculate(doc));
            doc.quantity = BigDecimal.ONE;
            doc.price = new BigDecimal(raw);
            assertThrows(BusinessException.class,() -> TradeFeeService.calculate(doc));
            doc.price = BigDecimal.ONE;
            doc.declarePrice = new BigDecimal(raw);
            assertThrows(BusinessException.class,() -> TradeFeeService.calculate(doc));
            doc.declarePrice = BigDecimal.ONE;
        }
    }

    @Test void invoiceAmountChecksLineAndSumIndependently() {
        String half = "50000000000000000000";
        var one = valued(firstRow(),"1",half);
        var two = valued(liveRows().get("82"),"1",half);
        assertThrows(BusinessException.class,() -> itemized(one,two));
        assertThrows(BusinessException.class,() -> itemized(valued(one,"2",half),liveRows().get("82")));
        var doc = new TradeFeeEntity();
        doc.kind = "出口发票";
        doc.sourceLineId = 81L;
        doc.quantity = new BigDecimal("99999999999999");
        doc.declarePrice = new BigDecimal("10000000");
        assertThrows(BusinessException.class,() -> TradeFeeService.calculate(doc));
    }

    @Test void onlyMatchingLegacyHeaderCanBeReleasedAfterPriorDatabaseRounding() {
        assertTrue(TradeFeeService.legacyValue(new BigDecimal("1.0000001"),new BigDecimal("1.000000")));
        assertTrue(TradeFeeService.legacyValue(new BigDecimal("1.0000005"),new BigDecimal("1.000001")));
        assertFalse(TradeFeeService.legacyValue(new BigDecimal("1.0000005"),new BigDecimal("1.000000")));
        assertFalse(TradeFeeService.legacyValue(new BigDecimal("1.000001"),new BigDecimal("1.000000")));
        assertFalse(TradeFeeService.legacyValue(BigDecimal.ONE,null));
    }

    @Test @SuppressWarnings("unchecked")
    void optionalProjectionHidesUnavailableRoutesAndRechecksFieldsAfterEachDependency() {
        var denied = new HashSet<String>();
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(),anyString())).thenAnswer(call -> !denied.contains(call.getArgument(0)+"."+call.getArgument(1)));
        var stock = mock(StockService.class);
        when(stock.authorized(any(),anyString())).thenAnswer(call -> !denied.contains("stockSale."+call.getArgument(1)));
        ObjectProvider<StockService> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(stock);
        var service = new TradeFeeService(null,null,null,provider,null,null,null,null,null,null,null,null,
                null,null,fields,null,null,null,null,null,null,null,null,null);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        RequestUtil.setOpenAccount(45L);
        try {
            RequestUtil.setOpenRouteVerifier(key -> {
                if (key.contains("/currency/")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
            });
            assertTrue(service.sourceAccess(true,false,true));
            assertFalse(service.sourceAccess(true,true,true));
            assertThrows(BusinessException.class,() -> service.sourceAccess(true,true,false));
            RequestUtil.setOpenRouteVerifier(key -> {
                if (key.contains("/currency/")) denied.add("basicCurrency.code");
            });
            assertFalse(service.sourceAccess(true,true,true));
            denied.clear();
            assertThrows(BusinessException.class,() -> service.sourceAccess(true,true,false));
            denied.clear();
            RequestUtil.setOpenRouteVerifier(key -> denied.add("stockSale.price"));
            assertFalse(service.sourceAccess(true,false,true));
            denied.clear();
            assertThrows(BusinessException.class,() -> service.sourceAccess(true,true,false));
        } finally {
            RequestUtil.remove();
        }
    }

    @Test void lineChangesKeepUntouchedRowsRequireOwnReasonsAndInvalidateVerification() {
        var invoice = itemized(liveRows().get("82"));
        invoice.verified = true;
        invoice.remark = "主单备注不能代替差异说明";
        TradeFeeService.updateItems(invoice,List.of(new InvoiceItem(null,82L,null,null,BigDecimal.TEN,null)),false);
        TradeFeeService.calculate(invoice);
        assertFalse(invoice.verified);
        assertEquals(new BigDecimal("10.01"),invoice.amount);
        assertThrows(BusinessException.class,() -> TradeFeeService.checkPrice(invoice,true));
        invoice.verified = true;
        var reason = new InvoiceItem(null,82L,null,null,null,"补差");
        TradeFeeService.updateItems(invoice,List.of(reason),false);
        assertFalse(invoice.verified);
        assertThrows(BusinessException.class,() -> TradeFeeService.checkPrice(invoice,false));
        TradeFeeService.checkPrice(invoice,true);
        assertNull(TradeFeeService.itemDetails(invoice,liveRows(),false).getLast().remark());
        assertEquals("补差",TradeFeeService.itemDetails(invoice,liveRows(),true).getLast().remark());
        invoice.verified = true;
        TradeFeeService.updateItems(invoice,List.of(reason),false);
        assertTrue(invoice.verified);
        assertThrows(BusinessException.class,() -> TradeFeeService.updateItems(invoice,
                List.of(new InvoiceItem(null,83L,null,null,null,"其他票")),false));
        TradeFeeService.updateItems(invoice,List.of(),true);
        TradeFeeService.calculate(invoice);
        assertFalse(invoice.verified);
        assertEquals(new BigDecimal("0.03"),invoice.amount);
        assertEquals("补差",invoice.invoiceItems.getLast().remark());
    }

    @Test void itemizedRouteCannotReplaceAnExistingSourceOrInjectComputedFields() throws Exception {
        var mapper = new ObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        var update = mapper.readValue("""
                {"id":"1","version":4,"invoiceItems":[{"sourceLineId":"82","declarePrice":"1.123456"}]}
                """,TradeFeeUpdateDTO.class);
        var invoice = itemized(liveRows().get("82"));
        TradeFeeService.checkMode(invoice,update,false);
        var legacy = new TradeFeeEntity();
        legacy.kind = "出口发票";
        assertThrows(BusinessException.class,() -> TradeFeeService.checkMode(legacy,update,false));
        update.put("declarePrice","2");
        assertThrows(BusinessException.class,() -> TradeFeeService.checkMode(invoice,update,false));
        assertThrows(JsonProcessingException.class,() -> mapper.readValue("""
                {"invoiceItems":[{"sourceLineId":"82","amount":123}]}
                """,TradeFeeUpdateDTO.class));
        var node = mapper.valueToTree(firstRow());
        assertFalse(node.has("currencyId") || node.has("sourceDate") || node.has("remark"));
    }

    @Test void jsonMappingRetainsDecimalTextAndTypedLineObjects() throws Exception {
        var invoice = itemized(liveRows().get("82"));
        var field = TradeFeeEntity.class.getField("invoiceItems");
        var handler = new JacksonTypeHandler(field.getType(),field);
        var json = handler.toJson(invoice.invoiceItems);
        assertTrue(new ObjectMapper().readTree(json).get(0).get("price").isTextual());
        assertEquals(invoice.invoiceItems,handler.parse(json));
    }

    @Test void businessDateRequiresExactlyOneValidBaseCurrencyIncludingPeriodBoundaries() {
        var date = LocalDate.of(2026,12,30);
        var row = new BasicCurrencyEntity();
        row.setId(101L);
        row.setCode("CNY");
        row.setName("人民币");
        row.setBeginDate(date);
        row.setEndDate(date);
        row.setBaseFlag(true);
        assertSame(row,TradeFeeService.baseCurrency(date,List.of(row)));
        assertNull(TradeFeeService.baseCurrency(null,List.of(row)));
        assertNull(TradeFeeService.baseCurrency(date.minusDays(1),List.of(row)));
        assertNull(TradeFeeService.baseCurrency(date.plusDays(1),List.of(row)));
        assertNull(TradeFeeService.baseCurrency(date,List.of(row,row)));
        row.setStandardId(55L);
        assertNull(TradeFeeService.baseCurrency(date,List.of(row)));
        row.setStandardId(null);
        row.setBaseFlag(false);
        row.setDefaultFlag(true);
        assertNull(TradeFeeService.baseCurrency(date,List.of(row)));
    }

    @Test void nonHeaderDocumentClaimBlocksReversalBeforeHeaderFallback() {
        var dao = mock(TradeFeeDao.class);
        doCallRealMethod().when(dao).occupied("出口发票",20L);
        when(dao.hasInvoiceClaim(20L)).thenReturn(true);
        assertTrue(dao.occupied("出口发票",20L));
        verify(dao,never()).exists(any());
    }

    @Test void itemAuthorizationRequiresEachEditableFieldAndRefreshForManualPriceUpdates() {
        var fields = mock(FieldAccess.class);
        var service = new TradeFeeService(null,null,null,null,null,null,null,null,null,null,null,null,
                null,null,fields,null,null,null,null,null,null,null,null,null);
        var auth = mock(UserPermission.class);
        when(auth.getPermissionList()).thenReturn(List.of("finance:tradefee:query","finance:tradefee:update"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> auth);
        try {
            var remark = new InvoiceItem(null,82L,null,null,null,"补差");
            var price = new InvoiceItem(null,82L,null,null,BigDecimal.TEN,null);
            when(fields.canView(eq("financeTradeFee"),anyString())).thenReturn(true);
            assertThrows(BusinessException.class,() -> service.authorizeItems(List.of(remark),false));
            when(fields.canEdit(eq("financeTradeFee"),anyString())).thenReturn(true);
            service.authorizeItems(List.of(remark),false);
            assertThrows(BusinessException.class,() -> service.authorizeItems(List.of(remark,remark),false));
            assertThrows(BusinessException.class,() -> service.authorizeItems(List.of(price),false));
            when(auth.getPermissionList()).thenReturn(List.of("finance:tradefee:query","finance:tradefee:update","finance:tradefee:refresh"));
            service.authorizeItems(List.of(price),false);
            assertThrows(BusinessException.class,() -> service.authorizeItems(
                    List.of(new InvoiceItem(20L,82L,4,"CNY",BigDecimal.TEN,null)),false));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 发票共享出库单，重复占用任意一行或少认领一行都必须整体失败。 */
    @Test void reserveInvoiceLinesChecksEveryLineAndTheAffectedCount() {
        var dao = mock(TradeFeeDao.class);
        var service = new TradeFeeService(dao,null,null,null,null,null,null,null,null,null,null,null,
                null,null,null,null,null,null,null,null,null,null,null,null);
        var invoice = new TradeFeeEntity();
        invoice.kind = "出口发票";
        invoice.id = 27L;
        invoice.sourceLineId = 8L;
        when(dao.reserveInvoiceLines(27L,List.of(8L))).thenReturn(1);
        service.syncInvoiceClaims(invoice,true);
        verify(dao).reserveInvoiceLines(27L,List.of(8L));
        invoice.invoiceLineIds = List.of(8L,9L,11L);
        when(dao.reserveInvoiceLines(27L,invoice.invoiceLineIds)).thenReturn(3,2)
                .thenThrow(new DuplicateKeyException("stock line already claimed"));
        service.syncInvoiceClaims(invoice,true);
        assertThrows(BusinessException.class,() -> service.syncInvoiceClaims(invoice,true));
        assertThrows(BusinessException.class,() -> service.syncInvoiceClaims(invoice,true));
    }

    /** 同数量不同货品也不允许更新，作废只释放当前发票，不改历史引用。 */
    @Test void editsRequireExactClaimSetAndVoidingReleasesAllRows() {
        var dao = mock(TradeFeeDao.class);
        var service = new TradeFeeService(dao,null,null,null,null,null,null,null,null,null,null,null,
                null,null,null,null,null,null,null,null,null,null,null,null);
        var invoice = new TradeFeeEntity();
        invoice.kind = "进口费用";
        service.syncInvoiceClaims(invoice,true);
        verifyNoInteractions(dao);
        invoice.kind = "出口发票";
        invoice.id = 27L;
        invoice.status = "已审核";
        invoice.sourceLineId = 8L;
        invoice.invoiceLineIds = List.of(8L,9L);
        when(dao.lockInvoiceLines(27L)).thenReturn(List.of(8L,10L)).thenReturn(invoice.invoiceLineIds);
        assertThrows(BusinessException.class,() -> service.syncInvoiceClaims(invoice,false));
        service.syncInvoiceClaims(invoice,false);
        verify(dao,never()).releaseInvoiceLines(anyLong());
        invoice.status = "已作废";
        when(dao.releaseInvoiceLines(27L)).thenReturn(1,2);
        assertThrows(BusinessException.class,() -> service.syncInvoiceClaims(invoice,false));
        service.syncInvoiceClaims(invoice,false);
        assertEquals(List.of(8L,9L),invoice.invoiceLineIds);
    }

    @Test void multipleSalesLinesRequireAllRowsSameDocumentPriceAndUnit() {
        var doc = new TradeFeeEntity();
        doc.sourceId = 7L;
        doc.sourceLineId = 8L;
        assertEquals(List.of(8L),TradeFeeService.invoiceIds(doc));
        doc.invoiceLineIds = List.of(8L,9L);
        assertEquals(List.of(8L,9L),TradeFeeService.invoiceIds(doc));
        var a = new Source("7","8",1,"SO#1","白",new BigDecimal("1.1"),BigDecimal.TEN,"件");
        var b = new Source("7","9",1,"SO#2","蓝",new BigDecimal("2.9"),new BigDecimal("10.00"),"件");
        var merged = TradeFeeService.mergeInvoice(doc,List.of(a,b));
        assertEquals("SO",merged.sourceNumber());
        assertEquals(new BigDecimal("4.0"),merged.quantity());
        assertNull(TradeFeeService.mergeInvoice(doc,List.of(a)));
        assertNull(TradeFeeService.mergeInvoice(doc,List.of(a,a)));
        assertNull(TradeFeeService.mergeInvoice(doc,List.of(a,new Source("6","9",1,"XX","蓝",BigDecimal.ONE,BigDecimal.TEN,"件"))));
        assertNull(TradeFeeService.mergeInvoice(doc,List.of(a,new Source("7","9",1,"SO#2","蓝",BigDecimal.ONE,BigDecimal.TEN,"箱"))));
        assertNull(TradeFeeService.mergeInvoice(doc,List.of(a,new Source("7","9",1,"SO#2","蓝",BigDecimal.ONE,BigDecimal.ONE,"件"))));
    }

    @Test void tradeFieldsBindWithoutNewResourceOrUnclassifiedProperties() {
        assertDoesNotThrow(() -> new FieldAccess(TradeFeeVO.class,TradeFeeVO.Create.class));
    }

    @Test void volumeSharesPreserveAmountAndRejectUnpayablePortions() {
        var equal = List.of(new Allocation(1L,1,BigDecimal.ONE),new Allocation(2L,1,BigDecimal.ONE),
                new Allocation(3L,1,BigDecimal.ONE));
        assertEquals(List.of(new BigDecimal("3.33"),new BigDecimal("3.34"),new BigDecimal("3.33")),
                TradeFeeService.shares(BigDecimal.TEN,equal));
        var unequal = List.of(new Allocation(1L,1,new BigDecimal("2.000001")),new Allocation(2L,2,BigDecimal.ONE));
        assertEquals(List.of(new BigDecimal("6.67"),new BigDecimal("3.33")),TradeFeeService.shares(BigDecimal.TEN,unequal));
        assertThrows(BusinessException.class,()->TradeFeeService.shares(new BigDecimal("0.02"),equal));
    }

    @Test void protectedEvidenceCannotCrossDocumentOrBusinessBoundaries() {
        var file = new FileVO();
        var folder = FileFolderTypeEnum.FINANCE_EXPENSE;
        file.setFileType("jpg");
        file.setFileSize(512);
        file.setFolderType(folder.getValue());
        file.setFileKey(folder.getFolder()+"tradefee-new/photo.jpg");
        assertTrue(TradeFeeService.validImage(file,null));
        assertFalse(TradeFeeService.validImage(file,10L));
        file.setBusinessId(10L);
        assertTrue(TradeFeeService.validImage(file,10L));
        assertFalse(TradeFeeService.validImage(file,11L));
        file.setFileKey(folder.getFolder()+"imageFileId1-new/photo.jpg");
        assertFalse(TradeFeeService.validImage(file,10L));
        file.setFileKey(folder.getFolder()+"tradefee-10/photo.jpg");
        file.setFileType("svg");
        assertFalse(TradeFeeService.validImage(file,10L));
        file.setFileType("png");
        file.setFileSize(10*1024*1024);
        assertFalse(TradeFeeService.validImage(file,10L));
    }

    /** 已有核价标志不能代替当前差异说明，金额相等时不强求无关字段。 */
    @Test void staleVerificationCannotBypassPriceDifference() {
        var doc = new TradeFeeEntity();
        doc.price = new BigDecimal("1.12");
        doc.declarePrice = new BigDecimal("1.35");
        doc.verified = true;
        doc.remark = "已核实单位差异";
        assertDoesNotThrow(()->TradeFeeService.checkPrice(doc,true));
        assertThrows(BusinessException.class,()->TradeFeeService.checkPrice(doc,false));
        doc.remark = "  ";
        assertThrows(BusinessException.class,()->TradeFeeService.checkPrice(doc,true));
        doc.remark = null;
        assertThrows(BusinessException.class,()->TradeFeeService.checkPrice(doc,true));
        doc.declarePrice = new BigDecimal("1.120");
        assertDoesNotThrow(()->TradeFeeService.checkPrice(doc,false));
    }

    /** 分页扩展关联人员，导出必须重新应用非关联的记录范围。 */
    @Test @SuppressWarnings("unchecked")
    void exportDoesNotUseDisplayOnlyAccess() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        var dao = mock(TradeFeeDao.class);
        var scopes = mock(DataScopeOperations.class);
        var fields = mock(FieldAccess.class);
        var design = mock(PageDesignService.class);
        when(fields.canView("financeTradeFee","number")).thenReturn(true);
        when(design.schema("financeTradeFee")).thenReturn(new PageDesignService.Schema(0,List.of(),List.of(),null));
        when(dao.selectPage(any(Page.class),any())).thenReturn(new Page<TradeFeeEntity>());
        var service = new TradeFeeService(dao,null,null,null,null,null,null,null,null,null,null,null,
                scopes,null,fields,design,null,null,null,null,null,null,null,null);
        var query = new TradeFeeQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(10L);
        RequestUtil.setRequestUser(user);
        try {
            service.page(query);
            verify(scopes).read(any(LambdaQueryWrapper.class),eq(DataScopeTypeEnum.FINANCE_TRADE_FEE),any());
            clearInvocations(scopes);
            service.export(query);
            verify(scopes).query(any(LambdaQueryWrapper.class),eq(DataScopeTypeEnum.FINANCE_TRADE_FEE),any());
            verifyNoMoreInteractions(scopes);
        } finally {
            RequestUtil.remove();
        }
    }
    @Test void workshopFeesDoNotCollideWithInboundAndIndependentRequests() {
        var fee = new TradeFeeEntity();
        fee.kind = "费用申请";
        fee.feeId = 22L;
        fee.feeAmount = BigDecimal.TEN;
        TradeFeeService.calculate(fee);
        assertNull(fee.claimKey);
        fee.sourceId = 31L;
        TradeFeeService.calculate(fee);
        assertEquals("Q:31:22",fee.claimKey);
    }
    @Test void invoiceClaimUsesStableShipmentLineAndRoundsOnce() {
        var invoice = new TradeFeeEntity();
        invoice.kind = "出口发票";
        invoice.sourceLineId = 91L;
        invoice.quantity = new BigDecimal("3");
        invoice.declarePrice = new BigDecimal("1.335");
        TradeFeeService.calculate(invoice);
        assertEquals("S:91",invoice.claimKey);
        assertEquals(new BigDecimal("4.01"),invoice.amount);
        invoice.declarePrice = BigDecimal.ZERO;
        assertThrows(BusinessException.class,()->TradeFeeService.calculate(invoice));
    }

    @Test void importClaimUsesFeeAndLot() {
        var fee = new TradeFeeEntity();
        fee.kind = "进口费用";
        fee.sourceId = 31L;
        fee.feeId = 22L;
        assertThrows(BusinessException.class,()->TradeFeeService.calculate(fee));
        fee.feeAmount = new BigDecimal("12.50");
        TradeFeeService.calculate(fee);
        assertEquals("I:31:22",fee.claimKey);
        fee.feeId = 23L;
        TradeFeeService.calculate(fee);
        assertEquals("I:31:23",fee.claimKey);
    }

    @Test void rejectReturnAndReconfirm() {
        assertEquals("已退回",TradeFeeService.next("费用申请","已提交","reject"));
        assertEquals("已提交",TradeFeeService.next("费用申请","已退回","submit"));
        assertEquals("已确认",TradeFeeService.next("费用申请","已提交","confirm"));
        assertEquals("已提交",TradeFeeService.next("费用申请","已确认","unconfirm"));
        assertThrows(BusinessException.class,()->TradeFeeService.next("费用申请","已退回","confirm"));
        assertThrows(BusinessException.class,()->TradeFeeService.next("费用申请","已确认","confirm"));
    }

    @Test void rejectCrossKindOrSkippedApprovals() {
        assertThrows(BusinessException.class,()->TradeFeeService.next("出口发票","已审核","finance"));
        assertThrows(BusinessException.class,()->TradeFeeService.next("进口费用","已提交","finance"));
        assertThrows(BusinessException.class,()->TradeFeeService.next("进口费用","已财审","unapprove"));
        assertThrows(BusinessException.class,()->TradeFeeService.next("出口发票","已作废","submit"));
        assertThrows(BusinessException.class,()->TradeFeeService.next("费用申请","已提交","approve"));
        assertEquals("已财审",TradeFeeService.next("进口费用","已审核","finance"));
        assertEquals("已审核",TradeFeeService.next("进口费用","已财审","unfinance"));
        assertEquals("已退回",TradeFeeService.next("进口费用","已审核","reject"));
        assertEquals("已提交",TradeFeeService.next("出口发票","已审核","unapprove"));
    }
}
