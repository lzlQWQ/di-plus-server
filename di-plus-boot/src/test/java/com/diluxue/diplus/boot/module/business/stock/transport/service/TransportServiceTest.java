package com.diluxue.diplus.boot.module.business.stock.transport.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.SupplyFields.Reference;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.boot.module.business.stock.transport.dao.TransportDao;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.dto.TransportUpdateDTO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.vo.PackingVO;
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
import org.mockito.MockedStatic;
import org.springframework.web.bind.annotation.GetMapping;
import static org.junit.jupiter.api.Assertions.*;

/**
 * 装运业务不调用仓库及外部设备的定向回归。
 * @author DiPlus
 * @since 2026/12/29
 */
class TransportServiceTest {
    /** 装运单仅按本单键批量查询 -> 缺仓库权限只剩无仓任务 -> 撤销装运查询权后拒绝。 */
    @Test
    void referencesKeepWarehouseAndOwnerScope() {
        // 复用正式 MP 条件，避免测试只核对调用次数。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "transport-ref"), Transport.class);
        // 授权本人记录与仓库 41。
        var resolver = mock(DataScopeResolver.class);
        // 无仓库权限时该仓库也不得回显。
        when(resolver.resolve(DataScopeTypeEnum.STOCK_TRANSPORT)).thenReturn(new ResolvedDataScope(
                ResolvedDataScope.Kind.SELF, 7L, List.of()));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(new ResolvedDataScope(
                ResolvedDataScope.Kind.WAREHOUSES, 7L, List.of(), null, List.of(41L)));
        // 仓库编码、名称均可见，独立操作权稍后分别验证。
        var fields = mock(FieldAccess.class);
        // 仅模拟仓库档案字段授权。
        when(fields.canView(eq("basicWarehouse"), anyString())).thenReturn(true);
        // 捕获整批主键、仓库和本人约束，不读取任务附件、明细或来源编号。
        var documents = mock(TransportDao.class);
        // 以真实条件校验仓库并集不会覆盖本人限制。
        when(documents.selectList(any())).thenAnswer(call -> {
            // 该查询只选择单头主键。
            LambdaQueryWrapper<Transport> query = call.getArgument(0);
            // 去除 MP 生成的空白后比对业务条件。
            var sql = query.getSqlSegment().replaceAll("\\s+", "");
            // 无仓任务仍可显示，带仓任务必须获授档案查询权限。
            assertTrue(sql.contains("warehouse_idISNULL") && sql.contains("create_by="));
            assertTrue(query.getParamNameValuePairs().values().containsAll(List.of(7L, 101L, 102L)));
            assertEquals(StpAdminUtil.hasPermission("basic:warehouse:query"), sql.contains("warehouse_idIN"));
            assertEquals(StpAdminUtil.hasPermission("basic:warehouse:query"), query.getParamNameValuePairs().containsValue(41L));
            // 模拟只命中一个可见任务。
            var task = new Transport();
            // 真实单头键独立于预约或库存来源键。
            task.setId(101L);
            return List.of(task);
        });
        // 使用真实查询授权与原数据范围包装器。
        var service = new TransportService(documents, null, fields, new DataScopeOperations(resolver), resolver,
                null, null, null, null, null, null, null, null, null, null);
        // 在当前线程隔离两类操作授权。
        try (var auth = mockStatic(StpAdminUtil.class)) {
            // 非装运或无权空请求均不查询主单。
            assertEquals(Set.of(PageModule.stockTransport), service.referenceModules());
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.stockTransport, List.of()));
            auth.when(() -> StpAdminUtil.hasPermission("stock:transport:query")).thenReturn(true);
            // 即使有预约查询授权，其他库存单据也不能借用预约的记录范围。
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.stockSelfin, List.of(101L)));
            assertTrue(service.referenceIds(PageModule.stockTransport, List.of()).isEmpty());
            verifyNoInteractions(documents);
            // 先无仓库权限，再授予可见仓。两次均只取本批单据。
            assertEquals(List.of(101L), service.referenceIds(PageModule.stockTransport, List.of(101L, 102L)));
            auth.when(() -> StpAdminUtil.hasPermission("basic:warehouse:query")).thenReturn(true);
            assertEquals(List.of(101L), service.referenceIds(PageModule.stockTransport, List.of(101L, 102L)));
            verify(documents, times(2)).selectList(any());
        }
    }

    /**
     * 初始化真实 MP 字段 -> 分页使用所给记录，详情定位首条 -> 复用实际仓库与人员范围逻辑。
     * @param docs 待投影页，首条同时供详情使用
     * @param fields 测试中的字段权限
     * @param stock 已授权库存单查询
     * @param references 仓库及批次来源
     * @param supply 采购候选及历史授权结果
     * @return 使用指定记录和授权的装运服务
     */
    private TransportService referenceService(List<Transport> docs, FieldAccess fields, StockService stock,
                                              StockReferences references, SupplyService supply) {
        // 服务实际使用列映射，避免依赖测试执行次序。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "transport-links"), Transport.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "transport-link-lines"), TransportLine.class);
        // 本组只隔离字段与来源权限，仓库及本人收敛由独立用例覆盖。
        var resolver = mock(DataScopeResolver.class);
        // 仅对测试数据模拟仓库与单据均在范围内。
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of()));
        // 校验传入分页查询一次选择两类真实外键。
        var documents = mock(TransportDao.class);
        // 详情只读本组首单。
        when(documents.selectOne(any())).thenReturn(docs.getFirst());
        // 分页保留原顺序及总数，关联不可见不能丢行。
        when(documents.selectPage(any(Page.class), any())).thenAnswer(call -> {
            // 真实选择列需要包含已转主键和仓库键。
            LambdaQueryWrapper<Transport> query = call.getArgument(1);
            // 排除仅在测试实体上预填、真实查询未选取的情况。
            assertTrue(query.getSqlSelect().contains("stock_document_id") && query.getSqlSelect().contains("warehouse_id"));
            // 使用原分页容器返回当前测试页。
            Page<Transport> page = call.getArgument(0);
            // 模拟授权后正常分页。
            page.setRecords(docs);
            page.setTotal(docs.size());
            return page;
        });
        // 原明细始终从首单查询，不依赖保存请求。
        var lines = mock(TransportLineDao.class);
        // 详情行的引用来自持久化的关系。
        when(lines.selectList(any())).thenReturn(docs.getFirst().getLines());
        // 真实执行权限及投影，仅替换跨模块数据源。
        return new TransportService(documents, lines, fields, new DataScopeOperations(resolver), resolver,
                mock(PageDesignService.class), stock, references, null, supply, null, null, null, null, null);
    }

    /**
     * 绑定测试用户 -> 指定管理端入口 -> 明确未绑定开放账号，代办场景再单独覆盖。
     * @param current 测试线程的请求上下文
     */
    private void adminRequest(MockedStatic<RequestUtil> current) {
        // 已登录的管理端用户，操作权限由各测试独立指定。
        var user = mock(RequestUser.class);
        // 真实管理端请求同时具有入口和已认证身份。
        current.when(RequestUtil::getRequestUser).thenReturn(user);
        current.when(RequestUtil::getInterfaceEntry).thenReturn(ApiEntryEnum.ADMIN);
        // 真实管理端的开放账号为空。Mockito 默认返回的 Long 零值会被视为已绑定应用。
        current.when(RequestUtil::getOpenAccount).thenReturn(null);
    }

    /** 同仓两类入口 -> 复核各自权限和有效转单 -> 检查原单号、身份、字段失权及开放接口裁剪。 */
    @Test
    void receiptAndWarehouseReferencesFollowVisibleLabels() {
        // 已转入库的真实单头。
        var inbound = new Transport();
        // 三个标识不能互相替代，入库键超过 JS 安全整数。
        inbound.setId(1L);
        inbound.setKind(Kind.INBOUND.name());
        inbound.setStatus(State.CONVERTED.name());
        inbound.setWarehouseId(41L);
        inbound.setStockDocumentId(9007199254740993L);
        // 预约与入库共用仓库，预约入口未取得该仓库标签。
        var booking = new Transport();
        // 异常旧数据不能借用已转入库关系。
        booking.setId(2L);
        booking.setKind(Kind.BOOKING.name());
        booking.setWarehouseId(41L);
        booking.setStockDocumentId(inbound.getStockDocumentId());
        // 只开放列表和详情当前需要的字段。
        var fields = mock(FieldAccess.class);
        // 货品和附件仍然不可见。
        when(fields.canView("stockTransport", "warehouseId")).thenReturn(true);
        when(fields.canView("stockTransport", "stockDocumentId")).thenReturn(true);
        when(fields.canView(eq("basicWarehouse"), anyString())).thenReturn(true);
        // 入库编号按原单键批量返回。
        var stock = mock(StockService.class);
        // 详情分别覆盖有效编号、隐藏编号、原单键不匹配和开放应用读取。
        when(stock.transportReceiptNumbers(Set.of(inbound.getStockDocumentId()))).thenReturn(Map.of(inbound.getStockDocumentId(), "RK01"));
        when(stock.detail(StockKind.selfin, inbound.getStockDocumentId())).thenReturn(
                Map.of("id", "9007199254740993", "number", "RK01"), Map.of("id", "9007199254740993"),
                Map.of("id", "2", "number", "RK02"), Map.of("id", "9007199254740993", "number", "RK01"));
        // 预约未命中授权范围，入库仓库有权限。
        var references = mock(StockReferences.class);
        // 仓库范围和实际入口的标签都须命中。
        when(references.canSeeWarehouse(41L)).thenReturn(true);
        when(references.label(StockKind.selfin, "warehouseId", 41L)).thenReturn("成品仓");
        when(references.transportWarehouseLabels(StockKind.selfin, Set.of(41L))).thenReturn(Map.of(41L, "成品仓"));
        // 使用整页记录，不能对两条记录分别回查入库单。
        var service = referenceService(List.of(inbound, booking), fields, stock, references, null);
        // 查询不依赖表头或动态条件。
        var input = new TransportUpdateDTO.Query();
        // 覆盖同页多个入口的批量投影。
        input.setPageNum(1L);
        input.setPageSize(10L);
        // 隔离请求身份，避免影响其他用例。
        try (var auth = mockStatic(StpAdminUtil.class); var current = mockStatic(RequestUtil.class)) {
            // 仅管理端允许新的展示投影。
            auth.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);
            adminRequest(current);
            // 保留两条主单，但只有入库行命中授权来源。
            var page = service.page(input);
            // 回显名称与键成对出现，不能借同仓的另一个入口。
            assertEquals(2, page.total());
            assertEquals("41", page.list().getFirst().fields().get("warehouseId"));
            assertEquals("成品仓", page.list().getFirst().fields().get("warehouseName"));
            assertEquals("9007199254740993", page.list().getFirst().fields().get("stockDocumentId"));
            assertEquals("RK01", page.list().getFirst().fields().get("stockDocumentNumber"));
            assertFalse(page.list().getLast().fields().containsKey("warehouseId"));
            assertFalse(page.list().getLast().fields().containsKey("stockDocumentId"));
            // 详情仅在原单身份及原字段授权都有效时展示主键。
            assertEquals("9007199254740993", service.detail(1L, false).fields().get("stockDocumentId"));
            assertFalse(service.detail(1L, false).fields().containsKey("stockDocumentId"));
            // 回执错配时，另一张单据的编号也不能出现在详情中。
            var mismatch = service.detail(1L, false).fields();
            assertFalse(mismatch.containsKey("stockDocumentId"));
            assertFalse(mismatch.containsKey("stockDocumentNumber"));
            // 开放应用保留旧详情的编号，不增加主键或分页来源。
            current.when(RequestUtil::getInterfaceEntry).thenReturn(ApiEntryEnum.OPEN_API);
            var open = service.detail(1L, false).fields();
            // 额外记录标识不进入原接口。
            assertEquals("RK01", open.get("stockDocumentNumber"));
            assertFalse(open.containsKey("stockDocumentId"));
            assertFalse(service.page(input).list().getFirst().fields().containsKey("warehouseId"));
            // 撤转后遗留的键，以及其他类型任务误存的仓库键都不能沿用原标签。
            current.when(RequestUtil::getInterfaceEntry).thenReturn(ApiEntryEnum.ADMIN);
            inbound.setStatus(State.APPROVED.name());
            var cancelled = service.detail(1L, false).fields();
            assertFalse(cancelled.containsKey("stockDocumentId"));
            assertFalse(cancelled.containsKey("stockDocumentNumber"));
            inbound.setStatus(State.CONVERTED.name());
            inbound.setKind(Kind.AIR.name());
            var unrelated = service.detail(1L, false).fields();
            assertFalse(unrelated.containsKey("warehouseId"));
            assertFalse(unrelated.containsKey("warehouseName"));
            assertFalse(unrelated.containsKey("stockDocumentId"));
            assertFalse(unrelated.containsKey("stockDocumentNumber"));
            // 撤销字段后，即使仍有来源权限也不再查询。
            inbound.setKind(Kind.INBOUND.name());
            when(fields.canView(eq("stockTransport"), anyString())).thenReturn(false);
            assertFalse(service.page(input).list().getFirst().fields().containsKey("stockDocumentId"));
            assertFalse(service.detail(1L, false).fields().containsKey("stockDocumentNumber"));
            verify(stock, times(4)).detail(StockKind.selfin, inbound.getStockDocumentId());
            verify(stock).transportReceiptNumbers(Set.of(inbound.getStockDocumentId()));
            verify(references).transportWarehouseLabels(StockKind.allocate, Set.of(41L));
            verify(references).transportWarehouseLabels(StockKind.selfin, Set.of(41L));
        }
    }

    /** 面辅料采购行分别带出原单 -> 错配和无权不投影 -> 原采购行选择值与应用接口保持不变。 */
    @Test
    void purchaseReferencesNeedVisibleLabelsAndMatchingParent() {
        // 空运的采购行指向独立的采购单。
        var doc = new Transport();
        // 货品所属运输单键与采购行及父单互异。
        doc.setId(5L);
        doc.setKind(Kind.AIR.name());
        // 本次运输只有一条已保存的面料采购行。
        var row = source("PURCHASE", 32L);
        // 持久化父单用于再次核对供货模块的回查。
        row.setId(6L);
        row.setTransportId(5L);
        row.setSourceParentId(81L);
        doc.setLines(List.of(row));
        // 模拟采购原模块已完成行、主单、物料和采购仓授权。
        var supply = mock(SupplyService.class);
        // 采购行键永远用于选择，主单键只供显示。
        var fabric = new SupplyService.Option("32", "采购一 × 2", "81", "2",
                Map.of("purchaseId", new Reference("fabricPurchase", "81")));
        // 另一种物料必须使用独立的采购页面。
        var accessory = new SupplyService.Option("33", "采购二 × 1", "82", "1",
                Map.of("purchaseId", new Reference("accessoryPurchase", "82")));
        // 同一批内另外三行分别缺少可见标签、父单不一致和类别错误。
        when(supply.transportPurchases(null, null, false, true)).thenReturn(List.of(fabric, accessory,
                new SupplyService.Option("34", "", "81", "1", fabric.referenceKeys()),
                new SupplyService.Option("35", "采购三", "82", "1", fabric.referenceKeys()),
                new SupplyService.Option("36", "其他订单", "83", "1", Map.of("purchaseId", new Reference("productionOrder", "83")))));
        // 历史回显按采购行回查，不再查一次候选。
        when(supply.transportPurchases(32L, null, false, false)).thenReturn(List.of(fabric));
        // 先保留装运明细授权，随后单独撤销数量。
        var fields = mock(FieldAccess.class);
        // 可见原装运列不替代供货模块的引用授权。
        when(fields.canView(eq("stockTransport"), anyString())).thenReturn(true);
        // 本单不含仓库或库存单。
        var service = referenceService(List.of(doc), fields, null, null, supply);
        // 真实 JSON 检查字段省略及字符串主键。
        var mapper = new ObjectMapper();
        // 候选仅请求采购行，无额外查询参数。
        var input = new TransportUpdateDTO.Lookup("PURCHASE", null, null);
        // 区分管理端与开放代办。
        try (var auth = mockStatic(StpAdminUtil.class); var current = mockStatic(RequestUtil.class)) {
            // 使用管理端授权执行真实来源投影。
            auth.when(() -> StpAdminUtil.hasPermission("stock:transport:query")).thenReturn(true);
            adminRequest(current);
            // 检查所有候选，包括未授权和错误的原单。
            var choices = mapper.valueToTree(service.sources(input));
            // 真实类型与主键对应，选择值仍为采购明细键。
            assertEquals("32", choices.get(0).path("value").textValue());
            assertEquals("81", choices.get(0).path("sourceParentId").textValue());
            assertEquals("fabricPurchase", choices.get(0).path("sourceParentKind").textValue());
            assertEquals("accessoryPurchase", choices.get(1).path("sourceParentKind").textValue());
            assertFalse(choices.get(0).has("skuId"));
            assertFalse(choices.get(2).has("sourceParentId"));
            assertFalse(choices.get(3).has("sourceParentKind"));
            assertFalse(choices.get(4).has("sourceParentId"));
            // 持久化父单和原采购行都一致时才能读取引用。
            var item = mapper.valueToTree(service.detail(5L, false)).path("lines").get(0);
            // 明细主键、采购行和父单互不替换。
            assertEquals("6", item.path("id").textValue());
            assertEquals("32", item.path("sourceId").textValue());
            assertEquals("81", item.path("sourceParentId").textValue());
            assertEquals("fabricPurchase", item.path("sourceParentKind").textValue());
            // 历史归属变化时不能把原单动态值引到新单。
            row.setSourceParentId(82L);
            assertFalse(mapper.valueToTree(service.detail(5L, false)).path("lines").get(0).has("sourceParentId"));
            // 代办应用即使持有查询权也不新增来源键。
            row.setSourceParentId(81L);
            current.when(RequestUtil::getOpenAccount).thenReturn(7L);
            assertFalse(mapper.valueToTree(service.sources(input)).get(0).has("sourceParentKind"));
            // 仅有管理端入口、无登录人时，不能从已授权的采购行附带取得父单引用。
            current.when(RequestUtil::getOpenAccount).thenReturn(null);
            current.when(RequestUtil::getRequestUser).thenReturn(null);
            assertFalse(mapper.valueToTree(service.sources(input)).get(0).has("sourceParentId"));
            // 恢复有效管理端身份，单独检验目标字段撤权。
            adminRequest(current);
            // 无数量权时采购标签及其父单键一起裁剪。
            when(fields.canView("stockTransport", "quantity")).thenReturn(false);
            var hidden = mapper.valueToTree(service.detail(5L, false)).path("lines").get(0);
            // 采购行标签带有数量，不能通过附带引用取得可见值。
            assertFalse(hidden.has("sourceLabel") || hidden.has("sourceParentId") || hidden.has("sourceParentKind"));
            assertThrows(BusinessException.class, () -> service.sources(input));
            verify(supply, times(3)).transportPurchases(32L, null, false, false);
        }
    }

    /** 预约批次候选和票据复用真实成品键 -> 仅有款号时不猜规格 -> 仓库、来源与开放入口分别裁剪。 */
    @Test
    void lotReferencesKeepBatchIdentityAndReadOncePerDocument() {
        // 已审预约任务允许预览票据。
        var doc = new Transport();
        // 批次按原仓库 41 核对。
        doc.setId(5L);
        doc.setKind(Kind.BOOKING.name());
        doc.setStatus(State.APPROVED.name());
        doc.setWarehouseId(41L);
        // 同批查询两行，第二行没有历史规格。
        var first = source("LOT", 31L);
        // 原行键独立于批次键。
        first.setId(7L);
        first.setTransportId(5L);
        // 历史只有款号的批次不应借用同款其他行的 SKU。
        var second = source("LOT", 32L);
        // 同仓同款仍分别定位来源。
        second.setId(8L);
        second.setTransportId(5L);
        doc.setLines(List.of(first, second));
        // 原预约及来源字段均已授权。
        var fields = mock(FieldAccess.class);
        // 后续单独撤销仓库字段。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 配货选批需原业务可见字段及标签。
        var stock = mock(StockService.class);
        // 第二条选项缺少规格标签，第三条缺少款号标签。
        when(stock.authorized(eq(StockKind.allocate), anyString())).thenReturn(true);
        when(stock.options(StockKind.allocate, "lotId", null, null, 41L)).thenReturn(List.of(
                Map.of("value", "31", "label", "批次一", "available", "5", "styleId", "81", "styleName", "款号",
                        "skuId", "91", "skuName", "蓝色"),
                Map.of("value", "32", "label", "批次二", "available", "2", "styleId", "81", "styleName", "款号", "skuId", "92"),
                Map.of("value", "33", "label", "批次三", "available", "1", "styleId", "82", "skuId", "93", "skuName", "红色")));
        // 历史回显的批次与档案均通过来源范围复核。
        var references = mock(StockReferences.class);
        // 单头仓库和历史标签按原业务检查。
        when(references.canSeeWarehouse(41L)).thenReturn(true);
        when(references.label(StockKind.allocate, "warehouseId", 41L)).thenReturn("成品仓");
        when(references.label(eq(StockKind.allocate), eq("lotId"), anyLong())).thenReturn("原批次");
        // 同仓批次仅通过集合入口获取真实成品归属。
        when(references.transportLotReferences(41L, Set.of(31L, 32L))).thenReturn(
                Map.of(31L, Map.of("itemId", "81", "skuId", "91"), 32L, Map.of("itemId", "81")));
        // 复用实际候选与票据逻辑。
        var service = referenceService(List.of(doc), fields, stock, references, null);
        // 批次查询只能指定已获授权的仓库。
        var input = new TransportUpdateDTO.Lookup("LOT", null, 41L);
        // 序列化后检查无权键完全省略。
        var mapper = new ObjectMapper();
        // 只有管理端票据与详情可增加展示字段。
        try (var auth = mockStatic(StpAdminUtil.class); var current = mockStatic(RequestUtil.class)) {
            // 原菜单及预约票动作都已通过。
            auth.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);
            adminRequest(current);
            // 候选必须保留批次选择值和同条标签。
            var choices = mapper.valueToTree(service.sources(input));
            // 无规格标签及无款号标签均不返回相应主键。
            assertEquals("31", choices.get(0).path("value").textValue());
            assertEquals("81", choices.get(0).path("itemId").textValue());
            assertEquals("91", choices.get(0).path("skuId").textValue());
            assertFalse(choices.get(1).has("skuId"));
            assertFalse(choices.get(2).has("itemId") || choices.get(2).has("skuId"));
            // 票据回显只采用已保存的同仓批次关联。
            var lines = mapper.valueToTree(service.detail(5L, true)).path("lines");
            // 历史无规格的行仍显示有权款号。
            assertEquals("31", lines.get(0).path("sourceId").textValue());
            assertEquals("91", lines.get(0).path("skuId").textValue());
            assertEquals("81", lines.get(1).path("itemId").textValue());
            assertFalse(lines.get(1).has("skuId"));
            // 单独撤销规格权不会影响有权限的款号。
            when(stock.authorized(StockKind.allocate, "skuId")).thenReturn(false);
            assertFalse(mapper.valueToTree(service.sources(input)).get(0).has("skuId"));
            // 开放入口仍按原响应返回批次。
            current.when(RequestUtil::getInterfaceEntry).thenReturn(ApiEntryEnum.OPEN_API);
            assertFalse(mapper.valueToTree(service.sources(input)).get(0).has("itemId"));
            assertFalse(mapper.valueToTree(service.detail(5L, false)).path("lines").get(0).has("itemId"));
            // 原仓库字段撤权后不再加载档案键。
            current.when(RequestUtil::getInterfaceEntry).thenReturn(ApiEntryEnum.ADMIN);
            when(fields.canView("stockTransport", "warehouseId")).thenReturn(false);
            assertFalse(mapper.valueToTree(service.detail(5L, false)).path("lines").get(0).has("itemId"));
            verify(references).transportLotReferences(41L, Set.of(31L, 32L));
        }
    }

    /**
     * 组装已绑定的表头字段和值 -> 供分页请求验证显示值与权限。
     * @param field 单头页面列
     * @param text 显示文本
     * @return 与管理端查询参数相同的表头条件
     */
    private PageParam.HeaderFilter filter(String field, String text) {
        // 业务列标识和输入值分别绑定，用户文本不能成为 SQL 列。
        var filter = new PageParam.HeaderFilter();
        // 按管理端字段和文本原样构造条件。
        filter.setField(field);
        filter.setValue(text);
        return filter;
    }

    /** 组合查询区、动态条件和表头 -> 在 DAO 执行前核对真实 MP 片段及绑定值 -> 验证返回总数和字段裁剪。 */
    @Test
    void transportHeadersApplyBeforeCountAndPaging() {
        // 在内存中初始化列映射，保留真实的 Lambda、授权分组和查询顺序。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "transport-page"), Transport.class);
        // 使用真实数据范围包装器，仓库和本人、部门范围分别收敛。
        var resolver = mock(DataScopeResolver.class);
        // 用户可见本人或部门 23 的任务，其中带仓库的任务只能来自仓库 41。
        when(resolver.resolve(DataScopeTypeEnum.STOCK_TRANSPORT)).thenReturn(new ResolvedDataScope(
                ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 7L, List.of(23L)));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(new ResolvedDataScope(
                ResolvedDataScope.Kind.WAREHOUSES, 7L, List.of(), null, List.of(41L)));
        // 动态字段解析结果代表当前用户可检索的文本列，后续条件构造使用正式实现。
        var design = mock(PageDesignService.class);
        // 保留原筛选协议，不将扩展条件改成表头条件。
        var extension = "{\"ext_10003\":[\"冬装\"]}";
        // 验证动态条件在组合查排后仍使用绑定参数且进入分页查询。
        when(design.filters("stockTransport", extension)).thenReturn(List.of(new PageDesignService.Filter("ext_10003", List.of("冬装"), true)));
        when(design.<Transport>restrict(any(), eq("stockTransport"), eq(extension))).thenCallRealMethod();
        // 授予可见表头查询权，保留对备注的裁剪。
        var fields = mock(FieldAccess.class);
        // 既有单头投影与表头校验使用同一授权对象。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("stockTransport", "remark")).thenReturn(false);
        // 只替代数据库执行，捕获分页对象和最终 SQL 条件。
        var documents = mock(TransportDao.class);
        // 检查服务调用的正是当前页，并模拟全量查询命中 11 条、第二页 1 条。
        when(documents.selectPage(any(Page.class), any())).thenAnswer(call -> {
            // 分页信息直接来自请求，不允许先查第一页再过滤。
            Page<Transport> page = call.getArgument(0);
            // 取最后送入 DAO 的业务及权限条件，不能用筛选前的局部片段代替。
            LambdaQueryWrapper<Transport> wrapper = call.getArgument(1);
            // 标准化空格以核对 SQL 的条件和排序优先级。
            var sql = wrapper.getSqlSegment().replaceAll("\\s+", " ");
            // 核对页码、条数和原编号、类型、状态过滤。
            assertEquals(2L, page.getCurrent());
            assertEquals(10L, page.getSize());
            assertTrue(sql.contains("number LIKE") && sql.contains("kind =") && sql.contains("status ="), sql);
            // 查询按中文显示内容处理两个枚举，柜号仍使用静态属性映射。
            assertTrue(sql.contains("CASE kind") && sql.contains("THEN '预装柜'") && sql.contains("reference LIKE"), sql);
            assertTrue(sql.contains("support_page_value") && sql.contains("warehouse_id IS NULL OR warehouse_id IN"), sql);
            assertTrue(sql.contains("create_by =") && sql.contains("OR department_id IN"), sql);
            // 首选中文状态顺序，其次是原创建时间和稳定主键。
            assertTrue(sql.contains("ORDER BY CASE status") && sql.contains("THEN '已派工'"), sql);
            assertTrue(sql.replace(" ", "").endsWith("ENDASC,create_timeDESC,idDESC"), sql);
            // 用户输入只在绑定值中出现，通配符按字面匹配，部门和仓库条件不得丢失。
            var values = wrapper.getParamNameValuePairs().values();
            // 核对所有层次的同时命中条件。
            assertTrue(values.containsAll(List.of("%TY%", "CABINET", "DRAFT", "%装柜%", "%A\\%\\_B%", "冬装", 7L, 23L, 41L)), sql);
            assertFalse(sql.contains("A%_B") || sql.contains("冬装"));
            // 使用超出前端安全整数的主键，确认保留分页返回契约。
            var row = new Transport();
            // 模拟数据库行同时含可见编号和受限备注。
            row.setId(9007199254740993L);
            row.setNumber("TY002");
            row.setRemark("不可见");
            // 一页只返回当前页记录，total 独立保留全量命中数。
            page.setTotal(11);
            page.setRecords(List.of(row));
            return page;
        });
        // 从同一服务入口应用固定字段、仓库范围和动态筛选。
        var service = new TransportService(documents, null, fields, new DataScopeOperations(resolver), resolver, design,
                null, null, null, null, null, null, null, null, null);
        // 查询区使用原业务代码，中文表头和字面特殊字符另行提交。
        var input = new TransportUpdateDTO.Query();
        // 保留第二页和原生业务条件。
        input.setPageNum(2L);
        input.setPageSize(10L);
        input.setNumber("TY");
        input.setKind("CABINET");
        input.setStatus("DRAFT");
        input.setExtensionFilter(extension);
        input.setHeaderFilters(List.of(filter("kind", "装柜"), filter("reference", "A%_B")));
        // 使用另一枚举列排序，验证查询和排序可分别选择字段。
        var sort = new PageParam.HeaderSort();
        // 排序依据为中文状态名。
        sort.setField("status");
        sort.setAsc(true);
        input.setHeaderSort(sort);
        // 只替代身份提供者，保持 PageUtil 和数据范围实际执行。
        try (var auth = mockStatic(StpAdminUtil.class); var current = mockStatic(FieldAccess.class)) {
            // 字段、菜单及仓库授权在当前线程生效。
            auth.when(() -> StpAdminUtil.hasPermission(anyString())).thenReturn(true);
            current.when(FieldAccess::current).thenReturn(fields);
            // 调用真实分页服务并检查总数和逐行字段裁剪。
            var result = service.page(input);
            // 受限备注不在返回键中，主键仍按字符串输出。
            assertEquals(11L, result.total());
            assertEquals(1, result.list().size());
            assertEquals("9007199254740993", result.list().getFirst().fields().get("id"));
            assertFalse(result.list().getFirst().fields().containsKey("remark"));
        }
    }

    /** 仅传原查询区参数 -> 保留默认排序 -> 失去仓库查看权时仍按创建人和空仓库共同收窄结果。 */
    @Test
    void legacyTransportQueryKeepsOrderAndWarehouseRestrictions() {
        // 旧应用不传表头参数，查询区仍使用任务代码。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "transport-legacy"), Transport.class);
        // 范围本身允许全部仓库，但基础资料菜单不可查，不能扩大到有仓库的记录。
        var resolver = mock(DataScopeResolver.class);
        // 仅本人范围与仓库基础资料查看权分别处理。
        when(resolver.resolve(DataScopeTypeEnum.STOCK_TRANSPORT))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of()));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of()));
        // 用户保留原任务类型查询权。
        var fields = mock(FieldAccess.class);
        // 原类型代码的授权与字段显示相同。
        when(fields.canView("stockTransport", "kind")).thenReturn(true);
        // 核验无表头调用最终发送的 SQL 和范围。
        var documents = mock(TransportDao.class);
        // 模拟没有命中记录的页，不执行外部查询。
        when(documents.selectPage(any(Page.class), any())).thenAnswer(call -> {
            // 真实生成的条件同时覆盖查询区、授权和稳定排序。
            LambdaQueryWrapper<Transport> wrapper = call.getArgument(1);
            // 忽略 SQL 空白，不依赖参数序号。
            var sql = wrapper.getSqlSegment().replaceAll("\\s+", "");
            // 全部仓库范围不能代替缺失的菜单查看权。
            assertTrue(sql.contains("kind=") && sql.contains("warehouse_idISNULL") && sql.contains("create_by="), sql);
            assertTrue(sql.endsWith("ORDERBYcreate_timeDESC,idDESC") && !sql.contains("CASE"), sql);
            assertTrue(wrapper.getParamNameValuePairs().values().containsAll(List.of("DISPATCH", 7L)));
            return call.getArgument(0);
        });
        // 原应用沿用分页服务，未传扩展条件。
        var service = new TransportService(documents, null, fields, new DataScopeOperations(resolver), resolver,
                mock(PageDesignService.class), null, null, null, null, null, null, null, null, null);
        // 保留旧请求的三个参数。
        var input = new TransportUpdateDTO.Query();
        // 派工申请不要求仓库。
        input.setPageNum(1L);
        input.setPageSize(10L);
        input.setKind("DISPATCH");
        // 授予装运查询，不授予基础仓库查看。
        try (var auth = mockStatic(StpAdminUtil.class)) {
            // 验证空集合不改变列表总数的返回格式。
            auth.when(() -> StpAdminUtil.hasPermission("stock:transport:query")).thenReturn(true);
            assertEquals(0L, service.page(input).total());
            verify(documents).selectPage(any(Page.class), any());
        }
    }

    /** 分别提交无权字段、非单头字段、重复列和越权排序 -> 拒绝执行任何分页或总数查询。 */
    @Test
    void rejectsHiddenUnknownAndRepeatedTransportHeaders() {
        // 提供合法分页数据，使失败原因仅来自表头校验。
        var input = new TransportUpdateDTO.Query();
        // 分页与普通查询保持一致。
        input.setPageNum(1L);
        input.setPageSize(10L);
        // 仅有编号查看权，未知列与隐藏列均不可用。
        var fields = mock(FieldAccess.class);
        // 编号合法，但相同编号条件不可重复提交。
        when(fields.canView("stockTransport", "number")).thenReturn(true);
        // 数据访问替身用于断言拒绝时没有越权计数。
        var documents = mock(TransportDao.class);
        // 表头应在读取仓库及实际计数之前被拦截。
        var service = new TransportService(documents, null, fields, null, null, mock(PageDesignService.class),
                null, null, null, null, null, null, null, null, null);
        // 对授权操作和字段权限分别取值。
        try (var auth = mockStatic(StpAdminUtil.class); var current = mockStatic(FieldAccess.class)) {
            // 授予页面查询权，不能由此推导全部字段可见。
            auth.when(() -> StpAdminUtil.hasPermission("stock:transport:query")).thenReturn(true);
            current.when(FieldAccess::current).thenReturn(fields);
            // 依次核对不可见备注、非表头仓库、扩展字段和重复编号。
            for (var filters : List.of(List.of(filter("remark", "A")), List.of(filter("warehouseId", "41")),
                    List.of(filter("ext_10003", "A")), List.of(filter("number", "A"), filter("number", "B")))) {
                // 每次只测试一组非法条件，不能降级成无条件查询。
                input.setHeaderFilters(filters);
                assertThrows(BusinessException.class, () -> service.page(input));
            }
            // 只传排序也必须通过同样的字段授权检查。
            var sort = new PageParam.HeaderSort();
            // 清空前次条件以免掩盖排序权限错误。
            input.setHeaderFilters(null);
            sort.setField("remark");
            sort.setAsc(false);
            input.setHeaderSort(sort);
            assertThrows(BusinessException.class, () -> service.page(input));
            // 越权查询不允许读取记录或总数。
            verifyNoInteractions(documents);
        }
    }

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

    /** 分批装运保留原数量 -> 建议量仅扣可见装运，保存仍按锁定的全局占量，开放代办和状态失权不附加信息。 */
    @Test
    void suggestionsCannotExposeOrReplaceGlobalReservations() {
        // 按真实单头、明细映射编译查询条件，断言有效状态与范围限制。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "transport-held"), Transport.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "transport-held-lines"), TransportLine.class);
        // 当前用户只能读取自己的装运单。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.STOCK_TRANSPORT)).thenReturn(new ResolvedDataScope(
                ResolvedDataScope.Kind.SELF, 7L, List.of()));
        // 首轮开放全部装运展示字段，后续单独撤销状态权限。
        var fields = mock(FieldAccess.class);
        when(fields.canView(eq("stockTransport"), anyString())).thenReturn(true);
        // 独立拦截装运单头范围查询，测试不连接数据库。
        var documents = mock(TransportDao.class);
        // 保留一条已经完结的可见占用。
        var visible = new Transport();
        visible.setId(302L);
        visible.setStatus("FINISHED");
        // 检验先按任务有效期及权限取交集，再提供限定单头主键。
        when(documents.selectList(any())).thenAnswer(call -> {
            // 只接受本人、同类、非作废的单头。完结仍然占用。
            LambdaQueryWrapper<Transport> query = call.getArgument(0);
            // 去除换行和空格，核对真实字段及有效状态。
            var sql = query.getSqlSegment().replaceAll("\\s+", "");
            assertTrue(sql.contains("create_by=") && sql.contains("kind=") && sql.contains("statusNOTIN"));
            // 检查绑定的操作人和任务集合，避免把完结任务误作释放。
            var args = query.getParamNameValuePairs().values();
            assertTrue(args.containsAll(List.of(7L, 302L, 303L, "VOID", "CONVERTED")));
            assertFalse(args.contains("FINISHED"));
            assertTrue(args.contains("CABINET") || args.contains("PLAN"));
            return List.of(visible);
        });
        // 同一来源并存本人和其他部门的装运记录。
        var lines = mock(TransportLineDao.class);
        // 本人曾装运带有六位小数的数量，验证精度。
        var mine = source("SALE", 91L);
        mine.setTransportId(302L);
        mine.setQuantity(new BigDecimal("3.999999"));
        // 另一个部门已占用一件，不能从建议量推断。
        var other = source("SALE", 91L);
        other.setTransportId(303L);
        // 建议量与保存检查均查询同一批来源明细，分别断言范围。
        when(lines.selectList(any())).thenAnswer(call -> {
            // 捕获实际来源类型及主键条件。
            LambdaQueryWrapper<TransportLine> query = call.getArgument(0);
            // 检查写入时使用的全局状态子查询。
            var sql = query.getSqlSegment().replaceAll("\\s+", "");
            // 来源键和排除的本单键均使用参数绑定。
            var args = query.getParamNameValuePairs().values();
            assertTrue(sql.contains("source_type=") && args.contains(91L));
            // 全局限额只排除本单和已释放的记录，不排除其他部门或人员。
            if (sql.contains("stock_transport")) {
                assertTrue(sql.contains("statusNOTIN('VOID','CONVERTED')"));
                assertFalse(sql.contains("create_by"));
                assertTrue(args.contains(304L));
            } else {
                assertTrue(args.contains("SALE") || args.contains("ALLOCATE"));
                assertTrue(sql.contains("source_idIN"));
            }
            return List.of(mine, other);
        });
        // 分离库存候选和写事务内的精确锁单。
        var stock = mock(StockService.class);
        // 原来源十件，保持数据库小数精度。
        var sale = new StockDocument();
        sale.id = 91L;
        sale.number = "XS-91";
        sale.totalQuantity = new BigDecimal("10.000000");
        // 普通选单和锁单必须读取同一个真实来源。
        when(stock.transportSources(StockKind.sale, null, null, false)).thenReturn(List.of(sale));
        when(stock.transportSources(StockKind.sale, null, sale.id, true)).thenReturn(List.of(sale));
        when(stock.transportSources(StockKind.allocate, null, null, false)).thenReturn(List.of(sale));
        // 使用真实服务执行字段复核及按范围扣减。
        var service = new TransportService(documents, lines, fields, new DataScopeOperations(resolver), resolver,
                null, stock, null, null, null, null, null, null, null, null);
        // 单号条件留空，不传任何可排除的任务主键。
        var request = new TransportUpdateDTO.Lookup("SALE", null, null);
        // 隔离当前管理端与开放代办身份。
        try (var auth = mockStatic(StpAdminUtil.class); var current = mockStatic(RequestUtil.class)) {
            // 赋予页面查询操作与管理端登录身份。
            auth.when(() -> StpAdminUtil.hasPermission("stock:transport:query")).thenReturn(true);
            adminRequest(current);
            // 读取同源原始数量和扣除本人成交量后的建议值。
            var item = service.sources(request).getFirst();
            assertEquals("10.000000", item.available());
            assertEquals("6.000001", item.visibleRemaining());
            // 按建议量提交仍可能与其他部门冲突。先验证拒绝超限，再验证最后一件。
            var task = new Transport();
            task.setId(304L);
            // 尝试以可见余额下单时，仍由原事务复核全局余额。
            var row = source("SALE", 91L);
            row.setQuantity(new BigDecimal(item.visibleRemaining()));
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "verifySource", task, row));
            // 缩减到实际允许值后才应通过原单锁校验。
            row.setQuantity(new BigDecimal("5.000001"));
            ReflectionTestUtils.invokeMethod(service, "verifySource", task, row);
            verify(stock, times(2)).transportSources(StockKind.sale, null, sale.id, true);
            // 切换为配货来源，模拟可见的发货计划用尽额度。
            mine.setSourceType("ALLOCATE");
            other.setSourceType("ALLOCATE");
            mine.setQuantity(BigDecimal.TEN);
            // 发货计划按同样规则返回零余额。
            var plan = service.sources(new TransportUpdateDTO.Lookup("ALLOCATE", null, null)).getFirst();
            assertEquals(0, BigDecimal.ZERO.compareTo(new BigDecimal(plan.visibleRemaining())));
            // 隐藏状态时不得根据有效或作废的差异反推数量。
            when(fields.canView("stockTransport", "status")).thenReturn(false);
            assertNull(service.sources(request).getFirst().visibleRemaining());
            // 即使人员有字段授权，开放代办也不能得到管理端提示。
            when(fields.canView("stockTransport", "status")).thenReturn(true);
            current.when(RequestUtil::getOpenAccount).thenReturn(7L);
            // 最终序列化结果不含隐藏键和余额，失权分支不能查询占量。
            var json = new ObjectMapper().valueToTree(service.sources(request)).get(0);
            assertFalse(json.has("visibleRemaining"));
            assertFalse(json.has("saleId"));
            verify(documents, times(2)).selectList(any());
        }
    }

    /** 装箱候选按授权关联销售出库 -> 对照详情原键 -> 核对入库、撤权、代办和作废历史均不借用销售关联。 */
    @Test
    void cabinetPackingRequiresCurrentSaleKeysAndBothPermissions() {
        // 使用正式列映射检查柜单及装箱行查询。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "packing-links"), Transport.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "packing-links-lines"), TransportLine.class);
        // 限定测试为装运来源字段和单据身份检查。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of()));
        // 先提供完整装运字段，独立控制原销售授权。
        var fields = mock(FieldAccess.class);
        when(fields.canView(eq("stockTransport"), anyString())).thenReturn(true);
        // 按单号加载原计划所属的柜单。
        var documents = mock(TransportDao.class);
        // 本柜尚在草稿阶段，其已保存数量也要计入。
        var doc = new Transport();
        doc.setId(305L);
        doc.setKind("CABINET");
        doc.setStatus("DRAFT");
        // 详情精确读取当前单头。
        when(documents.selectOne(any())).thenReturn(doc);
        // 复用同一条原始装运明细。
        var lines = mock(TransportLineDao.class);
        // 行主键、来源计划和所属柜单分别设置。
        var row = source("PACKING", 92L);
        row.setId(201L);
        row.setTransportId(doc.getId());
        // 候选占用和详情只返回当前单的真实行。
        when(lines.selectList(any())).thenReturn(List.of(row));
        when(documents.selectList(any())).thenReturn(List.of(doc));
        // 原销售单号字段允许读取，操作许可稍后授予。
        var stock = mock(StockService.class);
        when(stock.authorized(StockKind.sale, "number")).thenReturn(true);
        // 通过装箱服务模拟已通过范围检查的计划。
        var packing = mock(PackingService.class);
        // 销售出库键超出前端安全整数，必须按字符串传递。
        var plan = new PackingVO();
        plan.id = 92L;
        plan.kind = "sale";
        plan.number = "ZX-92";
        plan.quantity = 10;
        plan.documentNumber = "XS-91";
        plan.documentId = 90071992547409923L;
        // 有效计划与作废历史使用不同回查，后者只提供原标签。
        when(packing.transportSources(null)).thenReturn(List.of(plan));
        when(packing.loadForTransport(92L)).thenReturn(plan);
        when(packing.transportHistoryLabel(92L)).thenReturn(plan.number);
        // 真实校验装箱与出库单权限及明细所属。
        var service = new TransportService(documents, lines, fields, new DataScopeOperations(resolver), resolver,
                mock(PageDesignService.class), stock, null, null, null, packing, null, null, null, null);
        // 选择装箱来源，不以出库单代替计划主键。
        var request = new TransportUpdateDTO.Lookup("PACKING", null, null);
        // 核验前端看到的响应字段。
        var mapper = new ObjectMapper();
        // 在同一测试线程切换授权与入口。
        try (var auth = mockStatic(StpAdminUtil.class); var current = mockStatic(RequestUtil.class)) {
            // 仅授权装运入口，原销售单号和主键都不能回传。
            adminRequest(current);
            auth.when(() -> StpAdminUtil.hasPermission("stock:transport:query")).thenReturn(true);
            assertNull(service.sources(request).getFirst().saleId());
            // 授予原销售单查询权后重读候选。
            auth.when(() -> StpAdminUtil.hasPermission("stock:sale:query")).thenReturn(true);
            // 确认计划量扣减当前草稿，双键按各自角色回显。
            var item = service.sources(request).getFirst();
            assertEquals("92", item.value());
            assertEquals("9", item.visibleRemaining());
            assertEquals("90071992547409923", item.saleId());
            assertEquals("XS-91", item.saleNumber());
            // 明细仍以计划为主键，只读归属值不能当作建议余额。
            var detail = mapper.valueToTree(service.detail(doc.getId(), false)).path("lines").get(0);
            assertEquals("92", detail.path("sourceId").textValue());
            assertEquals("90071992547409923", detail.path("saleId").textValue());
            assertFalse(detail.has("visibleRemaining"));
            // 作废后只显示原计划标签。
            doc.setStatus("VOID");
            assertFalse(mapper.valueToTree(service.detail(doc.getId(), false)).path("lines").get(0).has("saleId"));
            // 入库计划不能附带销售键。
            plan.kind = "selfin";
            assertNull(service.sources(request).getFirst().saleNumber());
            plan.kind = "sale";
            // 来源字段撤权时计划服务不提供原单键。
            plan.documentId = null;
            assertNull(service.sources(request).getFirst().saleNumber());
            // 即使计划字段完整，也须检查原出库单号字段。
            plan.documentId = 91L;
            when(stock.authorized(StockKind.sale, "number")).thenReturn(false);
            assertNull(service.sources(request).getFirst().saleId());
            // 开放应用代办不能额外读取页面引用。
            when(stock.authorized(StockKind.sale, "number")).thenReturn(true);
            current.when(RequestUtil::getOpenAccount).thenReturn(7L);
            assertFalse(mapper.valueToTree(service.sources(request)).get(0).has("saleNumber"));
        }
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
