package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.material.control.domain.entity.MaterialOverageControlEntity;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.dao.PartnerSupplierAddressDao;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static com.diluxue.diplus.boot.module.business.supply.service.DeliveryPolicies.*;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 采购超数分摊、送货转收货和合格入库的事务调用边界。 */
class DeliveryAutomationServiceTest {
    private final AutomationService policies = mock(AutomationService.class);
    private final SupplyDao dao = mock(SupplyDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final SupplyService supply = mock(SupplyService.class);
    private final DeliveryAutomationService service = new DeliveryAutomationService(policies, dao, fields);

    /** 构造一张已审送货单或关联送货的收货质检单。 */
    private SupplyRecord source() {
        var row = new SupplyRecord();
        row.id = 10L;
        row.bizDate = LocalDate.of(2026, 12, 28);
        row.batch = "DEMO-SEND-01";
        row.purchaseId = 100L;
        row.quantity = new BigDecimal("10");
        row.rejected = new BigDecimal("1.5");
        return row;
    }

    /** 关闭时没有任何转单或规则读取。 */
    @Test
    void flagsDefaultOffAndChildOperationsAreIndependent() {
        var keys = new DeliveryPolicies().keys();
        assertEquals(8, keys.size());
        for (var key : keys) {
            if (key.type() == AutomationService.Type.BOOLEAN) assertEquals("false", key.defaultValue());
        }
        assertTrue(RECEIPT.dependencies().contains(WAREHOUSE));
        assertTrue(INBOUND.dependencies().contains(BIN));
        assertTrue(INBOUND_POST.dependencies().contains(INBOUND_APPROVE));
        when(policies.get(RECEIPT)).thenReturn(false);
        when(policies.get(INBOUND)).thenReturn(false);
        service.afterApproval(AccessoryDelivery, source(), supply);
        service.afterApproval(Quality, source(), supply);
        verifyNoInteractions(supply, fields, dao);
    }

    /** 送货与检验的五个入口分别要求转单和自动执行，其他来源授权不能替代。 */
    @Test
    void automaticTransferNeedsOwnSourcePermission() {
        var permissions = new UserPermission();
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permissions);
        try {
            for (var kind : List.of(FabricDelivery, AccessoryDelivery, Quality, FabricQuality, AccessoryQuality)) {
                var target = kind.delivery() ? Receipt : Inbound;
                String action = kind.delivery() ? "autoReceipt" : "autoInbound";
                permissions.setPermissionList(List.of(kind.permission + "transfer", target.permission + action));
                assertFalse(SupplyService.canAutomateDelivery(kind, target));
                permissions.setPermissionList(List.of(kind.permission + action));
                assertFalse(SupplyService.canAutomateDelivery(kind, target));
                permissions.setPermissionList(List.of(kind.permission + action, kind.permission + "transfer"));
                assertTrue(SupplyService.canAutomateDelivery(kind, target));
                assertFalse(SupplyService.canAutomateDelivery(kind, target == Receipt ? Inbound : Receipt));
            }
        } finally {
            RequestUtil.remove();
        }
    }

    /** 手工释放自动单据时要求原来源可见。历史采购和物料可停用，无需重取可下单候选。 */
    @Test
    void releasingGeneratedReceiptRequiresOriginalDeliveryScopeAndPurchaseVisibility() {
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        var actual = new SupplyService(dao, null, fields, null, mock(DataScopeOperations.class), resolver,
                null, null, null, null, null, null, null, null, null);
        var receipt = source();
        receipt.warehouseId = 40L;
        receipt.sourceId = 90L;
        receipt.purchaseOrderId = 20L;
        var delivery = source();
        delivery.id = 90L;
        delivery.purchaseOrderId = 20L;
        delivery.kind = FabricDelivery.name();
        when(dao.generatedDeliveryTargets(90L, "Receipt")).thenReturn(List.of(receipt.id));
        when(dao.lockOrder(20L)).thenReturn(20L);
        when(dao.selectById(90L)).thenReturn(delivery);
        when(dao.lock(90L)).thenReturn(90L);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        doReturn(new Page<SupplyRecord>(1, 1).setRecords(List.of(delivery))).when(dao).selectPage(any(), any());
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 送货自身可见但其采购或物料超出范围时，不得释放。
            assertThrows(BusinessException.class, () -> actual.requireDeliveryHistory(Receipt, receipt));
            when(dao.deliveryReferences(eq(false), any(), any(), eq(List.of(90L)))).thenReturn(List.of(90L));
            assertTrue(actual.requireDeliveryHistory(Receipt, receipt));
            when(fields.canView(FabricDelivery.resource, "purchaseId")).thenReturn(false);
            assertThrows(BusinessException.class, () -> actual.requireDeliveryHistory(Receipt, receipt));
            // 入库反查的直接上游必须是质检单，错挂送货主键不可释放。
            when(dao.generatedDeliveryTargets(90L, "Inbound")).thenReturn(List.of(receipt.id));
            assertThrows(BusinessException.class, () -> actual.requireDeliveryHistory(Inbound, receipt));
            // 没有自动事件的普通收货仍走原手工释放逻辑。
            when(dao.generatedDeliveryTargets(90L, "Receipt")).thenReturn(List.of());
            assertFalse(actual.requireDeliveryHistory(Receipt, receipt));
            // 来料质检源的自动入库也要逐级复核，撤掉送货权限后不可单独过账或改工作簿。
            assertTrue(Inbound.verifyExtensions() && Receipt.verifyExtensions());
            receipt.kind = Receipt.name();
            var quality = source();
            quality.kind = Quality.name();
            quality.id = 14L;
            quality.sourceId = receipt.id;
            var inbound = source();
            inbound.id = 16L;
            inbound.sourceId = quality.id;
            quality.warehouseId = inbound.warehouseId = receipt.warehouseId;
            quality.purchaseOrderId = inbound.purchaseOrderId = receipt.purchaseOrderId;
            when(dao.generatedDeliveryTargets(quality.id, "Inbound")).thenReturn(List.of(inbound.id));
            when(dao.selectById(quality.id)).thenReturn(quality);
            when(dao.selectById(receipt.id)).thenReturn(receipt);
            when(dao.lock(quality.id)).thenReturn(quality.id);
            when(dao.lock(receipt.id)).thenReturn(receipt.id);
            var qualityPage = new Page<SupplyRecord>(1, 1).setRecords(List.of(quality));
            var receiptPage = new Page<SupplyRecord>(1, 1).setRecords(List.of(receipt));
            var deliveryPage = new Page<SupplyRecord>(1, 1).setRecords(List.of(delivery));
            doReturn(qualityPage, receiptPage, qualityPage, receiptPage, deliveryPage).when(dao).selectPage(any(), any());
            assertThrows(BusinessException.class, () -> actual.requireDeliveryHistory(Inbound, inbound));
            when(fields.canView(FabricDelivery.resource, "purchaseId")).thenReturn(true);
            assertTrue(actual.requireDeliveryHistory(Inbound, inbound));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 历史收货 120，仅采购 100。关掉超数后不得在入库保存、审核或过账沿用原来的 20。 */
    @Test
    void closingOverageRechecksPurchaseLimitForExistingReceiptAndApprovedInbound() {
        var orders = mock(TradeOrderDao.class);
        var lines = mock(OrderLineDao.class);
        var items = mock(MaterialItemDao.class);
        var suppliers = mock(PartnerSupplierAddressDao.class);
        var actual = new SupplyService(dao, suppliers, fields, null, mock(DataScopeOperations.class), null,
                orders, lines, null, null, null, items, null, null, null);
        ReflectionTestUtils.setField(actual, "deliveryAutomation", service);
        var header = new TradeOrderEntity();
        header.setId(200L);
        header.setPartyId(11L);
        header.setKind("FABRIC_PURCHASE");
        var line = new OrderLineEntity();
        line.setId(100L);
        line.setOrderId(200L);
        line.setItemId(77L);
        line.setQuantity(new BigDecimal("100"));
        when(dao.lockOrder(200L)).thenReturn(200L);
        when(orders.selectById(200L)).thenReturn(header);
        doReturn(new Page<TradeOrderEntity>(1, 1).setRecords(List.of(header))).when(orders).selectPage(any(), any());
        when(lines.selectById(100L)).thenReturn(line);
        when(lines.selectList(any())).thenReturn(List.of(line));
        doReturn(new Page<MaterialItemEntity>(1, 1).setRecords(List.of(new MaterialItemEntity())))
                .when(items).selectPage(any(), any());
        doReturn(List.of(mock(SelectOptionVO.class))).when(suppliers).suppliers(eq(false), eq(true), any());
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var rule = new MaterialOverageControlEntity();
        rule.setSuperNumberType(1);
        rule.setControlType(1);
        rule.setOverQty(new BigDecimal("20"));
        when(dao.deliveryRule(100L)).thenReturn(rule);
        var current = source();
        current.kind = "Inbound";
        current.materialId = 77L;
        current.partyId = 11L;
        current.quantity = new BigDecimal("120");
        var receipt = source();
        receipt.kind = "Receipt";
        receipt.id = 12L;
        receipt.quantity = current.quantity;
        var returned = source();
        returned.kind = "Return";
        returned.id = 13L;
        when(dao.reservations(100L)).thenReturn(List.of(current, receipt, returned));
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            Runnable validate = () -> ReflectionTestUtils.invokeMethod(actual, "checkInboundLimit", current);
            when(policies.get(OVERAGE)).thenReturn(true);
            validate.run();
            when(policies.get(OVERAGE)).thenReturn(false);
            assertThrows(BusinessException.class, validate::run);
            // 原单不重复累计，退货不占入库量。其他有效入库与本次共用上限。
            current.quantity = new BigDecimal("100");
            validate.run();
            var other = source();
            other.kind = "Inbound";
            other.id = 14L;
            when(dao.reservations(100L)).thenReturn(List.of(current, receipt, returned, other));
            assertThrows(BusinessException.class, validate::run);
            current.quantity = new BigDecimal("90");
            validate.run();
            verify(dao, times(5)).lockOrder(200L);
            verify(dao, times(1)).deliveryRule(100L);
            current.purchaseId = null;
            assertThrows(BusinessException.class, validate::run);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 供应商规则按分类分摊固定值和封顶，不给每一行重复加一份。 */
    @Test
    void splitFixedQuantityAndCapWithoutInflation() {
        var rule = new MaterialOverageControlEntity();
        rule.setControlType(1);
        rule.setSuperNumberType(2);
        rule.setOverQty(BigDecimal.TEN);
        var line = new OrderLineEntity();
        line.setId(11L);
        line.setQuantity(BigDecimal.TEN);
        assertEquals(BigDecimal.TEN, service.limit(line, "line"));
        when(dao.deliveryRule(11L)).thenReturn(rule);
        when(dao.deliveryGroupQuantity(11L, true)).thenReturn(new BigDecimal("30"));
        assertEquals("13.3333333333", service.limit(line, "line").toPlainString());
        rule.setOverLimit(new BigDecimal("3"));
        assertEquals(0, new BigDecimal("11").compareTo(service.limit(line, "line")));
        when(dao.deliveryGroupQuantity(11L, true)).thenReturn(BigDecimal.ZERO);
        assertThrows(BusinessException.class, () -> service.limit(line, "line"));
    }

    /** 订单数用于选阶梯，实际比例按采购数并受明细汇总上限约束。 */
    @Test
    void orderTierNeedsOrderVisibilityAndUsesPurchaseQuantity() {
        var rule = new MaterialOverageControlEntity();
        rule.setControlType(3);
        rule.setSuperNumberType(3);
        rule.setOverRate(new BigDecimal("12.3456"));
        var line = new OrderLineEntity();
        line.setId(12L);
        line.setQuantity(BigDecimal.TEN);
        line.setOrderQty(new BigDecimal("150"));
        when(dao.deliveryRule(12L)).thenReturn(rule);
        when(dao.deliveryGroupQuantity(12L, false)).thenReturn(new BigDecimal("20"));
        assertThrows(BusinessException.class, () -> service.limit(line, "line"));
        when(fields.canView("line", "orderQty")).thenReturn(true);
        assertEquals("11.2346", service.limit(line, "line").toPlainString());
        rule.setControlType(2);
        rule.setOverLimit(BigDecimal.ONE);
        assertEquals(0, new BigDecimal("10.5").compareTo(service.limit(line, "line")));
    }

    /** 收货关联送货主键、采购行、批次、日期和仓库，不随审核增加库存。 */
    @Test
    void deliveryCreatesOnlyReceiptUnlessApproved() {
        when(policies.get(RECEIPT)).thenReturn(true);
        when(policies.get(RECEIPT_APPROVE)).thenReturn(false);
        when(policies.get(WAREHOUSE)).thenReturn(21L);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var expected = new SupplyService.Command(null, null, Map.of("sourceId", "10", "purchaseId", "100",
                "bizDate", "2026-12-28", "warehouseId", "21", "batch", "DEMO-SEND-01", "quantity", "10"), null);
        when(supply.createFromDelivery(FabricDelivery, Receipt, expected)).thenReturn("90");
        service.afterApproval(FabricDelivery, source(), supply);
        verify(supply).createFromDelivery(FabricDelivery, Receipt, expected);
        verifyNoMoreInteractions(supply);
        when(policies.get(RECEIPT_APPROVE)).thenReturn(true);
        when(supply.createFromDelivery(AccessoryDelivery, Receipt, expected)).thenReturn("91");
        service.afterApproval(AccessoryDelivery, source(), supply);
        verify(supply).execute(Receipt, "approve", new SupplyService.Command(91L, 0, null, null));
    }

    /** 缺来源字段、未选仓库和开放应用缺目标授权均须在生成前中止。 */
    @Test
    void receiptRequiresVisibleOriginWarehouseAndOpenRoute() {
        when(policies.get(RECEIPT)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.afterApproval(FabricDelivery, source(), supply));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.afterApproval(FabricDelivery, source(), supply));
        when(policies.get(WAREHOUSE)).thenReturn(21L);
        when(policies.get(RECEIPT_APPROVE)).thenReturn(false);
        try (var routes = mockStatic(RequestUtil.class)) {
            routes.when(() -> RequestUtil.requireOpenRoute("POST /openapi/supply/Receipt"))
                    .thenThrow(new IllegalStateException("未授权"));
            assertThrows(IllegalStateException.class, () -> service.afterApproval(FabricDelivery, source(), supply));
        }
        verifyNoInteractions(supply);
    }

    /** 前检、复检、直收和全数不合格都不会形成新的采购入库额度。 */
    @Test
    void preChecksRechecksAndDirectReceiptsNeverGenerateInbound() {
        when(policies.get(INBOUND)).thenReturn(true);
        var row = source();
        for (var type : new String[]{"MATERIAL", "PURCHASE", "DELIVERY", "INBOUND"}) {
            row.sourceType = type;
            service.afterApproval(FabricQuality, row, supply);
        }
        row.sourceType = "RECEIPT";
        row.rejected = row.quantity;
        service.afterApproval(AccessoryQuality, row, supply);
        verifyNoInteractions(supply);
        row.rejected = BigDecimal.ZERO;
        service.afterApproval(AccessoryQuality, row, supply);
        verify(supply).verifyDeliveredReceipt(row);
        verifyNoMoreInteractions(supply);
    }

    /** 合格量转入库，过账被拒须抛回原审核事务，不能吞掉失败。 */
    @Test
    void postUsesOnlyGoodQuantityAndPropagatesFailure() {
        var row = source();
        when(supply.verifyDeliveredReceipt(row)).thenReturn(true);
        when(policies.get(INBOUND)).thenReturn(true);
        when(policies.get(BIN)).thenReturn(22L);
        when(policies.get(INBOUND_APPROVE)).thenReturn(true);
        when(policies.get(INBOUND_POST)).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var add = new SupplyService.Command(null, null, Map.of("sourceId","10","quantity","8.5",
                "bizDate","2026-12-28","binId","22"), null);
        var approve = new SupplyService.Command(99L, 0, null, null);
        var post = new SupplyService.Command(99L, 1, null, null);
        when(supply.createFromDelivery(FabricQuality, Inbound, add)).thenReturn("99");
        when(supply.execute(Inbound, "post", post)).thenThrow(new IllegalStateException("已月结"));
        try (var routes = mockStatic(RequestUtil.class)) {
            assertThrows(IllegalStateException.class, () -> service.afterApproval(FabricQuality, row, supply));
            routes.verify(() -> RequestUtil.requireOpenRoute("POST /openapi/supply/Inbound"));
            routes.verify(() -> RequestUtil.requireOpenRoute("POST /openapi/supply/Inbound/transitions/approve"));
            routes.verify(() -> RequestUtil.requireOpenRoute("POST /openapi/supply/Inbound/transitions/post"));
        }
        var sequence = inOrder(supply);
        sequence.verify(supply).createFromDelivery(FabricQuality, Inbound, add);
        sequence.verify(supply).execute(Inbound, "approve", approve);
        sequence.verify(supply).execute(Inbound, "post", post);
    }

    /** 自动冲销拒绝手改后改回、换挂来源、错仓和数量不一致的单据。 */
    @Test
    void reversalRequiresUnmodifiedGeneratedTarget() {
        var original = source();
        var child = source();
        child.id = 11L;
        child.sourceId = original.id;
        child.status = "DRAFT";
        child.version = 0;
        assertTrue(DeliveryAutomationService.unchanged(original, child, Receipt));
        child.version = 1;
        assertFalse(DeliveryAutomationService.unchanged(original, child, Receipt));
        child.version = 2;
        child.status = "POSTED";
        assertFalse(DeliveryAutomationService.unchanged(original, child, Receipt));
        assertFalse(DeliveryAutomationService.unchanged(original, child, Inbound));
        child.quantity = new BigDecimal("8.500");
        child.warehouseId = 22L;
        assertFalse(DeliveryAutomationService.unchanged(original, child, Inbound));
        original.warehouseId = 22L;
        assertTrue(DeliveryAutomationService.unchanged(original, child, Inbound));
        child.sourceId = 77L;
        assertFalse(DeliveryAutomationService.unchanged(original, child, Inbound));
    }

    /** 不连接数据库，解析实际映射并确认业务类别、阶梯、分摊及冲销来源约束。 */
    @Test
    void mapperLimitsByActualMaterialAndNeverMistakesManualDocumentsForGeneratedOnes() throws IOException {
        var config = new Configuration();
        for (var path : List.of("mapper/business/notice/NoticeClaimDao.xml", "mapper/business/supply/SupplyDao.xml")) {
            try (var input = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(input, config, path, config.getSqlFragments()).parse();
            }
        }
        String prefix = SupplyDao.class.getName() + ".";
        String rule = config.getMappedStatement(prefix + "deliveryRule").getBoundSql(Map.of("purchase", 11L)).getSql();
        assertTrue(rule.contains("c.data_type=3") && rule.contains("c.data_type=4"));
        assertTrue(rule.contains("c.check_state=1") && rule.contains("c.deleted=0"));
        assertTrue(rule.contains("c.provider_id=h.party_id") && rule.contains("c.category_id=m.category_id"));
        assertTrue(rule.contains("l.order_qty,l.quantity) > c.min_qty") && rule.contains("<= c.max_qty"));
        assertTrue(rule.contains("LIMIT 1 FOR SHARE"));
        var query = config.getMappedStatement(prefix + "deliveryGroupQuantity");
        String total = query.getBoundSql(Map.of("category", true, "purchase", 11L)).getSql();
        String summary = query.getBoundSql(Map.of("category", false, "purchase", 11L)).getSql();
        assertTrue(total.contains("xm.category_id=m.category_id") && total.contains("x.color_code <=> l.color_code"));
        assertTrue(summary.contains("x.item_id=m.id") && summary.contains("x.spec"));
        var generated = config.getMappedStatement(prefix + "generatedDeliveryTargets")
                .getBoundSql(Map.of("source", 11L, "target", "Inbound")).getSql();
        assertTrue(generated.contains("e.record_version=0") && generated.contains("e.action_name='deliveryAutoAdd'"));
    }
}
