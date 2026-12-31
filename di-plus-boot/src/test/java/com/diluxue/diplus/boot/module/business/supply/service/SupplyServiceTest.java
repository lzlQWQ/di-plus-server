package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.util.ArrayList;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.dao.PartnerSupplierAddressDao;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.SupplyQueryDTO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.schedule.domain.dto.ScheduleDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.SupplyFields.Reference;
import java.time.LocalDate;
import com.diluxue.diplus.base.common.exception.BusinessException;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import org.springframework.test.util.ReflectionTestUtils;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 供给单据的来源、权限隔离、库存占用与状态流转回归。 */
class SupplyServiceTest {
    /** 入库来源、赠量和条码共用一条检验链 -> 逐层核实来源 -> 再次打开时对已消失来源只检查一次。 */
    @Test
    void inboundDetailReusesOnlyCurrentAuthorizedTraceIncludingMissingSource() {
        // 按主键和记录范围生成真实查询条件，单独执行该用例无需其他测试初始化。
        var builder = new MapperBuilderAssistant(new MybatisConfiguration(), "inboundTrace");
        builder.setCurrentNamespace("inboundTrace");
        TableInfoHelper.initTableInfo(builder, SupplyRecord.class);
        // 按真实类型和字段进行权限判断，持久层模拟收货、送货和质检记录。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 单据范围保持可见，通过移除直接来源验证缺失部分不会由旧结果补回。
            var resolver = mock(DataScopeResolver.class);
            var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of());
            when(resolver.read(any())).thenReturn(all);
            when(resolver.resolve(any())).thenReturn(all);
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            // 完整入库链为入库、检验、收货、送货。
            var inbound = claim(1, "Inbound", "POSTED", 5);
            inbound.sourceId = 2L;
            inbound.giftQuantity = BigDecimal.ONE;
            inbound.materialBarcode = "ROLL-77";
            var quality = claim(2, "Quality", "APPROVED", 5);
            quality.number = "QC-2";
            quality.sourceId = 3L;
            var receipt = claim(3, "Receipt", "APPROVED", 5);
            receipt.sourceId = 4L;
            var delivery = claim(4, "FabricDelivery", "APPROVED", 5);
            delivery.deliveryBarcode = inbound.materialBarcode;
            // 第二次读取检验单时已不可用，之前授权的送货结果也不得沿用。
            var dao = mock(SupplyDao.class);
            when(dao.selectById(2L)).thenReturn(quality).thenReturn(null);
            when(dao.selectById(3L)).thenReturn(receipt);
            when(dao.selectById(4L)).thenReturn(delivery);
            when(dao.deliveryReferences(false, all, all, List.of(4L))).thenReturn(List.of(4L));
            // 只有首次核实每一层时才执行带范围的主键查询。
            var origin = new Page<SupplyRecord>(1, 1, false).setRecords(List.of(inbound));
            doReturn(origin, new Page<SupplyRecord>(1, 1, false).setRecords(List.of(quality)),
                    new Page<SupplyRecord>(1, 1, false).setRecords(List.of(receipt)),
                    new Page<SupplyRecord>(1, 1, false).setRecords(List.of(delivery)), origin)
                    .when(dao).selectPage(any(), any());
            var service = new SupplyService(dao, null, fields, null, new DataScopeOperations(resolver), resolver,
                    null, null, null, null, null, null, null, null, null);
            // 同一响应涉及三处沿链读取，但每层只识别和校验一次。
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            var detail = service.detail(SupplyKind.Inbound, 1L);
            assertEquals("QC-2", detail.get("sourceIdLabel"));
            assertEquals(Map.of("sourceId", new Reference("supplyQuality", "2")), detail.get("referenceKeys"));
            assertEquals("1", detail.get("giftQuantity"));
            assertEquals("ROLL-77", detail.get("materialBarcode"));
            verify(dao, times(4)).selectPage(any(), any());
            verify(dao).selectById(2L);
            // 撤权后不沿用上次结果，缺失的质检单也不反复查找。
            var missing = service.detail(SupplyKind.Inbound, 1L);
            for (var key : List.of("sourceId", "sourceIdLabel", "giftQuantity", "materialBarcode", "referenceKeys")) {
                assertFalse(missing.containsKey(key));
            }
            verify(dao, times(5)).selectPage(any(), any());
            verify(dao, times(2)).selectById(2L);
            verify(dao).selectById(3L);
            verify(dao).selectById(4L);
        } finally {
            // 释放当前测试身份。
            RequestUtil.remove();
        }
    }

    /** 同页重复采购行只读一次 -> 错配物料不借用同页信息 -> 再次打开时按最新字段、明细和记录权限收敛。 */
    @Test
    void receiptPageBatchesPurchaseReadsAndDetailRechecksMissingAndRevokedSources() {
        // 初始化 lambda 字段映射，保持真实范围包装器，测试不连接数据库。
        var builder = new MapperBuilderAssistant(new MybatisConfiguration(), "receiptProjection");
        builder.setCurrentNamespace("receiptProjection");
        for (var type : List.of(SupplyRecord.class, TradeOrderEntity.class, OrderLineEntity.class, MaterialItemEntity.class)) {
            TableInfoHelper.initTableInfo(builder, type);
        }
        // 先允许操作权限通过，后续分开撤销采购字段与可见明细。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 仓库与单据可查，采购、物料仍须使用操作范围。
            var resolver = mock(DataScopeResolver.class);
            var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of());
            when(resolver.read(any())).thenReturn(all);
            when(resolver.resolve(any())).thenReturn(all);
            // 辅料及辅料采购字段无权，不能借其范围补面料缺失结果。
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canView("materialAccessory", "code")).thenReturn(false);
            when(fields.canView("accessoryPurchase", "orderNo")).thenReturn(false);
            // 一张单头被三张收货引用，第三张物料不匹配。
            var dao = mock(SupplyDao.class);
            var rows = List.of(claim(1, "Receipt", "DRAFT", 4), claim(2, "Receipt", "DRAFT", 5), claim(3, "Receipt", "DRAFT", 2));
            for (var row : rows) {
                row.purchaseOrderId = 99L;
                row.materialId = row.id == 3L ? 212L : 211L;
                row.partyId = 400L;
                row.unit = "米";
                row.version = 7;
            }
            // 列表保留总数，详情精准读取不再查询总数。
            doAnswer(call -> {
                Page<SupplyRecord> page = call.getArgument(0);
                if (page.getSize() == 1) {
                    assertFalse(page.searchCount());
                    return page.setRecords(List.of(rows.getFirst()));
                }
                assertTrue(page.searchCount());
                return page.setTotal(rows.size()).setRecords(rows);
            }).when(dao).selectPage(any(), any());
            // 采购来源与档案各自只返回授权数据。
            var orders = mock(TradeOrderDao.class);
            var head = new TradeOrderEntity();
            head.setId(99L);
            head.setOrderNo("PO-01");
            head.setKind(OrderKind.FABRIC_PURCHASE.name());
            head.setPartyId(400L);
            head.setPartyName("供方甲");
            head.setCurrencyName("人民币");
            when(orders.selectList(any())).thenReturn(List.of(head));
            // 采购标签必须取自与单头相符的真实明细。
            var lines = mock(OrderLineDao.class);
            var line = new OrderLineEntity();
            line.setId(100L);
            line.setOrderId(99L);
            line.setPositionNo(3);
            line.setItemId(211L);
            line.setItemName("梭织布");
            line.setQuantity(BigDecimal.TEN);
            when(lines.selectList(any())).thenReturn(List.of(line));
            // 物料与供应商不通过采购单权限互相替代。
            var items = mock(MaterialItemDao.class);
            var item = new MaterialItemEntity();
            item.setId(211L);
            item.setName("梭织布");
            item.setCode("M01");
            item.setAccessoryFlag(false);
            when(items.selectList(any())).thenReturn(List.of(item));
            var parties = mock(PartnerSupplierAddressDao.class);
            when(parties.suppliers(false, false, Set.of(400L))).thenReturn(List.of(new SelectOptionVO(400L, "供方甲")));
            // 经公开分页入口验证原有字段和读取次数。
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            var service = new SupplyService(dao, parties, fields, null, new DataScopeOperations(resolver), resolver,
                    orders, lines, null, null, null, items, null, null, null);
            var query = new SupplyQueryDTO();
            query.setPageNum(1L);
            query.setPageSize(20L);
            var page = service.queryPage(SupplyKind.Receipt, query, null);
            assertEquals(3L, page.getTotal());
            for (var row : page.getList().subList(0, 2)) {
                assertEquals("PO-01 · 第3行 · 梭织布 × 10", row.get("purchaseIdLabel"));
                assertEquals("100", row.get("purchaseId"));
                assertEquals(Map.of("purchaseId", new Reference("fabricPurchase", "99"),
                        "materialId", new Reference("materialItem", "211"),
                        "party", new Reference("partnerSupplier", "400")), row.get("referenceKeys"));
                assertEquals("M01 · 梭织布", row.get("materialIdLabel"));
                assertEquals("供方甲", row.get("party"));
                assertEquals("人民币", row.get("currency"));
                assertEquals("米", row.get("unit"));
                assertEquals(7, row.get("version"));
            }
            // 同页不相符的关联不回显，也不能借用单头快照。
            for (var key : List.of("purchaseId", "purchaseIdLabel", "party", "currency", "unit", "materialId", "referenceKeys")) {
                assertFalse(page.getList().getLast().containsKey(key));
            }
            verify(orders).selectList(any());
            verify(lines).selectList(any());
            verify(items).selectList(any());
            verify(parties).suppliers(false, false, Set.of(400L));
            verify(resolver).resolve(DataScopeTypeEnum.FABRIC_PURCHASE);
            verify(resolver).resolve(DataScopeTypeEnum.MATERIAL_ITEM);
            verify(resolver, never()).read(DataScopeTypeEnum.FABRIC_PURCHASE);
            // 第二次打开撤销单位查看、更新单号，详情不应复用先前投影。
            when(fields.canView("fabricPurchaseLine", "unitName")).thenReturn(false);
            head.setOrderNo("PO-02");
            var detail = service.detail(SupplyKind.Receipt, 1L);
            assertEquals("PO-02 · 第3行 · 梭织布 × 10", detail.get("purchaseIdLabel"));
            assertEquals(page.getList().getFirst().get("referenceKeys"), detail.get("referenceKeys"));
            assertFalse(detail.containsKey("unit"));
            // 采购行移除后不再以单头或其他采购行补回，独立物料标签依然可见。
            when(lines.selectList(any())).thenReturn(List.of());
            var missing = service.detail(SupplyKind.Receipt, 1L);
            assertEquals("M01 · 梭织布", missing.get("materialIdLabel"));
            assertEquals(Map.of("materialId", new Reference("materialItem", "211")), missing.get("referenceKeys"));
            assertFalse(missing.containsKey("purchaseId"));
            assertFalse(missing.containsKey("party"));
            assertFalse(missing.containsKey("currency"));
            // 撤销采购基础字段后不应访问对应头行。
            when(fields.canView("fabricPurchaseLine", "itemName")).thenReturn(false);
            assertFalse(service.detail(SupplyKind.Receipt, 1L).containsKey("purchaseId"));
            verify(orders, times(3)).selectList(any());
            verify(lines, times(3)).selectList(any());
            verify(parties, times(2)).suppliers(false, false, Set.of(400L));
            verify(orders, never()).selectById(anyLong());
            verify(lines, never()).selectById(anyLong());
            // 来源单行可见也不能把未获授权的档案主键附给开放应用。
            RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
            var external = service.detail(SupplyKind.Receipt, 1L);
            assertEquals("211", external.get("materialId"));
            assertFalse(external.containsKey("referenceKeys"));
        } finally {
            // 避免测试身份污染相邻用例。
            RequestUtil.remove();
        }
    }

    /** 台账中只允许已授权的采购批次详情挂载入库来源，内部批次和列表都不提供标记。 */
    @Test
    void inventoryProjectsInboundExtensionsOnlyForAuthorizedPurchaseDetail() {
        RequestUtil.setRequestUser(mock(RequestUser.class));
        try {
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            var permissions = new UserPermission();
            permissions.setPermissionList(List.of("supply:inbound:inventory", "supply:inbound:query"));
            RequestUtil.setPermissionSource(() -> permissions);
            var service = spy(new SupplyService(mock(SupplyDao.class), null, mock(FieldAccess.class), null,
                    null, null, null, null, null, null, null, null, null, null, null));
            // 两笔采购只有一笔有原档范围，内部批次不进入原单核验。
            doReturn(List.of(1L)).when(service).inventoryReferenceIds(List.of(1L, 4L));
            var rows = List.of(claim(1, "Inbound", "POSTED", 1),
                    claim(2, SupplyRecord.PROCESSED_LOT, "POSTED", 1),
                    claim(3, SupplyRecord.STOCK_LOT, "POSTED", 1),
                    claim(4, "Inbound", "POSTED", 1));
            rows.forEach(row -> row.materialId = 10L);
            var materials = Map.of(10L, new MaterialItemEntity());
            List<Map<String,Object>> detail = ReflectionTestUtils.invokeMethod(service, "inventoryRows",
                    SupplyKind.Inbound, rows, materials, true);
            assertEquals(List.of(Map.of("id", "1", "canReadInboundExtensions", true),
                    Map.of("id", "2"), Map.of("id", "3"), Map.of("id", "4")), detail);
            List<Map<String,Object>> page = ReflectionTestUtils.invokeMethod(service, "inventoryRows",
                    SupplyKind.Inbound, rows, materials, false);
            assertEquals(List.of(Map.of("id", "1"), Map.of("id", "2"), Map.of("id", "3"), Map.of("id", "4")), page);
            // 相同业务权限下，开放入口和带有应用身份的代办调用不附加管理端标识，也不查来源。
            RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
            List<Map<String,Object>> external = ReflectionTestUtils.invokeMethod(service, "inventoryRows",
                    SupplyKind.Inbound, rows, materials, true);
            assertEquals(page, external);
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            RequestUtil.setOpenAccount(5L);
            List<Map<String,Object>> delegated = ReflectionTestUtils.invokeMethod(service, "inventoryRows",
                    SupplyKind.Inbound, rows, materials, true);
            assertEquals(page, delegated);
            RequestUtil.setOpenAccount(null);
            permissions.setPermissionList(List.of("supply:inbound:inventory"));
            List<Map<String,Object>> denied = ReflectionTestUtils.invokeMethod(service, "inventoryRows",
                    SupplyKind.Inbound, rows, materials, true);
            assertEquals(page, denied);
            verify(service, times(1)).inventoryReferenceIds(List.of(1L, 4L));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 台账查询的仓库范围与入库单范围相互独立，动态引用和筛选必须同时满足两者。 */
    @Test
    void inventoryAppliesInboundDepartmentBeforeReadingOrCountingExtensions() {
        var builder = new MapperBuilderAssistant(new MybatisConfiguration(), "inventoryScope");
        builder.setCurrentNamespace("inventoryScope");
        TableInfoHelper.initTableInfo(builder, SupplyRecord.class);
        TableInfoHelper.initTableInfo(builder, MaterialItemEntity.class);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        try {
            var permissions = new UserPermission();
            permissions.setPermissionList(List.of("supply:inbound:inventory", "supply:inbound:query",
                    "basic:warehouse:query", "material:item:query"));
            RequestUtil.setPermissionSource(() -> permissions);
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            var resolver = mock(DataScopeResolver.class);
            when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(
                    new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 3L, List.of(), null, List.of(13L)));
            when(resolver.resolve(DataScopeTypeEnum.SUPPLY_INBOUND)).thenReturn(
                    new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 3L, List.of(37L)));
            when(resolver.resolve(DataScopeTypeEnum.MATERIAL_ITEM)).thenReturn(
                    new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 3L, List.of()));
            // 保留实际授权包装器，持久层在受限部门不可见时返回空结果。
            var dao = mock(SupplyDao.class);
            var items = mock(MaterialItemDao.class);
            var material = new MaterialItemEntity();
            material.setId(17L);
            material.setAccessoryFlag(false);
            when(items.selectList(any())).thenReturn(List.of(material));
            var service = new SupplyService(dao, null, fields, null, new DataScopeOperations(resolver), resolver,
                    null, null, null, null, null, items, null, null, null);
            var design = mock(com.diluxue.diplus.boot.module.system.design.PageDesignService.class);
            ReflectionTestUtils.setField(service, "pageFields", design);
            when(dao.selectList(any())).thenAnswer(call -> {
                assertInventoryScope(call.getArgument(0), true);
                return List.of();
            });
            assertEquals(List.of(), service.inventoryReferenceIds(List.of(41L, 42L)));
            verifyNoInteractions(items);
            // 筛选必须在 SQL 分页前限权；清空筛选后依旧允许读取仓库里的其他库存。
            when(dao.selectPage(any(Page.class), any())).thenAnswer(call -> {
                assertInventoryScope(call.getArgument(1), true);
                return call.getArgument(0);
            }).thenAnswer(call -> {
                assertInventoryScope(call.getArgument(1), false);
                return call.getArgument(0);
            });
            String filter = "{\"note\":[\"visible\"]}";
            service.inventory(SupplyKind.Inbound, null, null, null, 1, 20, filter);
            service.inventory(SupplyKind.Inbound, null, null, null, 1, 20, "{}");
            verify(design).restrictProjection(any(), eq(PageModule.supplyInventory), eq(filter));
            verify(dao, times(2)).selectPage(any(Page.class), any());
            verify(resolver, times(2)).resolve(DataScopeTypeEnum.SUPPLY_INBOUND);
            // 仅余台账权时，连空主键的来源列读取也不得放行。
            permissions.setPermissionList(List.of("supply:inbound:inventory", "basic:warehouse:query", "material:item:query"));
            assertThrows(BusinessException.class, () -> service.inventoryReferenceIds(List.of()));
            assertThrows(BusinessException.class, () -> service.inventory(SupplyKind.Inbound, null, null, null, 1, 20, filter));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 同时验证字段和绑定值，防止以仓库或物料范围代替入库原单范围。 */
    private static void assertInventoryScope(
            com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SupplyRecord> query, boolean inbound) {
        String sql = query.getSqlSegment().toLowerCase(Locale.ROOT).replace("`", "");
        var values = query.getParamNameValuePairs().values();
        assertTrue(sql.contains("warehouse_id") && values.contains(13L), sql);
        assertTrue(values.contains("POSTED") && values.contains("Inbound"), sql);
        assertEquals(inbound, sql.contains("department_id") && values.contains(37L), sql);
        assertEquals(inbound, sql.contains("kind ="), sql);
    }

    /** 工作簿仅修改扩展字段，仍需拒绝已审单，草稿必须重新核对原采购行。 */
    @Test
    void purchaseExtensionsRejectApprovalAndRevokedOrderEvenWithVisibleParent() {
        var user = mock(RequestUser.class);
        RequestUtil.setRequestUser(user);
        try {
            // 保留五类单据全部操作权，仅撤销采购查询，不能因可见直接父单绕过间接来源。
            var kinds = List.of(SupplyKind.Receipt, SupplyKind.Quality, SupplyKind.Inbound, SupplyKind.Reject, SupplyKind.Return);
            var permission = new UserPermission();
            permission.setPermissionList(kinds.stream().flatMap(kind -> List.of("query", "update", "transfer")
                    .stream().map(action -> kind.permission + action)).toList());
            RequestUtil.setPermissionSource(() -> permission);
            for (var kind : kinds) {
                var dao = mock(SupplyDao.class);
                var fields = mock(FieldAccess.class);
                when(fields.canView(anyString(), anyString())).thenReturn(true);
                var resolver = mock(DataScopeResolver.class);
                when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
                var lines = mock(OrderLineDao.class);
                var line = new OrderLineEntity();
                line.setOrderId(99L);
                when(lines.selectById(100L)).thenReturn(line);
                when(dao.lockOrder(99L)).thenReturn(99L);
                var service = new SupplyService(dao, null, fields, null, mock(DataScopeOperations.class), resolver,
                        null, lines, null, null, null, null, null, null, null);
                var row = claim(1, kind.name(), "APPROVED", 1);
                row.warehouseId = 5L;
                when(dao.lock(row.id)).thenReturn(row.id);
                var current = new Page<SupplyRecord>(1, 1).setRecords(List.of(row));
                doReturn(current).when(dao).selectPage(any(), any());
                assertThrows(BusinessException.class, () -> service.verifyExtensionUpdate(kind, 1L));
                verifyNoInteractions(lines);
                // 主单改回草稿，直接来源仍有效，验证拒绝发生在实际采购行复核处。
                row.status = "DRAFT";
                if (kind != SupplyKind.Receipt) {
                    row.sourceId = 2L;
                    var parent = claim(2, kind.sources.getFirst(), kind == SupplyKind.Return ? "POSTED" : "APPROVED", 2);
                    parent.warehouseId = 5L;
                    when(dao.selectById(parent.id)).thenReturn(parent);
                    when(dao.lock(parent.id)).thenReturn(parent.id);
                    doReturn(current, new Page<SupplyRecord>(1, 1).setRecords(List.of(parent))).when(dao).selectPage(any(), any());
                }
                assertThrows(BusinessException.class, () -> service.verifyExtensionUpdate(kind, 1L));
                verify(dao, times(2)).lock(1L);
                verify(lines).selectById(100L);
                verify(dao).lockOrder(99L);
            }
        } finally {
            RequestUtil.remove();
        }
    }

    /** 可查入库不等于可转退货。没有可操作仓时不能先查出库存标签再在客户端过滤。 */
    @Test
    void purchaseReturnOptionsRequireTransferAndAnOperableWarehouse() {
        var builder = new MapperBuilderAssistant(new MybatisConfiguration(), "returnOptions");
        builder.setCurrentNamespace("returnOptions");
        TableInfoHelper.initTableInfo(builder, SupplyRecord.class);
        var user = mock(RequestUser.class);
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        try {
            var permissions = new UserPermission();
            permissions.setPermissionList(List.of("supply:return:query", "supply:inbound:query"));
            RequestUtil.setPermissionSource(() -> permissions);
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            var resolver = mock(DataScopeResolver.class);
            when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE))
                    .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 1L, List.of()));
            var dao = mock(SupplyDao.class);
            var service = new SupplyService(dao, null, fields, null, new DataScopeOperations(resolver), resolver,
                    null, null, null, null, null, null, null, null, null);
            assertThrows(BusinessException.class, () -> service.options(SupplyKind.Return, "sourceId", null, null));
            permissions.setPermissionList(List.of("supply:return:query", "supply:return:transfer", "supply:inbound:query"));
            assertTrue(service.options(SupplyKind.Return, "sourceId", null, null).isEmpty());
            verify(resolver).resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
            verifyNoInteractions(dao);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 手工退货和不良退货换源必须同时有数量编辑和旧来源权限，无关备注编辑不新增查询。 */
    @Test
    void returnChangeCannotMoveHiddenQuantityFromAnUnreadableBatch() {
        for (var kind : List.of(SupplyKind.Return, SupplyKind.Reject)) {
            var fields = mock(FieldAccess.class);
            var service = new SupplyService(null, null, fields, null, null, null, null, null, null, null, null, null, null, null, null);
            var original = claim(3, kind.name(), "DRAFT", 4);
            var draft = claim(3, kind.name(), "DRAFT", 4);
            original.sourceId = draft.sourceId = 11L;
            draft.materialBarcode = "00063";
            service.requireReturnChange(kind, original, draft);
            verifyNoInteractions(fields);
            draft.sourceId = 12L;
            doThrow(new IllegalStateException("无数量编辑权")).doNothing().when(fields).requireEdit(kind.resource, "quantity");
            assertThrows(IllegalStateException.class, () -> service.requireReturnChange(kind, original, draft));
            assertThrows(BusinessException.class, () -> service.requireReturnChange(kind, original, draft));
            verify(fields).canView(kind.resource, "sourceId");
            assertEquals("00063", draft.materialBarcode);
            original.autoReturnOf = 7L;
            assertThrows(BusinessException.class, () -> service.requireReturnChange(kind, original, draft));
        }
    }

    /** 两条历史来源均复核原始单、采购行和仓。仅在旧源可释放时清除只读条码。 */
    @Test
    void returnHistoryLocksOriginalRowAndChecksOriginalPurchaseBeforeRebinding() {
        var builder = new MapperBuilderAssistant(new MybatisConfiguration(), "returnHistory");
        builder.setCurrentNamespace("returnHistory");
        for (var type : List.of(SupplyRecord.class, OrderLineEntity.class, TradeOrderEntity.class)) {
            TableInfoHelper.initTableInfo(builder, type);
        }
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        try {
            for (var kind : List.of(SupplyKind.Return, SupplyKind.Reject)) {
                var resolver = mock(DataScopeResolver.class);
                when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
                var fields = mock(FieldAccess.class);
                when(fields.canView(anyString(), anyString())).thenReturn(true);
                var dao = mock(SupplyDao.class);
                var orders = mock(TradeOrderDao.class);
                var lines = mock(OrderLineDao.class);
                var service = new SupplyService(dao, null, fields, null, new DataScopeOperations(resolver), resolver,
                        orders, lines, null, null, null, null, null, null, null);
                var original = claim(3, kind.name(), "DRAFT", 4);
                var draft = claim(3, kind.name(), "DRAFT", 4);
                var source = claim(11, kind.sources.getFirst(), kind == SupplyKind.Return ? "POSTED" : "APPROVED", 9);
                source.warehouseId = original.warehouseId = 24L;
                source.purchaseOrderId = original.purchaseOrderId = 96L;
                source.materialId = original.materialId = 72L;
                original.sourceId = original.lotId = source.id;
                draft.sourceId = 12L;
                draft.materialBarcode = "00063";
                when(dao.selectById(source.id)).thenReturn(source);
                when(dao.lock(source.id)).thenReturn(source.id);
                doReturn(new Page<SupplyRecord>(1, 1, false).setRecords(List.of(source))).when(dao).selectPage(any(), any());
                var order = new TradeOrderEntity();
                order.setId(96L);
                order.setKind((kind == SupplyKind.Return ? OrderKind.FABRIC_PURCHASE : OrderKind.ACCESSORY_PURCHASE).name());
                when(orders.selectById(order.getId())).thenReturn(order);
                when(orders.selectOne(any())).thenReturn(order);
                when(lines.selectOne(any())).thenReturn(new OrderLineEntity()).thenReturn(null);
                service.requireReturnChange(kind, original, draft);
                assertNull(draft.materialBarcode);
                verify(dao).lock(11L);
                assertThrows(BusinessException.class, () -> service.requireReturnHistory(kind, original));
                source.warehouseId = 25L;
                assertThrows(BusinessException.class, () -> service.requireReturnHistory(kind, original));
                verify(lines, times(2)).selectOne(any());
            }
        } finally {
            RequestUtil.remove();
        }
    }

    /** 正反两种建单顺序共用额度，忽略本单及已作废、已冲销、其他业务的行。 */
    @Test
    void returnsAndSettlementsShareTheSameInboundLimitInEitherOrder() {
        var lot = claim(1, "Inbound", "POSTED", 10);
        var approved = claim(2, "Return", "APPROVED", 2);
        var paid = claim(3, "Settlement", "POSTED", 4);
        var pending = claim(4, "Settlement", "DRAFT", 1);
        var claims = List.of(approved, paid, pending, claim(5, "Return", "VOID", 10),
                claim(6, "Settlement", "REVERSED", 10), claim(7, "Issue", "DRAFT", 2));
        for (var kind : List.of(SupplyKind.Return, SupplyKind.Settlement)) {
            var draft = claim(8, kind.name(), "DRAFT", 3);
            SupplyService.checkReturnAndSettlement(kind, draft, lot, claims);
            draft.quantity = new BigDecimal("3.0000000001");
            assertThrows(BusinessException.class, () -> SupplyService.checkReturnAndSettlement(kind, draft, lot, claims));
        }
        approved.quantity = BigDecimal.valueOf(5);
        SupplyService.checkReturnAndSettlement(SupplyKind.Return, approved, lot, claims);
        pending.quantity = BigDecimal.TWO;
        assertThrows(BusinessException.class,
                () -> SupplyService.checkReturnAndSettlement(SupplyKind.Settlement, pending, lot, claims));
        var accepted = claim(9, "Accept", "APPROVED", 10);
        accepted.rejected = BigDecimal.TWO;
        assertThrows(BusinessException.class,
                () -> SupplyService.checkReturnAndSettlement(SupplyKind.Settlement, claim(10, "Settlement", "DRAFT", 9), accepted, List.of()));
    }

    /** 旧退料未关联制单，换到另一领料时仍须可改数量并可见原来源。 */
    @Test
    void historicalRefundRequiresQuantityAndPreviousSourceWhenReassigned() {
        var fields = mock(FieldAccess.class);
        var service = new SupplyService(null,null,fields,null,null,null,null,null,null,null,null,null,null,null,null);
        var original = claim(3, "Refund", "DRAFT", 4);
        var draft = claim(3, "Refund", "DRAFT", 4);
        original.sourceId = draft.sourceId = 11L;
        service.requireMaterialChange(SupplyKind.Refund, original, draft);
        verifyNoInteractions(fields);
        draft.sourceId = 12L;
        doThrow(new IllegalStateException("无数量编辑权")).doNothing().when(fields).requireEdit("supplyRefund", "quantity");
        assertThrows(IllegalStateException.class, () -> service.requireMaterialChange(SupplyKind.Refund, original, draft));
        assertThrows(BusinessException.class, () -> service.requireMaterialChange(SupplyKind.Refund, original, draft));
        verify(fields).canView("supplyRefund", "sourceId");
    }

    /** 同一生产行曾拆单，只有同配码行计入制单限额，历史排产仍计入订单限额。 */
    @Test
    void productionAndMpsCapsAreCheckedWithoutDoubleCounting() {
        // 历史排产 2 件、第一份制单 3 件、第二份制单 4 件。
        var previous = claim(1, "Schedule", "APPROVED", 2);
        var issued = claim(2, "Schedule", "DRAFT", 3);
        issued.mpsLineId = 41L;
        var other = claim(3, "Schedule", "APPROVED", 4);
        other.mpsLineId = 42L;
        var rows = List.of(previous, issued, other);
        // 本次排 1 件，生产总量 10 件、第一份制单 4 件，两个额度均刚好用尽。
        var draft = claim(4, "Schedule", "DRAFT", 1);
        draft.mpsLineId = 41L;
        var line = new OrderLineEntity();
        line.setQuantity(BigDecimal.TEN);
        var batch = new MpsLine();
        batch.id = draft.mpsLineId;
        batch.quantity = BigDecimal.valueOf(4);
        assertDoesNotThrow(() -> SupplyService.checkExecutionQuota(draft, rows, line, batch, false));
        batch.quantity = BigDecimal.valueOf(3);
        assertThrows(BusinessException.class, () -> SupplyService.checkExecutionQuota(draft, rows, line, batch, false));
        batch.quantity = BigDecimal.TEN;
        line.setQuantity(BigDecimal.valueOf(9));
        assertThrows(BusinessException.class, () -> SupplyService.checkExecutionQuota(draft, rows, line, batch, false));
        line.setQuantity(BigDecimal.TEN);
        assertThrows(BusinessException.class, () -> SupplyService.checkExecutionQuota(draft, rows, line, null, false));
        draft.mpsLineId = null;
        assertDoesNotThrow(() -> SupplyService.checkExecutionQuota(draft, rows, line, null, false));
    }

    /** 10 套各含 1 件上衣、2 条裤子，两种执行均可排满各自配码，不可重复排整套。 */
    @Test
    void splitExecutionKeepsChildQuantitiesSeparateAndRejectsWholeSets() {
        var line = new OrderLineEntity();
        line.setItemId(100L);
        line.setQuantity(BigDecimal.TEN);
        var trousers = new MpsLine();
        trousers.id = 42L;
        trousers.itemId = 102L;
        trousers.setItemId = line.getItemId();
        trousers.piecesPerSet = 2;
        trousers.quantity = BigDecimal.valueOf(20);
        for (var kind : List.of("Schedule", "Outsource")) {
            // 另一子款已排满，本配码草稿占用 13，尚可排 7 件。
            var other = claim(1, kind, "APPROVED", 10);
            other.mpsLineId = 41L;
            var previous = claim(2, kind, "DRAFT", 13);
            previous.mpsLineId = trousers.id;
            var rows = List.of(previous, other);
            var draft = claim(3, kind, "DRAFT", 7);
            draft.mpsLineId = trousers.id;
            assertDoesNotThrow(() -> SupplyService.checkExecutionQuota(draft, rows, line, trousers, true));
            draft.quantity = BigDecimal.valueOf(8);
            assertThrows(BusinessException.class, () -> SupplyService.checkExecutionQuota(draft, rows, line, trousers, true));
            draft.quantity = BigDecimal.ONE;
            // 制单状态变化、错误套装、混入整套历史占用以及直接清除制单均应拒绝。
            assertThrows(BusinessException.class, () -> SupplyService.checkExecutionQuota(draft, List.of(), line, trousers, false));
            line.setItemId(200L);
            assertThrows(BusinessException.class, () -> SupplyService.checkExecutionQuota(draft, rows, line, trousers, true));
            line.setItemId(trousers.setItemId);
            other.mpsLineId = null;
            assertThrows(BusinessException.class, () -> SupplyService.checkExecutionQuota(draft, rows, line, trousers, true));
            draft.mpsLineId = null;
            assertThrows(BusinessException.class, () -> SupplyService.checkExecutionQuota(draft, List.of(), line, null, true));
        }
    }

    /** 报工与验收不可伪造制单，来源换为历史单时也不能沿用原制单。 */
    @Test
    void reportingInheritsOnlyTheSelectedAllocation() {
        // 仅测试已授权来源继承逻辑，制单服务负责锁和范围校验。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var service = new SupplyService(null,null,fields,null,null,null,null,null,null,null,null,null,null,null,null);
        var mps = mock(MpsService.class);
        ReflectionTestUtils.setField(service, "mps", mps);
        for (var kind : List.of(SupplyKind.Progress, SupplyKind.Accept)) {
            // 继承字段不进入写入白名单。
            assertFalse(kind.inputs.contains("mpsLineId"));
            var parent = claim(2, kind.sources.getFirst(), "APPROVED", 2);
            parent.purchaseId = null;
            parent.productionId = 12L;
            parent.mpsLineId = 56L;
            var draft = claim(3, kind.name(), "DRAFT", 2);
            ReflectionTestUtils.invokeMethod(service, "inherit", kind, draft, parent);
            assertEquals(56L, draft.mpsLineId);
            assertEquals(12L, draft.productionId);
            // 原值或制单号任何一个因无权被裁剪都要拒绝外发。
            for (String path : List.of("mpsLineId", "mpsLineIdLabel")) {
                assertThrows(BusinessException.class, () -> SupplyService.verifySnapshot(draft, Map.of(), Set.of(path)));
            }
            parent.mpsLineId = null;
            ReflectionTestUtils.invokeMethod(service, "inherit", kind, draft, parent);
            assertNull(draft.mpsLineId);
        }
        verify(mps, times(2)).executionLine(56L, 12L, true);
    }

    /** 试算与冲销共享制单排他锁，历史无制单记录保持原有撤销路径。 */
    @Test
    void reportingAndAcceptanceReleaseLockTheSameMpsAsCostConfirmation() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 分别模拟报工和外发验收的已审上游，源单及制单权限完整。
            for (var kind : List.of(SupplyKind.Progress, SupplyKind.Accept)) {
                var dao = mock(SupplyDao.class);
                var fields = mock(FieldAccess.class);
                when(fields.canView(anyString(), anyString())).thenReturn(true);
                var resolver = mock(DataScopeResolver.class);
                when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                        .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
                var service = new SupplyService(dao,null,fields,null,mock(DataScopeOperations.class),resolver,
                        null,null,null,null,null,null,null,null,null);
                var mps = mock(MpsService.class);
                ReflectionTestUtils.setField(service, "mps", mps);
                var parent = claim(2, kind.sources.getFirst(), "APPROVED", 2);
                parent.mpsLineId = 56L;
                when(dao.selectById(2L)).thenReturn(parent);
                var page = new Page<SupplyRecord>(1, 1);
                page.setRecords(List.of(parent));
                doReturn(page).when(dao).selectPage(any(), any());
                var row = claim(3, kind.name(), "APPROVED", 1);
                row.sourceId = 2L;
                row.orderId = 12L;
                service.lockExecutionRelease(kind, row);
                verifyNoInteractions(mps);
                // 制单行 56 归属制单 8，锁必须使用单头键且按原生产单复核。
                row.mpsLineId = 56L;
                var doc = new MpsOrder();
                doc.productionId = 12L;
                when(mps.historyLines(Set.of(56L))).thenReturn(Map.of(56L,
                        new MpsService.Source(8L, "MPS", 12L, List.of())));
                when(mps.get(8L, true)).thenReturn(doc);
                service.lockExecutionRelease(kind, row);
                var calls = inOrder(mps, dao);
                calls.verify(mps).historyLines(Set.of(56L));
                calls.verify(dao).selectById(2L);
                calls.verify(mps).get(8L, true);
                // 锁内重新读取时，原生产单不匹配必须拒绝释放。
                doc.productionId = 13L;
                assertThrows(BusinessException.class, () -> service.lockExecutionRelease(kind, row));
            }
        } finally {
            RequestUtil.remove();
        }
    }

    /** 生产单来源按真实行键和已授权单头取值，候选、排产下钻和制单不得串键。 */
    @Test
    void productionReferencesKeepLineIdsAndVerifyHeaderOwnership() {
        // 单测初始化真实的明细、款号和单头映射，后续只使用模拟 DAO。
        var builder = new MapperBuilderAssistant(new MybatisConfiguration(), "productionReference");
        builder.setCurrentNamespace("productionReference");
        for (var type : List.of(SupplyRecord.class, ProductItemEntity.class, OrderLineEntity.class, TradeOrderEntity.class)) {
            TableInfoHelper.initTableInfo(builder, type);
        }
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        try {
            // 可见生产明细 52、生产单 9007199254740993、制单行 56、制单 8 均有各自的归属。
            var header = new TradeOrderEntity();
            header.setId(9007199254740993L);
            header.setOrderNo("PO-01");
            header.setKind(OrderKind.PRODUCTION_ORDER.name());
            var line = new OrderLineEntity();
            line.setId(52L);
            line.setOrderId(header.getId());
            line.setPositionNo(1);
            line.setQuantity(BigDecimal.TEN);
            line.setItemId(3L);
            line.setItemName("样衣");
            var style = new ProductItemEntity();
            style.setId(3L);
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            var resolver = mock(DataScopeResolver.class);
            var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of());
            when(resolver.resolve(any())).thenReturn(all);
            when(resolver.read(any())).thenReturn(all);
            var dao = mock(SupplyDao.class);
            var lines = mock(OrderLineDao.class);
            when(lines.selectList(any())).thenReturn(List.of(line));
            var orders = mock(TradeOrderDao.class);
            doReturn(new Page<TradeOrderEntity>(1, 1).setRecords(List.of(header))).when(orders).selectPage(any(), any());
            when(orders.selectList(any())).thenReturn(List.of(header));
            var styles = mock(ProductItemDao.class);
            // 正向写入只锁实际款号，查询和回显维持只读。两条配码共用同一个款号查询。
            when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM))
                    .thenReturn(all.withProductStage(ResolvedDataScope.ProductStage.FORMAL));
            var styleQueries = new ArrayList<String>();
            when(styles.selectList(any())).thenAnswer(call -> {
                Wrapper<ProductItemEntity> query = call.getArgument(0);
                styleQueries.add(query.getSqlSegment());
                return List.of(style);
            });
            var service = new SupplyService(dao, null, fields, null, new DataScopeOperations(resolver), resolver, orders,
                    lines, null, styles, null, null, null, null, null);
            // 缺少款号键不能读到其他款号，重复款号在同批用同一次授权查询。
            ReflectionTestUtils.invokeMethod(service, "productionStyles", List.of(new OrderLineEntity()), true);
            assertTrue(styleQueries.isEmpty());
            ReflectionTestUtils.invokeMethod(service, "productionStyles", List.of(line, line), true);
            assertEquals(1, styleQueries.size());
            assertTrue(styleQueries.getFirst().contains("design_flag") && styleQueries.getFirst().contains("FOR SHARE"));
            // 候选仍选择明细键，不再为拼接每个单号单独读主单。
            var option = service.options(SupplyKind.Outsource, "productionId", null, null).getFirst();
            assertTrue(styleQueries.getLast().contains("design_flag"));
            assertFalse(styleQueries.getLast().contains("FOR SHARE"));
            assertEquals("52", option.value());
            assertEquals(Map.of("productionId", new Reference("productionOrder", "9007199254740993")), option.referenceKeys());
            verify(orders, never()).selectById(anyLong());
            // 同页两条排产指向同一明细，第二条历史单头不匹配。
            var rows = List.of(claim(1, "Schedule", "DRAFT", 1), claim(2, "Schedule", "DRAFT", 2));
            for (var row : rows) {
                row.productionId = line.getId();
                row.orderId = row.id == 1L ? header.getId() : 999L;
                row.mpsLineId = 56L;
            }
            doReturn(new Page<SupplyRecord>(1, 2000).setTotal(2).setRecords(rows)).when(dao).selectPage(any(), any());
            var day = LocalDate.of(2026, 12, 30);
            var plans = service.visiblePlans(new ScheduleDTO.Calendar(1L, 2L, day, day));
            assertEquals(option.referenceKeys(), plans.getFirst().referenceKeys());
            assertNull(plans.getLast().referenceKeys());
            // 制单按原生产单核对，不能只因明细键相同而暴露另一张单头。
            var mps = mock(MpsService.class);
            ReflectionTestUtils.setField(service, "mps", mps);
            when(mps.historyLines(Set.of(56L))).thenReturn(Map.of(56L,
                    new MpsService.Source(8L, "MPS-8", header.getId(), List.of())));
            var output = rows.stream().map(row -> new java.util.LinkedHashMap<String, Object>()).toList();
            ReflectionTestUtils.invokeMethod(service, "bindExecutions", SupplyKind.Schedule, rows, output);
            assertEquals("56", output.getFirst().get("mpsLineId"));
            assertEquals(Map.of("mpsLineId", new Reference("mpsOrder", "8")), output.getFirst().get("referenceKeys"));
            assertTrue(output.getLast().isEmpty());
            // 无权查询生产单号时原有候选及映射一起消失。
            when(fields.canView("productionOrder", "orderNo")).thenReturn(false);
            assertTrue(service.options(SupplyKind.Outsource, "productionId", null, null).isEmpty());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 内部库存批次有自己的显示键，但不能当作采购入库单读取动态字段。 */
    @Test
    void internalLotKeepsLabelWithoutGeneratingInboundReference() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var items = mock(MaterialItemDao.class);
        var service = spy(new SupplyService(null, null, fields, null, null, null, null, null, null, null,
                null, items, null, null, null));
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        try {
            for (var kind : List.of(SupplyRecord.STOCK_LOT, SupplyRecord.PROCESSED_LOT)) {
                var source = claim(19, kind, "POSTED", 5);
                source.batch = "B-1";
                source.materialId = 9L;
                doReturn(true).when(service).canUseLot(source, null, false);
                var out = new java.util.LinkedHashMap<String, Object>();
                ReflectionTestUtils.invokeMethod(service, "bindInternalLot", out, SupplyKind.Issue, source);
                assertEquals("19", out.get("sourceId"));
                assertEquals("B-1", out.get("sourceIdLabel"));
                assertFalse(out.containsKey("referenceKeys"));
            }
        } finally {
            RequestUtil.remove();
        }
    }

    /** 报工的来源字段被撤销后禁止继承，避免仅授予报工修改权就能关联制单。 */
    @Test
    void reportingRequiresOriginalMpsFieldAccess() {
        // 只撤销直接来源上的制单权限。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("supplySchedule", "mpsLineId")).thenReturn(false);
        var service = new SupplyService(null,null,fields,null,null,null,null,null,null,null,null,null,null,null,null);
        var parent = claim(1, "Schedule", "APPROVED", 2);
        parent.purchaseId = null;
        parent.mpsLineId = 56L;
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "inherit",
                SupplyKind.Progress, new SupplyRecord(), parent));
    }

    /** 只计算同制单、同用料、同配码行 -> 编辑不双扣 -> 跨制单换行不借用旧占额。 */
    @Test
    void materialOrderCapsRespectNoticeAndDirectClaims() {
        var order = new MpsService.Source(
                17L, "MO", 1L, List.of(
                        new MpsService.Bom(2L, 3L, BigDecimal.TEN),
                        new MpsService.Bom(2L, 4L, BigDecimal.TEN),
                        new MpsService.Bom(5L, 3L, BigDecimal.TEN)));
        var limit = SupplyService.materialLimit(order, 2L, 3L);
        assertEquals(BigDecimal.TEN, limit);
        assertEquals(BigDecimal.ZERO, SupplyService.materialLimit(order, 2L, 99L));
        var row = new SupplyRecord();
        row.orderId = 1L;
        row.mpsId = 17L;
        row.bomId = 2L;
        row.styleLineId = 3L;
        row.status = "DRAFT";
        row.quantity = new BigDecimal("4");
        // 其他通知已占六米，四米领用刚好不超量。
        assertTrue(SupplyService.materialFits(row, null, limit, new BigDecimal("6")));
        assertFalse(SupplyService.materialFits(row, null, limit, new BigDecimal("6.0000000001")));
        var before = new SupplyRecord();
        org.springframework.beans.BeanUtils.copyProperties(row, before);
        assertTrue(SupplyService.materialFits(row, before, limit, BigDecimal.TEN));
        row.mpsId = 18L;
        assertTrue(SupplyService.changesAllocation(before, row));
        assertFalse(SupplyService.materialFits(row, before, limit, BigDecimal.TEN));
        row.mpsId = 17L;
        row.styleLineId = 4L;
        assertFalse(SupplyService.materialFits(row, before, limit, BigDecimal.TEN));
        assertFalse(SupplyService.materialFits(row, before, BigDecimal.ZERO, BigDecimal.ZERO));
    }

    /** 退料制单只读 -> 映射到无权的制单键或显示值均拒发。 */
    @Test
    void inheritedMaterialOrderIsNotWritableOrVisibleWithoutPermission() {
        assertFalse(SupplyKind.Refund.inputs.contains("mpsId"));
        for (var kind : List.of(SupplyKind.Issue, SupplyKind.Extra)) {
            assertTrue(kind.inputs.contains("mpsId"));
            assertFalse(kind.required.contains("mpsId"));
        }
        var row = new SupplyRecord();
        row.mpsId = 71L;
        for (var key : List.of("mpsId", "mpsIdLabel")) {
            assertThrows(BusinessException.class, () -> SupplyService.verifySnapshot(row, Map.of(), Set.of(key)));
        }
        assertDoesNotThrow(() -> SupplyService.verifySnapshot(row, Map.of("mpsId", "71"), Set.of("mpsId")));
    }

    /** 配库转领料 -> 仅编辑非来源字段或保留等值小数 -> 更换批次、抵扣、需求或调整数量必须拦截。 */
    @Test
    void noticeTransferredIssueKeepsItsOriginalClaim() {
        // 配库已承接十米需求。
        var original = new SupplyRecord();
        original.quantity = BigDecimal.TEN;
        original.sourceId = 601L;
        // 补填备注不改变批次和数量。
        var edited = new SupplyRecord();
        edited.sourceId = original.sourceId;
        edited.quantity = new BigDecimal("10.0000");
        edited.remark = "已核验";
        // 数值相同，允许按权限保存。
        assertFalse(SupplyService.changesAllocation(original, edited));
        // 任何增减都破坏通知与下游对应关系。
        for (var value : List.of("9.99999999", "10.00000001")) {
            edited.quantity = new BigDecimal(value);
            // 最小精度也要核验。
            assertTrue(SupplyService.changesAllocation(original, edited));
        }
        edited.quantity = BigDecimal.TEN;
        edited.reservationId = 80L;
        // 防止把配库转成抵扣单领用。
        assertTrue(SupplyService.changesAllocation(original, edited));
        edited.reservationId = null;
        edited.styleLineId = 81L;
        // 不能移到同订单下其他尺码。
        assertTrue(SupplyService.changesAllocation(original, edited));
        edited.styleLineId = null;
        edited.sourceId = 602L;
        // 不能改领其他批次。
        assertTrue(SupplyService.changesAllocation(original, edited));
    }

    /** 仅有目标转单和计划查看权 -> 拒绝三种来源候选及新建绕过 -> 原有释放路径保留。 */
    @Test
    void demandNeedsIndependentPlanTransferBeforeSaving() {
        // 令字段均可见，单独验证计划转单权限，不能走到查询或锁定数据的阶段。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var service = new SupplyService(null,null,fields,null,null,null,null,null,null,null,null,null,null,null,null);
        // 普通用户没有计划转单。
        var permissions = new UserPermission();
        RequestUtil.setRequestUser(mock(RequestUser.class));
        try {
            for (var kind : List.of(SupplyKind.Issue, SupplyKind.Transit, SupplyKind.Hold)) {
                // 目标操作权和计划查询权不能替代来源转单权限。
                permissions.setPermissionList(List.of(kind.permission + "query", kind.permission + "transfer",
                        "order:materialplan:query"));
                RequestUtil.setPermissionSource(() -> permissions);
                assertThrows(BusinessException.class, () -> service.options(kind, "demand", null, null));
                assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service,
                        "plan", kind, new SupplyRecord(), true));
                // 释放不依赖转单候选，也不能因来源调整关闭作废或冲销。
                assertEquals("VOID", SupplyService.next(kind, "DRAFT", "void"));
                assertEquals("REVERSED", SupplyService.next(kind, "APPROVED", "reverse"));
            }
        } finally {
            // 避免身份影响其他用例。
            RequestUtil.remove();
        }
    }

    /** 新建、增量、减量、来源变更 -> 验证计划权限触发边界 -> 验证调整待批锁定。 */
    @Test
    void demandTransferChecksChangesAndAdjustmentStatus() {
        // 同一来源的占用已在保存时登记。
        var previous = new SupplyRecord();
        previous.quantity = BigDecimal.TEN;
        var next = new SupplyRecord();
        next.quantity = BigDecimal.ONE;
        assertTrue(SupplyService.createsPlanClaim(null, next));
        assertFalse(SupplyService.createsPlanClaim(previous, next));
        // 即使差值很小，新增占用仍需来源转单授权。
        next.quantity = new BigDecimal("10.0000000001");
        assertTrue(SupplyService.createsPlanClaim(previous, next));
        next.quantity = previous.quantity;
        assertFalse(SupplyService.createsPlanClaim(previous, next));
        next.sourceId = 3L;
        assertTrue(SupplyService.createsPlanClaim(previous, next));
        next.sourceId = null;
        next.styleLineId = 4L;
        assertTrue(SupplyService.createsPlanClaim(previous, next));
        // 历史空状态允许选择；调整中和来源消失不可用。
        var order = new TradeOrderEntity();
        assertTrue(SupplyService.planReady(order));
        order.setAdjustmentStatus("PENDING");
        assertFalse(SupplyService.planReady(order));
        order.setAdjustmentStatus("ACCEPTED");
        assertTrue(SupplyService.planReady(order));
        assertFalse(SupplyService.planReady(null));
    }
    /** 执行流程：已审凭证科目停用再启用 -> 拒绝删除、冲销或作废已被财务单据选用的科目。 */
    @Test
    void approvedSubjectsCanBeDisabledWithoutRemovingHistory() {
        // 财务明细只允许引用已审科目，停用后历史仍需回显。
        assertEquals("DISABLED", SupplyService.next(SupplyKind.Subject, "APPROVED", "disable"));
        assertEquals("APPROVED", SupplyService.next(SupplyKind.Subject, "DISABLED", "enable"));
        // 两种历史状态均不能通过业务动作移除。
        for (var status : List.of("APPROVED", "DISABLED")) {
            // 不得套用普通单据回退状态。
            for (var action : List.of("delete", "reverse", "void")) {
                // 非法动作必须在写入前失败。
                assertThrows(BusinessException.class, () -> SupplyService.next(SupplyKind.Subject, status, action));
            }
        }
    }

    /** 同一模板核验空关联、可见关联和被裁剪的关联 -> 只拒绝被裁剪的已映射字段。 */
    @Test
    void snapshotRejectsRedactedSourcesButAllowsActualNullAndUnmappedFields() {
        // 未填写的预留单允许以空值发送，收货来源必须可见。
        var row = new SupplyRecord();
        row.sourceId = 42L;
        row.price = BigDecimal.ZERO;
        // 价格为零仍是实际值，不可按空值放行。
        var paths = Set.of("sourceId", "reservationId", "extensions.ext_batch");
        assertDoesNotThrow(() -> SupplyService.verifySnapshot(row, Map.of("sourceId", "42"), paths));
        assertThrows(BusinessException.class, () -> SupplyService.verifySnapshot(row, Map.of(), paths));
        assertThrows(BusinessException.class, () -> SupplyService.verifySnapshot(row, Map.of(), Set.of("price")));
        assertDoesNotThrow(() -> SupplyService.verifySnapshot(row, Map.of(), Set.of("remark")));
    }

    /** 选中 BOM -> 验证多物料授权不一致及全部被裁剪 -> 拒发任一缺失的已映射列。 */
    @Test
    void snapshotRejectsMissingRevisionAndPartialMaterialColumns() {
        // 原 BOM 保有已落库的材料行。
        var row = new SupplyRecord();
        // 面辅料权限独立，第二行的规格不可见。
        Map<String,Object> partial = Map.of("revision", List.of(
                Map.of("materialId", "1", "specName", ""), Map.of("materialId", "2")));
        assertDoesNotThrow(() -> SupplyService.verifySnapshot(row, partial, Set.of("revision", "revision.materialId")));
        assertThrows(BusinessException.class, () -> SupplyService.verifySnapshot(row, partial, Set.of("revision.specName")));
        assertThrows(BusinessException.class, () -> SupplyService.verifySnapshot(row, Map.of("revision", List.of()), Set.of("revision")));
    }

    @Test
    void everyDocumentHasARegisteredNumberAndResolvableSources() {
        for (var k: SupplyKind.values()) {
            assertNotNull(BizOrderTypeEnum.valueOf("SUPPLY_"+k.name().toUpperCase(Locale.ROOT)));
            for (var source:k.sources) assertNotEquals(k,SupplyKind.valueOf(source));
            assertTrue(k.inputs.containsAll(k.required));
            assertFalse(k.inputs.contains("status"));
            assertFalse(k.inputs.contains("number"));
            assertEquals("APPROVED",SupplyService.next(k,"DRAFT","approve"));
            assertThrows(BusinessException.class,()->SupplyService.next(k,"DRAFT","post"));
            if (k.posting) {
                assertEquals("POSTED",SupplyService.next(k,"APPROVED","post"));
                assertEquals("REVERSED",SupplyService.next(k,"POSTED","reverse"));
                for (var action:List.of("unapprove","post","delete","approve")) {
                    assertThrows(BusinessException.class,()->SupplyService.next(k,"REVERSED",action));
                }
                assertThrows(BusinessException.class,()->SupplyService.next(k,"POSTED","post"));
            } else assertThrows(BusinessException.class,()->SupplyService.next(k,"APPROVED","post"));
        }
    }
    /** 仓库范围只按授权主键判断，旧仓库、库位与授权不能再作为普通单据读写。 */
    @Test
    void warehouseScopesAndRoutes() {
        // 只授权 2 号仓时，不包含其他业务仓或空主键。
        var limited=new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES,1L,List.of(),null,List.of(2L));
        assertTrue(SupplyService.includes(limited,2L));
        assertFalse(SupplyService.includes(limited,3L));
        assertFalse(SupplyService.includes(new ResolvedDataScope(ResolvedDataScope.Kind.ALL,1L,List.of()),null));
        assertFalse(SupplyService.includes(new ResolvedDataScope(ResolvedDataScope.Kind.NONE,1L,List.of()),2L));
        // 控制器使用枚举绑定入口，三项旧路径均不能再发起写入。
        for (var kind:List.of("Warehouse","Bin","Grant")) {
            assertThrows(IllegalArgumentException.class,()->SupplyKind.valueOf(kind));
        }
    }

    /** 收货候选只从有操作权的业务仓生成，缺少来源字段权时整个候选接口拒绝。 */
    @Test
    void receiptUsesEnabledBasicWarehouseOnly() {
        // 让功能权限通过，单独考察来源字段权限和查询时传入的可操作仓库范围。
        var user=mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 根、正常仓和停用仓同时位于查询结果中。
            var root=new BasicWarehouseEntity();
            root.setId(1L);
            root.setEnabled(true);
            var open=new BasicWarehouseEntity();
            open.setId(2L);
            open.setParentId(1L);
            open.setCode("CK01");
            open.setName("东区面料仓");
            open.setEnabled(true);
            open.setType(2);
            var finished=new BasicWarehouseEntity();
            finished.setId(4L);
            finished.setParentId(1L);
            finished.setEnabled(true);
            finished.setType(1);
            var disabled=new BasicWarehouseEntity();
            disabled.setId(3L);
            disabled.setParentId(1L);
            disabled.setEnabled(false);
            disabled.setType(2);
            // 只模拟可操作范围，不提供查询范围作为替代。
            var scope=new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES,1L,List.of(),null,List.of(1L,2L,3L,4L));
            var resolver=mock(DataScopeResolver.class);
            when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE)).thenReturn(scope);
            var dao=mock(BasicWarehouseDao.class);
            when(dao.selectTree(scope,null,null)).thenReturn(List.of(root,open,disabled,finished));
            var fields=mock(FieldAccess.class);
            when(fields.canView(anyString(),anyString())).thenReturn(true);
            var service=new SupplyService(null,null,fields,null,null,resolver,null,null,null,null,null,null,dao,null,null);
            // 返回值是基础档案主键，标签来自仓库编码和名称。
            assertEquals(List.of(new SupplyService.Option("2","CK01 · 东区面料仓")),
                    service.options(SupplyKind.Receipt,"warehouseId",null,null));
            // 关闭仓库名称权限时，不允许通过供货候选越权检索。
            when(fields.canView("basicWarehouse","name")).thenReturn(false);
            assertThrows(BusinessException.class,()->service.options(SupplyKind.Receipt,"warehouseId",null,null));
        } finally {
            // 释放本用例的模拟身份。
            RequestUtil.remove();
        }
    }

    /** 同一采购行的两个已过账批次，每批实存十。 */
    private static SupplyRecord claim(long id,String kind,String status,long quantity) {
        var row=new SupplyRecord();
        row.id=id;
        row.kind=kind;
        row.status=status;
        row.purchaseId=100L;
        row.quantity=BigDecimal.valueOf(quantity);
        row.beforeSupply=row.quantity;
        return row;
    }

    /** 在途抵扣十二，第一批预领十，第二批只能使用八，领料过账前后结果一致。 */
    @Test void transitReservesLaterReceiptsWhenEarlierStockIsAlreadyClaimed() {
        var dao=mock(SupplyDao.class);
        var service=new SupplyService(dao,null,null,null,null,null,null,null,null,null,null,null,null,null,null);
        var a=claim(10L,"Inbound","POSTED",10);
        var b=claim(11L,"Inbound","POSTED",10);
        var transit=claim(1L,"Transit","APPROVED",12);
        var issue=claim(12L,"Issue","DRAFT",10);
        issue.sourceId=a.id;
        issue.reservationId=transit.id;
        when(dao.purchasePool(a.purchaseId,null,null)).thenReturn(List.of(a,b,transit,issue));
        for (var state:List.of("DRAFT","APPROVED","POSTED")) {
            issue.status=state;
            if ("POSTED".equals(state)) a.beforeSupply=BigDecimal.ZERO;
            assertEquals(BigDecimal.ZERO,service.availableForStock(a,null));
            assertEquals(BigDecimal.valueOf(8),service.availableForStock(b,null));
            assertEquals(BigDecimal.valueOf(8),service.cooperationAvailable(b,null));
        }
    }

    /** 前批同时有实存抵扣和外部占用，实存抵扣已领部分不重复占用，重算本单仅排除本单。 */
    @Test void earlierLotSubtractsNetHoldsAndExternalDraftsOnce() {
        var dao=mock(SupplyDao.class);
        var service=new SupplyService(dao,null,null,null,null,null,null,null,null,null,null,null,null,null,null);
        var a=claim(10L,"Inbound","POSTED",10);
        var b=claim(11L,"Inbound","POSTED",10);
        var transit=claim(1L,"Transit","APPROVED",5);
        var hold=claim(13L,"Hold","APPROVED",4);
        hold.sourceId=a.id;
        var issue=claim(14L,"Issue","APPROVED",3);
        issue.sourceId=a.id;
        issue.reservationId=hold.id;
        when(dao.purchasePool(a.purchaseId,null,null)).thenReturn(List.of(a,b,transit,hold,issue));
        // 前批未扣供货前，外协占两件、其他出库占三件；编辑时只排除对应单据。
        a.beforeSupply=BigDecimal.valueOf(5);
        when(dao.purchasePool(a.purchaseId,null,99L)).thenReturn(List.of(claim(10L,"Inbound","POSTED",8),b,transit,hold,issue));
        when(dao.purchasePool(a.purchaseId,99L,null)).thenReturn(List.of(claim(10L,"Inbound","POSTED",7),b,transit,hold,issue));
        // 前批仅能容纳一件在途，余四件顺延至后批。
        assertEquals(BigDecimal.valueOf(6),service.availableForStock(b,null));
        assertEquals(BigDecimal.valueOf(9),service.availableForStock(b,99L));
        assertEquals(BigDecimal.valueOf(8),service.cooperationAvailable(b,99L));
        issue.status="POSTED";
        a.beforeSupply=BigDecimal.valueOf(2);
        assertEquals(BigDecimal.valueOf(6),service.availableForStock(b,null));
    }

    /** 前批冲销后，在途只能分到后批扣掉既有实存抵扣后的余额，不能挪用他人已占部分。 */
    @Test void transitNeverConsumesAnotherOrdersPhysicalReservation() {
        var dao=mock(SupplyDao.class);
        var service=new SupplyService(dao,null,null,null,null,null,null,null,null,null,null,null,null,null,null);
        var a=claim(10L,"Inbound","POSTED",10);
        var b=claim(11L,"Inbound","POSTED",10);
        var transit=claim(1L,"Transit","APPROVED",8);
        var hold=claim(13L,"Hold","APPROVED",8);
        hold.sourceId=b.id;
        when(dao.purchasePool(a.purchaseId,null,null)).thenReturn(List.of(a,b,transit,hold));
        assertEquals(new SupplyService.LotCapacity(BigDecimal.valueOf(2),BigDecimal.ZERO),service.reserved(b,null,null,null));
        when(dao.purchasePool(a.purchaseId,null,null)).thenReturn(List.of(b,transit,hold));
        assertEquals(new SupplyService.LotCapacity(BigDecimal.ZERO,BigDecimal.valueOf(2)),service.reserved(b,null,null,null));
    }

    @Test
    void payableUsesDecimalWithoutRoundingQuantity() {
        assertEquals("0.0000003300",SupplyService.money(new BigDecimal("0.00000011"),new BigDecimal("3")).toPlainString());
        assertThrows(BusinessException.class,()->SupplyService.money(BigDecimal.ONE,BigDecimal.ZERO));
    }

    /** 取得当前款号范围 -> 重查版本来源 -> 转款、停用和改挂套装均中止。 */
    @Test
    void revisionSourceRequiresCurrentScopedStyleLock() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        try {
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            var resolver = mock(DataScopeResolver.class);
            var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of());
            var formal = all.withProductStage(ResolvedDataScope.ProductStage.FORMAL);
            when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(formal);
            var styles = mock(ProductItemDao.class);
            var service = new SupplyService(null, null, fields, null, new DataScopeOperations(resolver), resolver, null,
                    null, null, styles, null, null, null, null, null);
            // 第一次锁定时款号已转为设计款，后续分别模拟当前可用、停用和改挂套装。
            var style = new ProductItemEntity();
            style.setId(9L);
            style.setDisabledFlag(false);
            style.setDesignFlag(false);
            when(styles.lockItems(List.of(9L), formal)).thenReturn(List.of()).thenReturn(List.of(style));
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "lockRevisionStyle", 9L));
            ReflectionTestUtils.invokeMethod(service, "lockRevisionStyle", 9L);
            style.setDisabledFlag(true);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "lockRevisionStyle", 9L));
            style.setDisabledFlag(false);
            style.setOwnerSetId(13L);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "lockRevisionStyle", 9L));
            // 缺少原字段权限时不发起第五次查询。
            when(fields.canView("productItem", "code")).thenReturn(false);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "lockRevisionStyle", 9L));
            verify(styles, times(4)).lockItems(List.of(9L), formal);
        } finally {
            RequestUtil.remove();
        }
    }
}
