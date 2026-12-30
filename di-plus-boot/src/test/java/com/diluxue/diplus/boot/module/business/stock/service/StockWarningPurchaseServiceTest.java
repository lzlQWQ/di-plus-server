package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.dao.WarningPurchaseDao;
import com.diluxue.diplus.boot.module.business.order.dao.WarningPurchaseDao.Purchase;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderLineAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLotDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao.Safety;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots.Lot;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Item;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.Product;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static com.diluxue.diplus.boot.module.business.stock.service.StockWarningPurchaseService.totals;
import static com.diluxue.diplus.boot.module.business.stock.service.StockWarningPurchaseService.validate;
import static java.math.BigDecimal.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 锁内补货、防止多份预警转单重复占用和来源权限回归。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class StockWarningPurchaseServiceTest {
    private static final Safety RULE = new Safety(10L, 20L, 30L, 40L, null, "米", TEN, valueOf(20), null, null, null);
    private final StockReportSources sources = mock(StockReportSources.class);
    private final StockReferences references = mock(StockReferences.class);
    private final StockLots lots = mock(StockLots.class);
    private final StockDocumentDao documents = mock(StockDocumentDao.class);
    private final StockLotDao lotDao = mock(StockLotDao.class);
    private final SupplyDao supply = mock(SupplyDao.class);
    private final DataScopeOperations scopes = mock(DataScopeOperations.class, call -> call.getArgument(0));
    private final WarningPurchaseDao dao = mock(WarningPurchaseDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final UserPermission permissions = new UserPermission();
    private final TradeOrderService orders = mock(TradeOrderService.class);
    @SuppressWarnings("unchecked")
    private final ObjectProvider<TradeOrderService> provider = mock(ObjectProvider.class);
    private final StockWarningPurchaseService service = new StockWarningPurchaseService(sources, references, lots,
            documents, lotDao, dao, supply, fields, mock(DataScopeResolver.class), scopes, provider);

    /** 授权规则和面料各一条，仓库、单据与查询的交集固定。 */
    @BeforeEach
    void prepare() {
        permissions.setPermissionList(List.of("stock:warning:purchase", "order:fabricpurchase:query", "order:fabricpurchase:add"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permissions);
        when(provider.getObject()).thenReturn(orders);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(sources.warehouses(null)).thenReturn(Map.of(30L, "A · 原料仓"));
        when(sources.safety(Set.of(30L))).thenReturn(List.of(RULE));
        var keys = Set.copyOf(StockReportKind.warning.columns);
        when(sources.access(StockReportKind.warning, false)).thenReturn(keys);
        var product = new Product(40L, null);
        when(sources.items(StockReportKind.warning, keys, Set.of(product)))
                .thenReturn(Map.of(product, new Item("面料", "ML", "面料一", keys)));
        when(documents.lock(20L)).thenReturn(20L);
    }

    /** 清除本次权限，防止污染其他测试。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 申购和物料加工等其他入口不得复用本流程的额度。 */
    private static TradeOrderAddDTO draft() {
        var draft = new TradeOrderAddDTO();
        draft.setWarehouse("A · 原料仓");
        var line = new OrderLineAddDTO();
        line.setItemId(40L);
        line.setUnitName("米");
        line.setQuantity(valueOf(20));
        draft.setLines(List.of(line));
        return draft;
    }

    /** 建立已授权的采购行，安全库存来源为空表示普通采购。 */
    private static Purchase row(long id, String status, long quantity, Long source) {
        return new Purchase(id, id + 100L, "CG" + id, status, valueOf(quantity), source, true, false);
    }

    /** 执行流程：管理端测算原规则 -> 核对各单头和仓库键 -> 撤回安全库存单号权并切换开放平台复核。 */
    @Test
    void previewKeepsRuleDocumentWarehouseAndPurchaseIdentitiesSeparate() {
        // 采购行键为 105，回显历史只可使用采购单主键 5。
        when(dao.purchases("FABRIC_PURCHASE", 30L, 40L, "米", 10L, null))
                .thenReturn(List.of(row(5, "DRAFT", 2, 10L)));
        when(sources.canReferenceSafety()).thenReturn(true, false);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        // 管理端四种主键不能混用。
        var preview = service.preview(10L);
        assertEquals("10", preview.id());
        assertEquals("20", preview.safetyId());
        assertEquals("30", preview.warehouseId());
        assertEquals("5", preview.purchaseHistory().getFirst().id());
        // 撤权和外部访问不会以 null 键或真实键泄露关联。
        assertNull(service.preview(10L).safetyId());
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        var external = new ObjectMapper().valueToTree(service.preview(10L));
        assertFalse(external.has("warehouseId") || external.has("safetyId"));
        assertEquals("A · 原料仓", external.path("warehouseName").asText());
    }

    /** 逐行扣除已入库和占用，超出的部分不得挪到其他采购行；释放单据只进入历史。 */
    @Test
    void separatesDraftTransitAndReleasedHistory() {
        var rows = List.of(row(1, "DRAFT", 1, 10L), row(2, "FINANCED", 8, null),
                row(3, "APPROVED", 2, 10L), row(4, "CLOSED", 8, 10L), row(5, "CANCELLED", 6, 10L),
                row(6, "DELETED", 12, 10L));
        var result = totals(rows, Map.of(102L, valueOf(4), 103L, TEN), RULE, valueOf(2), null);
        assertEquals(ONE, result.draft());
        assertEquals(valueOf(4), result.transit());
        assertEquals(valueOf(13), result.suggestion());
        assertEquals(5, result.history().size());
    }

    /** 一条采购行部分入库、部分不良退货，只有尚未分到实存的在途抵扣冲减未来到货。 */
    @Test
    void deductsOnlyUnallocatedTransitReservations() {
        if (TableInfoHelper.getTableInfo(SupplyRecord.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "warning"), SupplyRecord.class);
        }
        permissions.setPermissionList(List.of("stock:warning:purchase", "order:fabricpurchase:query",
                "supply:inbound:query", "supply:reject:query", "supply:transit:query"));
        when(dao.purchases("FABRIC_PURCHASE", 30L, 40L, "米", 10L, null))
                .thenReturn(List.of(row(1, "APPROVED", 12, 10L)));
        var inbound = record(200L, 3);
        var rejected = record(201L, 1);
        var allocated = record(202L, 5);
        allocated.warehouseId = null;
        when(supply.selectList(any())).thenReturn(List.of(inbound)).thenReturn(List.of(rejected))
                .thenReturn(List.of(allocated)).thenReturn(List.of(inbound));
        when(supply.selectCount(any())).thenReturn(1L, 1L, 1L, 0L);
        when(lotDao.pendingTransit(List.of(101L))).thenReturn(List.of(record(202L, 2)));
        var result = service.preview(10L);
        assertEquals("6", result.transitQuantity());
        assertEquals("14", result.suggestedQuantity());
        // 入库单的来源数据范围被收回后，不得把已入库误当为零。
        assertThrows(BusinessException.class, () -> service.preview(10L));
    }

    /** 构造同采购明细的过账或预留记录。 */
    private static SupplyRecord record(long id, long quantity) {
        var result = new SupplyRecord();
        result.id = id;
        result.materialId = 40L;
        result.warehouseId = 30L;
        result.purchaseId = 101L;
        result.quantity = valueOf(quantity);
        return result;
    }

    /** 到达下限即停止建议。未定义上限时只补到下限，数量保留八位小数。 */
    @Test
    void lowerThresholdAndPrecision() {
        assertEquals(ZERO, totals(List.of(row(1, "DRAFT", 7, null)), Map.of(), RULE, valueOf(3), null).suggestion());
        var rule = new Safety(1L, 2L, 3L, 4L, null, "米", TEN, null, null, null, null);
        assertEquals(new BigDecimal("0.00000001"),
                totals(List.of(), Map.of(), rule, new BigDecimal("9.99999999"), null).suggestion());
    }

    /** 超长编码不得导致采购单 160 字上限无法提交，也不能截断名称。 */
    @Test
    void fallsBackToFullWarehouseName() {
        when(sources.warehouses(null)).thenReturn(Map.of(30L, "A".repeat(160) + " · 原料仓"));
        when(sources.purchaseWarehouseName(30L)).thenReturn("原料仓");
        assertEquals("原料仓", service.preview(10L).warehouseName());
    }

    /** 使用真实采购新增接口，关联行写入失败必须抛出异常让外层事务整体回滚。 */
    @Test
    void createsThroughOrderServiceAndChecksBinding() {
        var draft = draft();
        when(orders.create(draft)).thenReturn("111");
        when(dao.bind(eq(111L), eq(10L), eq(30L), eq("A · 原料仓"), eq(40L), eq("米"), isNull(), eq(valueOf(20)), any()))
                .thenReturn(1).thenReturn(0);
        try (var current = mockStatic(OrderKind.class)) {
            current.when(OrderKind::current).thenReturn(OrderKind.FABRIC_PURCHASE);
            assertEquals("111", service.create(10L, null, draft));
            assertThrows(BusinessException.class, () -> service.create(10L, null, draft));
        }
        verify(fields, times(2)).requireEdit("fabricPurchaseLineCreate", "quantity");
    }

    /** 预警同仓同单位，可用量已扣库存预占，不能再减一次。 */
    @Test
    void excludesOtherUnitsAndWarehouses() {
        var lot = new Lot();
        lot.materialId = 40L;
        lot.warehouseId = 30L;
        lot.unit = "米";
        lot.balance = valueOf(8);
        lot.available = valueOf(3);
        var other = new Lot();
        other.materialId = 40L;
        other.warehouseId = 30L;
        other.unit = "千克";
        var remote = new Lot();
        remote.materialId = 40L;
        remote.warehouseId = 31L;
        remote.unit = "米";
        when(lots.list(Set.of(30L), false)).thenReturn(List.of(lot, other, remote));
        var result = service.preview(10L);
        assertEquals("5", result.reserved());
        assertEquals("17", result.suggestedQuantity());
    }

    /** 撤权、遗漏仓库、隐藏采购或重名仓均不能用部分范围补单。 */
    @Test
    void rejectsMissingRightsAndAmbiguousWarehouses() {
        when(dao.purchases("FABRIC_PURCHASE", 30L, 40L, "米", 10L, null))
                .thenReturn(List.of(new Purchase(null, null, null, null, null, null, false, false)))
                .thenReturn(List.of(new Purchase(1L, 11L, "CG", "DRAFT", ONE, null, true, true)));
        assertThrows(BusinessException.class, () -> service.preview(10L));
        assertThrows(BusinessException.class, () -> service.preview(10L));
        when(fields.canView("stockWarning", "draftQuantity")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.preview(10L));
        when(fields.canView("stockWarning", "draftQuantity")).thenReturn(true);
        when(sources.warehouses(null)).thenReturn(Map.of());
        assertThrows(BusinessException.class, () -> service.preview(10L));
        permissions.setPermissionList(List.of("order:fabricpurchase:query"));
        assertThrows(BusinessException.class, () -> service.preview(10L));
    }

    /** 来源和数量由锁内测算决定，禁止任意修改。 */
    @Test
    void rejectsSubstitutionAndMixedSources() {
        var input = draft();
        var preview = service.preview(10L);
        assertDoesNotThrow(() -> validate(input, List.of(preview)));
        var line = input.getLines().getFirst();
        line.setColorCode("X1");
        assertThrows(BusinessException.class, () -> validate(input, List.of(preview)));
        line.setColorCode(null);
        line.setProcessingLineId(99L);
        assertThrows(BusinessException.class, () -> validate(input, List.of(preview)));
        line.setProcessingLineId(null);
        line.setRequisitionLineId(1L);
        assertThrows(BusinessException.class, () -> validate(input, List.of(preview)));
        line.setRequisitionLineId(null);
        line.setUnitName("公斤");
        assertThrows(BusinessException.class, () -> validate(input, List.of(preview)));
        line.setUnitName("米");
        line.setQuantity(ONE);
        assertThrows(BusinessException.class, () -> validate(input, List.of(preview)));
    }

    /** 旧采购释放后重新转单，再恢复旧单必须核对新占用。 */
    @Test
    void restorationCannotDoubleBook() {
        var released = row(1, "CANCELLED", 20, 10L);
        assertDoesNotThrow(() -> totals(List.of(released), Map.of(), RULE, ZERO, 1L));
        var active = row(2, "DRAFT", 20, 10L);
        assertThrows(BusinessException.class, () -> totals(List.of(released, active), Map.of(), RULE, ZERO, 1L));
    }

    /** 无仓库操作权或停用仓禁止在锁内转单或恢复，且不得先锁业务单据。 */
    @Test
    void requiresWarehouseWriteAccessBeforeDocumentLock() {
        when(dao.sources(1L)).thenReturn(List.of(10L));
        doThrow(BusinessException.class).when(references).lockWarningWarehouse(30L);
        try (var current = mockStatic(OrderKind.class)) {
            current.when(OrderKind::current).thenReturn(OrderKind.FABRIC_PURCHASE);
            assertThrows(BusinessException.class, () -> service.create(10L, null, draft()));
            assertThrows(BusinessException.class, () -> service.guardRestore(1L));
        }
        verify(references, times(2)).lockWarningWarehouse(30L);
        verifyNoInteractions(documents, orders);
    }

    /** 第二次提交进入锁后已经看到上一张草稿，不再创建第二张采购。 */
    @Test
    void rechecksAfterSourceLocks() {
        var draft = draft();
        var preview = service.preview(10L);
        assertEquals("20", preview.suggestedQuantity());
        when(dao.purchases("FABRIC_PURCHASE", 30L, 40L, "米", 10L, null))
                .thenReturn(List.of(row(1, "DRAFT", 20, 10L)));
        try (var current = mockStatic(OrderKind.class)) {
            current.when(OrderKind::current).thenReturn(OrderKind.FABRIC_PURCHASE);
            assertThrows(BusinessException.class, () -> service.create(10L, null, draft));
        }
        var sequence = inOrder(references, documents, dao);
        sequence.verify(references).lockWarningWarehouse(30L);
        sequence.verify(documents).lock(20L);
        sequence.verify(dao).purchases("FABRIC_PURCHASE", 30L, 40L, "米", 10L, null);
        verifyNoInteractions(orders);
    }

    /** 直接验证生产 XML。预警关联、测算和档案投影不允许把物料规格条码当成卷号或跨仓复用。 */
    @Test
    void safetyRulesAndDraftBindingShareTheSameVariant() throws Exception {
        var configuration = new org.apache.ibatis.session.Configuration();
        for (var name : List.of("stock/StockLineDao", "stock/StockReportDao", "order/WarningPurchaseDao")) {
            String path = "mapper/business/" + name + ".xml";
            try (var file = org.apache.ibatis.io.Resources.getResourceAsStream(path)) {
                new org.apache.ibatis.builder.xml.XMLMapperBuilder(file, configuration, path, configuration.getSqlFragments()).parse();
            }
        }
        var rules = configuration.getMappedStatement(com.diluxue.diplus.boot.module.business.stock.dao.StockReportDao.class
                .getName() + ".limits").getBoundSql(Map.of("warehouses", Set.of(1L))).getSql();
        assertTrue(rules.contains("mb.color_code = COALESCE(l.color, '')") && rules.contains("mb.spec = COALESCE(l.spec, '')"));
        assertTrue(rules.contains("m.disabled_flag = 0") && rules.contains("mb.deleted = 0"));
        var sql = configuration.getMappedStatement(WarningPurchaseDao.class.getName() + ".purchases")
                .getBoundSql(Map.of()).getSql();
        assertTrue(sql.contains("w.line_id = l.id") && sql.contains("r.spec = l.spec"));
        assertTrue(sql.contains("COALESCE(NULLIF(TRIM(l.color_code), ''), l.color)"));
        assertTrue(sql.contains("'SUBMITTED'") && sql.contains("v.other_count = 0"));
        var binding = configuration.getMappedStatement(WarningPurchaseDao.class.getName() + ".bind")
                .getBoundSql(Map.of()).getSql();
        assertTrue(binding.contains("l.color <=> r.color") && binding.contains("l.spec <=> r.spec"));
    }

    /** 待签批采购继续占用缺口，审核后才进入在途。 */
    @Test
    void submittedPurchaseRemainsReserved() {
        var result = totals(List.of(row(1, "SUBMITTED", 10, 10L)), Map.of(), RULE, ZERO, null);
        assertEquals(TEN, result.draft());
        assertEquals(ZERO, result.transit());
        assertEquals(ZERO, result.suggestion());
    }

    /** 同仓同物料选两种规格，只建一个采购头，关联与复核始终按明细进行。 */
    @Test
    void combinesDistinctRulesAndRejectsReorderingAndRepeatedSources() {
        var first = new Safety(10L, 20L, 30L, 40L, null, "米", TEN, valueOf(20), "蓝", "60", null);
        var second = new Safety(11L, 21L, 30L, 40L, null, "米", TEN, valueOf(20), "蓝", "70", null);
        when(sources.safety(Set.of(30L))).thenReturn(List.of(second, first));
        when(documents.lock(21L)).thenReturn(21L);
        var order = draft();
        var line = order.getLines().getFirst();
        line.setColor("蓝");
        line.setSpec("60");
        var next = draft().getLines().getFirst();
        next.setColor("蓝");
        next.setSpec("70");
        order.setLines(List.of(line, next));
        when(orders.create(order)).thenReturn("111");
        when(dao.bind(eq(111L), anyLong(), eq(30L), eq("A · 原料仓"), eq(40L), eq("米"), isNull(), eq(valueOf(20)), any()))
                .thenReturn(1);
        try (var current = mockStatic(OrderKind.class)) {
            current.when(OrderKind::current).thenReturn(OrderKind.FABRIC_PURCHASE);
            assertThrows(BusinessException.class, () -> service.create(10L, List.of(10L), order));
            assertThrows(BusinessException.class, () -> service.create(11L, List.of(10L), order));
            assertEquals("111", service.create(10L, List.of(11L), order));
        }
        verify(orders).create(order);
        verify(dao).bind(eq(111L), eq(10L), eq(30L), eq("A · 原料仓"), eq(40L), eq("米"), isNull(), eq(valueOf(20)), any());
        verify(dao).bind(eq(111L), eq(11L), eq(30L), eq("A · 原料仓"), eq(40L), eq("米"), isNull(), eq(valueOf(20)), any());
    }

    /** 仅同色同规格的可用量参与补货。撤销采购规格查看权限时拒绝透露对应占用。 */
    @Test
    void scopesAvailableQuantityAndRequiresVariantAccess() {
        var variant = new Safety(10L, 20L, 30L, 40L, null, "米", TEN, valueOf(20), "蓝", "60", "BC01");
        when(sources.safety(Set.of(30L))).thenReturn(List.of(variant));
        var lot = new Lot();
        lot.materialId = 40L;
        lot.warehouseId = 30L;
        lot.unit = "米";
        lot.balance = TEN;
        lot.available = ONE;
        lot.color = "蓝";
        lot.spec = "70";
        when(lots.list(Set.of(30L), false)).thenReturn(List.of(lot));
        assertEquals("20", service.preview(10L).suggestedQuantity());
        lot.spec = "60";
        assertEquals("19", service.preview(10L).suggestedQuantity());
        var preview = service.preview(10L);
        assertEquals("BC01", preview.materialBarcode());
        var input = draft();
        var line = input.getLines().getFirst();
        line.setQuantity(valueOf(19));
        line.setColor("蓝");
        line.setSpec("60");
        assertThrows(BusinessException.class, () -> validate(input, List.of(preview)));
        line.setColorCode("蓝");
        assertDoesNotThrow(() -> validate(input, List.of(preview)));
        when(fields.canView("fabricPurchaseLine", "colorCode")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.preview(10L));
        when(fields.canView("fabricPurchaseLine", "colorCode")).thenReturn(true);
        when(fields.canView("fabricPurchaseLine", "spec")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.preview(10L));
    }

    /** 恢复任一行缺口已被占用的合并单，整单失败。 */
    @Test
    void rejectsRestoreWhenSecondRuleAlreadyReplenished() {
        var first = new Safety(10L, 20L, 30L, 40L, null, "米", TEN, valueOf(20), "蓝", null, null);
        var second = new Safety(11L, 20L, 30L, 40L, null, "米", TEN, valueOf(20), "红", null, null);
        when(dao.sources(1L)).thenReturn(List.of(10L, 11L));
        when(sources.safety(Set.of(30L))).thenReturn(List.of(first, second));
        when(dao.purchases("FABRIC_PURCHASE", 30L, 40L, "米", 10L, null))
                .thenReturn(List.of(row(1, "CANCELLED", 20, 10L)));
        when(dao.purchases("FABRIC_PURCHASE", 30L, 40L, "米", 11L, null))
                .thenReturn(List.of(row(1, "CANCELLED", 20, 11L), row(2, "DRAFT", 20, 11L)));
        try (var current = mockStatic(OrderKind.class)) {
            current.when(OrderKind::current).thenReturn(OrderKind.FABRIC_PURCHASE);
            assertThrows(BusinessException.class, () -> service.guardRestore(1L));
        }
        verify(dao).purchases("FABRIC_PURCHASE", 30L, 40L, "米", 11L, null);
        verify(documents).lock(20L);
    }

    /** 编辑时允许调整资料或价格，不允许任意改变占用数量和来源。 */
    @Test
    void editsPreserveDimensions() {
        var old = new TradeOrderEntity();
        old.setId(1L);
        old.setWarehouse("A · 原料仓");
        var before = new OrderLineEntity();
        before.setId(11L);
        before.setItemId(40L);
        before.setUnitName("米");
        before.setQuantity(TEN);
        when(dao.sources(1L)).thenReturn(List.of(10L));
        assertDoesNotThrow(() -> service.guardUpdate(old, old, List.of(before), List.of(before)));
        var after = new OrderLineEntity();
        after.setId(11L);
        after.setItemId(40L);
        after.setUnitName("米");
        after.setQuantity(ONE);
        assertThrows(BusinessException.class, () -> service.guardUpdate(old, old, List.of(after), List.of(before)));
        after.setQuantity(TEN);
        after.setSourceOrderId(12L);
        assertThrows(BusinessException.class, () -> service.guardUpdate(old, old, List.of(after), List.of(before)));
    }
}
