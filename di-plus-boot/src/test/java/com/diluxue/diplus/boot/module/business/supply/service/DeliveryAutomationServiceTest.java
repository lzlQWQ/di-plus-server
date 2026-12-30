package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.DeliveryBatchDTO;
import com.diluxue.diplus.boot.module.business.supply.constant.InboundMode;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.cooperation.domain.dto.CooperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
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
import com.diluxue.diplus.boot.module.business.supply.dao.DeliverySignatureDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.DeliverySignatureEntity;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import org.apache.ibatis.builder.MapperBuilderAssistant;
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

    /** 仅凭真实主键检查三种引用，禁止把同批号、其他部门或已作废目标漏掉。 */
    @Test
    void signedTargetsBlockInboundReleaseAndBothKindsOfDeleteUntilWithdrawal() {
        // 不连库，验证三个入口绑定的列、实际键值及拒绝结果。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "delivery-signature"), DeliverySignatureEntity.class);
        // 独立关系按目标键拦截，同一送货单较早的签收也必须计入。
        var signatures = mock(DeliverySignatureDao.class);
        var guard = new DeliverySignatureGuard(signatures);
        var columns = Map.of(91L, "id =", 92L, "transfer_id", 93L, "issue_id");
        var signed = new java.util.HashSet<>(columns.keySet());
        when(signatures.exists(any())).thenAnswer(call -> {
            LambdaQueryWrapper<DeliverySignatureEntity> query = call.getArgument(0);
            var sql = query.getSqlSegment();
            var params = query.getParamNameValuePairs().values();
            assertEquals(1, params.size());
            var id = columns.keySet().stream().filter(params::contains).findFirst().orElseThrow();
            assertTrue(sql.contains(columns.get(id)));
            return signed.contains(id);
        });
        assertThrows(BusinessException.class, () -> guard.beforeInboundRelease(91L));
        assertThrows(BusinessException.class, () -> guard.beforeTransferDelete(92L));
        assertThrows(BusinessException.class, () -> guard.beforeIssueDelete(93L));
        // 只有签收解除后才能重新执行原单据动作。
        signed.clear();
        guard.beforeInboundRelease(91L);
        guard.beforeTransferDelete(92L);
        guard.beforeIssueDelete(93L);
        verify(signatures, times(6)).exists(any());
    }

    /** 已由原业务作废的目标允许撤签，缺少实际批次或同时挂两个目标则不能释放。 */
    @Test
    void withdrawVoidedTargetWithoutSecondVoidAndRejectAmbiguousReferences() {
        var shipment = source();
        shipment.signedTransferId = 44L;
        assertThrows(BusinessException.class, () -> service.withdraw(FabricDelivery, shipment));
        shipment.signedLotId = 45L;
        shipment.signedIssueId = 46L;
        assertThrows(BusinessException.class, () -> service.withdraw(FabricDelivery, shipment));
        assertEquals(45L, shipment.signedLotId);
        // 目标已作废且原关联无误，直接解除本次签收，不重复触发下游。
        shipment.signedIssueId = null;
        var stock = mock(StockService.class);
        ReflectionTestUtils.setField(service, "stock", stock);
        when(stock.detail(StockKind.transfer, 44L)).thenReturn(Map.of("status", "VOID"));
        try (var routes = mockStatic(RequestUtil.class)) {
            service.withdraw(FabricDelivery, shipment);
            routes.verify(() -> RequestUtil.requireOpenRoute("POST /openapi/stock/transfer/transitions/void"));
        }
        assertNull(shipment.signedTransferId);
        assertNull(shipment.signedLotId);
        verify(stock, never()).transition(any(), anyString(), any(StockUpdateDTO.Transition.class));
    }

    /** 关闭开关时禁止夹带调入仓 -> 开启后由库存单校验实际批次，撤销必须沿原目标。 */
    @Test
    void signedTransferOnlyUsesTheActualLotAndWithdrawsTheUneditedDraft() {
        // 不访问真实仓库和配置。
        var stock = mock(StockService.class);
        ReflectionTestUtils.setField(service, "stock", stock);
        var shipment = source();
        var lot = source();
        lot.id = 45L;
        lot.warehouseId = 12L;
        lot.quantity = new BigDecimal("8.5");
        var input = new DeliveryBatchDTO.Signature(shipment.id, 1, lot.id, 13L, 14L, null, null);
        when(policies.get(SIGN_TRANSFER)).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.dispatch(FabricDelivery, shipment, lot, input));
        assertNull(shipment.signedLotId);
        verifyNoInteractions(stock);
        // 同仓、缺少库位以及库存服务失败都不能打上已签收标志。
        when(policies.get(SIGN_TRANSFER)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.dispatch(FabricDelivery, shipment, lot,
                new DeliveryBatchDTO.Signature(shipment.id, 1, lot.id, 12L, 14L, null, null)));
        when(stock.save(eq(StockKind.transfer), any(), eq(true))).thenThrow(new BusinessException("余额不足")).thenReturn("55");
        try (var routes = mockStatic(RequestUtil.class)) {
            assertThrows(BusinessException.class, () -> service.dispatch(FabricDelivery, shipment, lot, input));
            assertNull(shipment.signedLotId);
            service.dispatch(FabricDelivery, shipment, lot, input);
            assertEquals(55L, shipment.signedTransferId);
            assertEquals(45L, shipment.signedLotId);
            verify(stock, times(2)).save(eq(StockKind.transfer), argThat(draft ->
                    "12".equals(draft.getValues().get("warehouseId")) && "13".equals(draft.getValues().get("targetWarehouseId"))
                    && "45".equals(draft.getLines().getFirst().getValues().get("lotId"))
                    && "8.5".equals(draft.getLines().getFirst().getValues().get("quantity"))), eq(true));
            when(policies.get(SIGN_TRANSFER)).thenReturn(false);
            when(stock.detail(StockKind.transfer, 55L)).thenReturn(java.util.Map.of("status", "DRAFT"));
            service.withdraw(FabricDelivery, shipment);
            verify(stock).require(StockKind.transfer, "query");
            verify(stock).transition(StockKind.transfer, "void", new StockUpdateDTO.Transition(55L, 0));
            routes.verify(() -> RequestUtil.requireOpenRoute("POST /openapi/stock/transfer/transitions/void"));
            assertNull(shipment.signedTransferId);
            assertNull(shipment.signedLotId);
        }
    }

    /** 加工直送独立授权 -> 按类别生成加工领料 -> 变更后的下游阻断撤签。 */
    @Test
    void processorIssueCannotBeCombinedWithTransferOrWithdrawnAfterEdit() {
        // 下游服务只做本地模拟，核对传入来源、采购批次及目标版本。
        var cooperation = mock(CooperationService.class);
        ReflectionTestUtils.setField(service, "cooperation", cooperation);
        var shipment = source();
        var lot = source();
        lot.id = 91L;
        lot.warehouseId = 19L;
        var input = new DeliveryBatchDTO.Signature(shipment.id, 1, lot.id, null, null, 30L, 31L);
        assertThrows(BusinessException.class, () -> service.dispatch(AccessoryDelivery, shipment, lot,
                new DeliveryBatchDTO.Signature(shipment.id, 1, lot.id, 20L, 22L, 30L, 31L)));
        var target = CooperationKind.accessoryissue;
        when(cooperation.authorized(CooperationKind.material, "factoryId")).thenReturn(true);
        when(cooperation.detail(CooperationKind.material, 30L)).thenReturn(java.util.Map.of("factoryId", "88"));
        when(cooperation.save(eq(target), any(), eq(true))).thenReturn("70");
        try (var routes = mockStatic(RequestUtil.class)) {
            var user = mock(RequestUser.class);
            routes.when(RequestUtil::getRequestUser).thenReturn(user);
            assertThrows(BusinessException.class, () -> service.dispatch(AccessoryDelivery, shipment, lot, input));
            when(user.getAdministratorFlag()).thenReturn(true);
            service.dispatch(AccessoryDelivery, shipment, lot, input);
            verify(cooperation).require(CooperationKind.material, "query");
            verify(cooperation).save(eq(target), argThat(draft ->
                    "30".equals(draft.getValues().get("sourceId")) && "31".equals(draft.getLines().getFirst().getValues().get("sourceLineId"))
                    && "91".equals(draft.getLines().getFirst().getValues().get("stockId"))), eq(true));
            assertEquals(70L, shipment.signedIssueId);
            assertNull(shipment.signedTransferId);
            when(cooperation.detail(target, 70L)).thenReturn(java.util.Map.of("status", "DRAFT"));
            when(cooperation.transition(eq(target), eq("void"), any(CooperationUpdateDTO.Transition.class)))
                    .thenThrow(new BusinessException("版本变化"));
            assertThrows(BusinessException.class, () -> service.withdraw(AccessoryDelivery, shipment));
            verify(cooperation).require(target, "query");
            assertEquals(70L, shipment.signedIssueId);
            assertEquals(91L, shipment.signedLotId);
        }
    }

    /** 构造一张已审送货单或关联送货的收货质检单。 */
    private SupplyRecord source() {
        var row = new SupplyRecord();
        row.id = 10L;
        row.bizDate = LocalDate.of(2026, 12, 28);
        row.batch = "DEMO-SEND-01";
        row.purchaseId = 100L;
        row.purchaseOrderId = 200L;
        row.materialId = 77L;
        row.partyId = 11L;
        row.status = "APPROVED";
        row.quantity = new BigDecimal("10");
        row.rejected = new BigDecimal("1.5");
        return row;
    }

    /** 关闭时没有任何转单或规则读取。 */
    @Test
    void flagsDefaultOffAndChildOperationsAreIndependent() {
        var keys = new DeliveryPolicies().keys();
        assertEquals(10, keys.size());
        assertTrue(keys.contains(DELIVERY_GIFT));
        assertTrue(keys.contains(SIGN_TRANSFER));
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

    /** 两张送货同页读取 -> 分别核对部分签收和足量签收 -> 撤字段查看后不读取签收行。 */
    @Test
    void signatureProgressUsesOnlyTheSelectedDeliveriesAndItsOwnFieldPermission() {
        // 汇总前先按当前页限定送货主键，无需准许读取其他仓库的入库明细。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "progress"), DeliverySignatureEntity.class);
        var signatures = mock(DeliverySignatureDao.class);
        var actual = new SupplyService(dao, null, fields, null, null, null, null, null, null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(actual, "signatureDetails", signatures);
        // 相同的实际入库量在不同单据中分开判断，一个签足，一个仍有余额。
        var first = source();
        first.id = 10L;
        first.quantity = BigDecimal.TEN;
        first.signedLotId = 11L;
        var second = source();
        second.id = 20L;
        second.quantity = BigDecimal.TEN;
        second.signedLotId = 22L;
        // 第二张分两次签足，不因首批不足而误判。
        var links = List.of(10L, 20L, 20L).stream().map(id -> {
            var item = new DeliverySignatureEntity();
            item.setDeliveryId(id);
            item.setQuantity(new BigDecimal("5"));
            return item;
        }).toList();
        when(signatures.selectList(any())).thenReturn(links);
        when(fields.canView(FabricDelivery.resource, "signed")).thenReturn(true);
        // 只有送货签收字段权时，仍应返回状态且不输出任何目标主键或数量。
        var user = mock(RequestUser.class);
        RequestUtil.setRequestUser(user);
        try {
            var rows = List.of(first, second);
            var output = List.<Map<String, Object>>of(new HashMap<>(), new HashMap<>());
            output.forEach(item -> item.put("signed", "已签收"));
            ReflectionTestUtils.invokeMethod(actual, "bindDeliveryChecks", FabricDelivery, rows, output);
            assertEquals(List.of(Map.of("signed", "部分签收"), Map.of("signed", "已签收")), output);
            // 失去字段权限时不得再次查询。
            when(fields.canView(FabricDelivery.resource, "signed")).thenReturn(false);
            output.forEach(Map::clear);
            ReflectionTestUtils.invokeMethod(actual, "bindDeliveryChecks", FabricDelivery, rows, output);
            assertTrue(output.stream().allMatch(Map::isEmpty));
            verify(signatures).selectList(any());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 生成完整框码与来源 -> 模拟扫描命中的一张整框检验单。 */
    private SupplyService.Command frame(String barcode, String source) {
        // 使用字符串主键、数量和带前导零的条码，避免浮点或数值转码。
        return new SupplyService.Command(null, null, Map.of("materialBarcode", barcode, "sourceId", source,
                "inboundMode", InboundMode.FRAME.getValue(), "binId", "8", "quantity", "4", "bizDate", "2026-12-29"), null);
    }

    /** 逆序扫码 -> 按检验单顺序加锁 -> 按原扫码顺序返回。重复、非法及混入其他方式均拒绝。 */
    @Test
    void frameReceiptsKeepScanOrderAndRejectAmbiguousInput() {
        // 两码只差一个前导零，不能合并。
        var first = frame("0021", "22");
        var next = frame("021", "3");
        var input = new DeliveryBatchDTO.Frames(List.of(first, next));
        // 条码重复、同一来源重复及越界主键都在写入前被拒绝。
        assertThrows(BusinessException.class, () -> SupplyService.frameOrder(List.of(first, frame("0021 ", "4"))));
        assertThrows(BusinessException.class, () -> SupplyService.frameOrder(List.of(first, frame("0023", "22"))));
        assertThrows(BusinessException.class, () -> SupplyService.frameOrder(List.of(frame("001", "9223372036854775808"))));
        assertThrows(BusinessException.class, () -> SupplyService.frameOrder(List.of(
                new SupplyService.Command(null, null, Map.of("inboundMode", "UNTESTED"), null))));
        // 保留真实的入口权限、顺序和来源匹配，仅模拟与普通单据共享的数据库读写边界。
        var actual = spy(new SupplyService(dao, null, fields, null, null, null, null, null, null, null, null, null, null, null, null));
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 无查看权、跨业务入口和伪造来源不能执行任何新增。
            assertThrows(BusinessException.class, () -> actual.frameReceipts(Inbound, input));
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            assertThrows(BusinessException.class, () -> actual.frameReceipts(Receipt, input));
            doReturn(List.of(new SupplyService.Option("4", "不可用"))).when(actual)
                    .inboundOptions(Inbound, "sourceId", InboundMode.FRAME, "021");
            assertThrows(BusinessException.class, () -> actual.frameReceipts(Inbound, input));
            verify(actual, never()).execute(any(), anyString(), any());
            // 第一张可转。末张输入为空、格式无效、夹带技术键或缺少新增编辑权均拒绝。
            doReturn(List.of(new SupplyService.Option("3", "021", null, "4.000"))).when(actual)
                    .inboundOptions(Inbound, "sourceId", InboundMode.FRAME, "021");
            var values = new HashMap<>(first.values());
            var changed = new SupplyService.Command(null, null, values, null);
            var modified = new DeliveryBatchDTO.Frames(List.of(changed, next));
            for (String amount : new String[] { null, " ", "0", "1e2", "4.1.1" }) {
                values.put("quantity", amount);
                assertThrows(BusinessException.class, () -> actual.frameReceipts(Inbound, modified));
            }
            values.remove("quantity");
            assertThrows(BusinessException.class, () -> actual.frameReceipts(Inbound, modified));
            values.put("quantity", "4");
            values.put("warehouseId", "77");
            assertThrows(BusinessException.class, () -> actual.frameReceipts(Inbound, modified));
            values.remove("warehouseId");
            when(fields.canView(Inbound.resource, "sourceId")).thenReturn(false, true);
            assertThrows(BusinessException.class, () -> actual.frameReceipts(Inbound, input));
            var denied = new BusinessException("无新增字段权");
            doThrow(denied).doNothing().when(fields).requireEdit(Inbound.resource + "Create", "binId");
            assertSame(denied, assertThrows(BusinessException.class, () -> actual.frameReceipts(Inbound, input)));
            verify(actual, never()).inboundOptions(Inbound, "sourceId", InboundMode.FRAME, "0021");
            // 较大主键 22 已不可见或占用，或候选余量缺失、格式错误、数量变化。
            doReturn("103").when(actual).execute(Inbound, "add", next);
            doReturn("122").when(actual).execute(Inbound, "add", first);
            doReturn(List.of()).when(actual).inboundOptions(Inbound, "sourceId", InboundMode.FRAME, "0021");
            assertThrows(BusinessException.class, () -> actual.frameReceipts(Inbound, input));
            for (String remaining : new String[] { null, " ", "无效", "4e0", "5" }) {
                doReturn(List.of(new SupplyService.Option("22", "0021", null, remaining))).when(actual)
                        .inboundOptions(Inbound, "sourceId", InboundMode.FRAME, "0021");
                assertThrows(BusinessException.class, () -> actual.frameReceipts(Inbound, input));
            }
            verify(actual, times(6)).inboundOptions(Inbound, "sourceId", InboundMode.FRAME, "0021");
            verify(actual, never()).execute(any(), anyString(), any());
            // 恢复准确候选。数据库先写小主键，响应必须和输入顺序相同。
            doReturn(List.of(new SupplyService.Option("22", "0021", null, "4"))).when(actual)
                    .inboundOptions(Inbound, "sourceId", InboundMode.FRAME, "0021");
            assertEquals(List.of("122", "103"), actual.frameReceipts(Inbound, input));
            var writes = inOrder(actual);
            writes.verify(actual).execute(Inbound, "add", next);
            writes.verify(actual).execute(Inbound, "add", first);
        } finally {
            RequestUtil.remove();
        }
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
        var suppliers = mock(PartnerSupplierAddressDao.class);
        var actual = new SupplyService(dao, suppliers, fields, null, mock(DataScopeOperations.class), resolver,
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
            assertThrows(BusinessException.class, () -> actual.requireDeliveryHistory(Receipt, receipt, true));
            when(dao.deliveryReferences(eq(false), any(), any(), eq(List.of(90L)))).thenReturn(List.of(90L));
            // 供应商身份移除后不可释放。仅停用时历史冲销允许，新增和过账仍拒绝。
            assertThrows(BusinessException.class, () -> actual.requireDeliveryHistory(Receipt, receipt, true));
            doReturn(List.of(mock(SelectOptionVO.class))).when(suppliers).suppliers(false, false, java.util.Set.of(11L));
            assertTrue(actual.requireDeliveryHistory(Receipt, receipt, true));
            assertThrows(BusinessException.class, () -> actual.requireDeliveryHistory(Receipt, receipt, false));
            delivery.batch = "OTHER";
            assertThrows(BusinessException.class, () -> actual.requireDeliveryHistory(Receipt, receipt, true));
            delivery.batch = receipt.batch;
            when(fields.canView(FabricDelivery.resource, "purchaseId")).thenReturn(false);
            assertThrows(BusinessException.class, () -> actual.requireDeliveryHistory(Receipt, receipt, true));
            // 入库反查的直接上游必须是质检单，错挂送货主键不可释放。
            when(dao.generatedDeliveryTargets(90L, "Inbound")).thenReturn(List.of(receipt.id));
            receipt.binId = 15L;
            assertThrows(BusinessException.class, () -> actual.requireDeliveryHistory(Inbound, receipt, true));
            // 没有自动事件的普通收货仍走原手工释放逻辑。
            when(dao.generatedDeliveryTargets(90L, "Receipt")).thenReturn(List.of());
            assertFalse(actual.requireDeliveryHistory(Receipt, receipt, true));
            // 来料质检源的自动入库也要逐级复核，撤掉送货权限后不可单独过账或改工作簿。
            assertTrue(Inbound.verifyExtensions() && Receipt.verifyExtensions());
            receipt.kind = Receipt.name();
            var quality = source();
            quality.kind = Quality.name();
            quality.id = 14L;
            quality.sourceId = receipt.id;
            var inbound = source();
            inbound.id = 16L;
            inbound.binId = 15L;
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
            assertThrows(BusinessException.class, () -> actual.requireDeliveryHistory(Inbound, inbound, true));
            when(fields.canView(FabricDelivery.resource, "purchaseId")).thenReturn(true);
            assertTrue(actual.requireDeliveryHistory(Inbound, inbound, true));
            // 取消库位或仓库档案字段授权，禁止通过级联动作释放库存。
            when(fields.canView(Inbound.resource, "binId")).thenReturn(false);
            assertThrows(BusinessException.class, () -> actual.requireDeliveryHistory(Inbound, inbound, true));
            when(fields.canView(Inbound.resource, "binId")).thenReturn(true);
            when(fields.canView("basicWarehouse", "code")).thenReturn(false);
            assertThrows(BusinessException.class, () -> actual.requireDeliveryHistory(Inbound, inbound, true));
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

    /** 送货候选按采购上限及已用直收、转收数量一起计算，停用供应商和撤权后不再出候选。 */
    @Test
    void receiptOptionsRespectCurrentPurchaseCapAndSupplierVisibility() {
        var orders = mock(TradeOrderDao.class);
        var lines = mock(OrderLineDao.class);
        var items = mock(MaterialItemDao.class);
        var suppliers = mock(PartnerSupplierAddressDao.class);
        var actual = new SupplyService(dao, suppliers, fields, null, mock(DataScopeOperations.class), null,
                orders, lines, null, null, null, items, null, null, null);
        ReflectionTestUtils.setField(actual, "deliveryAutomation", service);
        // 原采购 100，直接收货 90，历史超数送货 30 已转收 5。
        var header = new TradeOrderEntity();
        header.setId(200L);
        header.setPartyId(11L);
        header.setKind("FABRIC_PURCHASE");
        var line = new OrderLineEntity();
        line.setId(100L);
        line.setOrderId(200L);
        line.setItemId(77L);
        line.setQuantity(new BigDecimal("100"));
        var delivery = source();
        delivery.purchaseOrderId = header.getId();
        delivery.quantity = new BigDecimal("30");
        var direct = source();
        direct.kind = Receipt.name();
        direct.quantity = new BigDecimal("90");
        var converted = source();
        converted.kind = Receipt.name();
        converted.sourceId = delivery.id;
        converted.quantity = new BigDecimal("5");
        when(orders.selectById(200L)).thenReturn(header);
        doReturn(new Page<TradeOrderEntity>(1, 1).setRecords(List.of(header))).when(orders).selectPage(any(), any());
        when(lines.selectById(100L)).thenReturn(line);
        when(lines.selectList(any())).thenReturn(List.of(line));
        doReturn(new Page<MaterialItemEntity>(1, 1).setRecords(List.of(new MaterialItemEntity())))
                .when(items).selectPage(any(), any());
        doReturn(List.of(mock(SelectOptionVO.class))).when(suppliers).suppliers(eq(false), eq(true), any());
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(dao.selectList(any())).thenReturn(List.of(delivery));
        when(dao.reservations(100L)).thenReturn(List.of(direct, converted));
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            when(policies.get(OVERAGE)).thenReturn(false);
            assertEquals("5", actual.options(Receipt, "sourceId", 100L, null).getFirst().remaining());
            // 超数放宽到 150 时，仍不能超过送货自身的 25。
            var rule = new MaterialOverageControlEntity();
            rule.setSuperNumberType(1);
            rule.setControlType(1);
            rule.setOverQty(new BigDecimal("50"));
            when(dao.deliveryRule(100L)).thenReturn(rule);
            when(policies.get(OVERAGE)).thenReturn(true);
            assertEquals("25", actual.options(Receipt, "sourceId", 100L, null).getFirst().remaining());
            when(policies.get(OVERAGE)).thenReturn(false);
            direct.quantity = new BigDecimal("95");
            assertTrue(actual.options(Receipt, "sourceId", 100L, null).isEmpty());
            direct.quantity = BigDecimal.ZERO;
            when(fields.canView("partnerSupplier", "name")).thenReturn(false);
            assertTrue(actual.options(Receipt, "sourceId", 100L, null).isEmpty());
            when(fields.canView("partnerSupplier", "name")).thenReturn(true);
            when(suppliers.suppliers(eq(false), eq(true), any())).thenReturn(List.of());
            assertTrue(actual.options(Receipt, "sourceId", 100L, null).isEmpty());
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

    /** 送货绑定用料 -> 先拒绝越权、缺配码 -> 自动收货精确传递原订单、用料及配码。 */
    @Test
    void receiptCopiesOnlyVisibleAllocatedDemand() {
        when(policies.get(RECEIPT)).thenReturn(true);
        when(policies.get(RECEIPT_APPROVE)).thenReturn(false);
        when(policies.get(WAREHOUSE)).thenReturn(21L);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var delivered = source();
        delivered.bomId = 13L;
        delivered.orderId = 12L;
        delivered.styleLineId = null;
        assertThrows(BusinessException.class, () -> service.afterApproval(FabricDelivery, delivered, supply));
        delivered.styleLineId = 14L;
        when(fields.canView(FabricDelivery.resource, "demand")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.afterApproval(FabricDelivery, delivered, supply));
        verifyNoInteractions(supply);
        when(fields.canView(FabricDelivery.resource, "demand")).thenReturn(true);
        var expected = new SupplyService.Command(null, null, Map.of("sourceId", "10", "purchaseId", "100",
                "bizDate", "2026-12-28", "warehouseId", "21", "batch", "DEMO-SEND-01", "quantity", "10",
                "demand", "12/13/14"), null);
        when(supply.createFromDelivery(FabricDelivery, Receipt, expected)).thenReturn("90");
        service.afterApproval(FabricDelivery, delivered, supply);
        verify(supply).createFromDelivery(FabricDelivery, Receipt, expected);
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

    /** 只有原检验上的采购、物料及批次均可见时，才能创建入库草稿。 */
    @Test
    void generatedDraftRequiresOriginalInspectionFields() {
        var row = source();
        when(supply.verifyDeliveredReceipt(row)).thenReturn(true);
        when(policies.get(INBOUND)).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        for (var kind : List.of(Quality, FabricQuality, AccessoryQuality)) {
            for (var key : List.of("purchaseId", "materialId", "batch")) {
                when(fields.canView(kind.resource, key)).thenReturn(false);
                assertThrows(BusinessException.class, () -> service.afterApproval(kind, row, supply));
                when(fields.canView(kind.resource, key)).thenReturn(true);
            }
        }
        verify(policies, never()).get(BIN);
        verify(supply, never()).createFromDelivery(any(), any(), any());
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
        child.purchaseOrderId = 89L;
        assertFalse(DeliveryAutomationService.unchanged(original, child, Inbound));
        child.purchaseOrderId = original.purchaseOrderId;
        child.partyId = 58L;
        assertFalse(DeliveryAutomationService.unchanged(original, child, Inbound));
        child.partyId = original.partyId;
        child.sourceId = 77L;
        assertFalse(DeliveryAutomationService.unchanged(original, child, Inbound));
    }

    /** 按系统生成事件查找目标，核对当前字段权限，草稿作废、过账冲销，人工修改和重复下游拒绝。 */
    @Test
    void cascadeChecksFieldsBeforeComparingAndDispatchesOriginalVersion() {
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        var actual = spy(new SupplyService(dao, null, fields, null, mock(DataScopeOperations.class), resolver,
                null, null, null, null, null, null, null, null, null));
        ReflectionTestUtils.setField(actual, "automation", policies);
        doReturn("20").when(actual).execute(any(), anyString(), any());
        var parent = source();
        var child = source();
        child.id = 20L;
        child.sourceId = parent.id;
        child.kind = Receipt.name();
        child.warehouseId = 40L;
        child.status = "DRAFT";
        child.version = 0;
        when(dao.generatedDeliveryTargets(parent.id, Receipt.name())).thenReturn(List.of(child.id));
        when(dao.lock(child.id)).thenReturn(child.id);
        doReturn(new Page<SupplyRecord>(1, 1).setRecords(List.of(child))).when(dao).selectPage(any(), any());
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            Runnable undoDelivery = () -> ReflectionTestUtils.invokeMethod(actual, "reverseGeneratedDelivery", FabricDelivery, parent);
            when(policies.get(RECEIPT)).thenReturn(false);
            undoDelivery.run();
            verifyNoInteractions(dao);
            when(policies.get(RECEIPT)).thenReturn(true);
            undoDelivery.run();
            verify(actual).execute(Receipt, "void", new SupplyService.Command(child.id, 0, null, null));
            // 已编辑草稿不能按未编辑的原版本处理。
            child.version = 1;
            assertThrows(BusinessException.class, undoDelivery::run);
            child.status = "APPROVED";
            undoDelivery.run();
            verify(actual).execute(Receipt, "reverse", new SupplyService.Command(child.id, 1, null, null));
            // 检验自动入库要按原质量单字段权限核对，不以入库权限替代。
            parent.warehouseId = child.warehouseId;
            child.kind = Inbound.name();
            child.status = "POSTED";
            child.version = 2;
            child.quantity = new BigDecimal("8.5");
            when(policies.get(INBOUND)).thenReturn(true);
            when(dao.generatedDeliveryTargets(parent.id, Inbound.name())).thenReturn(List.of(child.id));
            Runnable undoQuality = () -> ReflectionTestUtils.invokeMethod(actual, "reverseGeneratedDelivery", FabricQuality, parent);
            when(fields.canView(FabricQuality.resource, "accepted")).thenReturn(false);
            assertThrows(BusinessException.class, undoQuality::run);
            when(fields.canView(FabricQuality.resource, "accepted")).thenReturn(true);
            when(fields.canView(Inbound.resource, "bizDate")).thenReturn(false);
            assertThrows(BusinessException.class, undoQuality::run);
            when(fields.canView(Inbound.resource, "bizDate")).thenReturn(true);
            undoQuality.run();
            verify(actual).execute(Inbound, "reverse", new SupplyService.Command(child.id, 2, null, null));
            when(dao.generatedDeliveryTargets(parent.id, Inbound.name())).thenReturn(List.of(child.id, 30L));
            assertThrows(BusinessException.class, undoQuality::run);
            verify(actual, times(3)).execute(any(), anyString(), any());
        } finally {
            RequestUtil.remove();
        }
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
