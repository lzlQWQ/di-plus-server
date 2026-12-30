package com.diluxue.diplus.boot.module.business.mps.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsQueryDTO;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cost.dao.MpsCostDao;
import com.diluxue.diplus.boot.module.business.cost.service.MpsCostPolicies;
import com.diluxue.diplus.boot.module.business.cost.service.MpsCostService;
import com.diluxue.diplus.boot.module.business.finished.dao.FinishedInspectionDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsOrderDao;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsUpdateDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.ObjectProvider;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 验证撤权后不再展示派生结果，及浏览权不可用于转单。 */
@ExtendWith(MockitoExtension.class)
class MpsPermissionTest {
    @Mock FieldAccess fields;
    @Mock NoticeDao notices;
    @Mock SupplyDao supplies;
    @Mock StockLineDao stock;
    @Mock CooperationDocumentDao cooperation;
    @Mock MpsCostDao costs;
    @Mock MpsAudit audit;
    @Mock PageDesignService design;
    @Mock AutomationService automation;
    @Mock ObjectProvider<MpsCostService> costService;
    @Mock FinishedInspectionDao inspections;
    @Mock TradeOrderDao production;
    @Mock MpsOrderDao orders;
    @Mock MpsLineDao lines;
    @Mock ProductItemDao styles;
    /** 范围组合使用真实逻辑，避免将本人关联范围误用为执行权限。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    @Spy DataScopeOperations scopes = new DataScopeOperations(resolver);
    @InjectMocks MpsService service;

    /** 初始化实体字段元数据 -> 允许不连接数据库时解析受控查询的投影和筛选列。 */
    @BeforeAll static void metadata() {
        for (var type : List.of(TradeOrderEntity.class, MpsOrder.class, MpsLine.class, ProductItemEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                // 不改动其他测试已登记的元数据。
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            }
        }
    }

    private static UserPermission permissions(String... permissions) {
        var auth = mock(UserPermission.class);
        when(auth.getPermissionList()).thenReturn(List.of(permissions));
        return auth;
    }

    @Test
    void draftEditingAndDispatchRequireDifferentGrants() {
        var rights = permissions("mps:order:query","mps:order:update","mps:order:add","order:productionorder:query","product:item:query");
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView(anyString(),anyString())).thenReturn(true);
            assertTrue(service.extensionWritable());
            assertThrows(BusinessException.class,() -> service.options(null,null));
            when(fields.canView("productionOrderLine","itemId")).thenReturn(false);
            assertFalse(service.extensionWritable());
        }
    }

    @Test
    void onlyAuthorizedColorIssuePreviewIncludesSourceColorCode() {
        var rights = permissions("product:item:query", "mps:order:batch", "mps:order:color");
        var regular = permissions("product:item:query", "mps:order:batch");
        var row = new OrderLineEntity();
        row.setId(1L);
        row.setItemId(2L);
        row.setItemCode("KH-1");
        row.setQuantity(BigDecimal.TEN);
        row.setColor("藏青");
        row.setColorCode("NV");
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(regular);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            assertFalse(service.previewLines(List.of(row), Map.of(), null).getFirst().containsKey("colorCode"));
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            var preview = service.previewLines(List.of(row), Map.of(1L, BigDecimal.ONE), null).getFirst();
            assertEquals("NV", preview.get("colorCode"));
            assertEquals("9", preview.get("available"));
            assertFalse(service.previewLines(List.of(row), Map.of(), 7L).getFirst().containsKey("colorCode"));
            row.setColorCode(null);
            assertEquals("", service.previewLines(List.of(row), Map.of(), null).getFirst().get("colorCode"));
            row.setColorCode("NV");
            when(fields.canView("mpsOrder", "color")).thenReturn(false);
            var hidden = service.previewLines(List.of(row), Map.of(), null).getFirst();
            assertFalse(hidden.containsKey("color"));
            assertFalse(hidden.containsKey("colorCode"));
            when(fields.canView("mpsOrder", "color")).thenReturn(true);
            when(fields.canView("productionOrderLine", "colorCode")).thenReturn(false);
            assertFalse(service.previewLines(List.of(row), Map.of(), null).getFirst().containsKey("colorCode"));
        }
    }

    @Test
    void orderQuantityAndOperationPriceAreProtectedAtSource() {
        var rights = permissions("product:item:query","process:operation:query");
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView(anyString(),anyString())).thenReturn(true);
            assertTrue(service.authorized("price"));
            assertTrue(service.authorized("totalQuantity"));
            assertTrue(service.authorized("requiredQty"));
            when(fields.canView("productionOrderLine","quantity")).thenReturn(false);
            when(fields.canView("processOperation","price")).thenReturn(false);
            for (var key : List.of("price","available","used","totalQuantity","requiredQty")) assertFalse(service.authorized(key));
            assertTrue(service.authorized("operationName"));
        }
    }

    /** 复核单号映射、中文状态、稳定次序以及数量来源撤权，拒绝重复和非列表字段。 */
    @Test
    void headersOnlyUseAuthorizedDisplayColumnsAndBoundValues() {
        var query = new MpsQueryDTO();
        var filter = new PageParam.HeaderFilter();
        filter.setField("productionNo");
        filter.setValue("SC_01%");
        var status = new PageParam.HeaderFilter();
        status.setField("status");
        status.setValue("已结案");
        query.setHeaderFilters(List.of(filter, status));
        var sort = new PageParam.HeaderSort();
        sort.setField("totalQuantity");
        sort.setAsc(true);
        query.setHeaderSort(sort);
        var rights = permissions("product:item:query","order:productionorder:query");
        try (var current = mockStatic(FieldAccess.class); var request = mockStatic(RequestUtil.class)) {
            current.when(FieldAccess::current).thenReturn(fields);
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            var wrapper = Wrappers.lambdaQuery(MpsOrder.class);
            query.applyHeaders(wrapper, service::authorized);
            var sql = wrapper.getSqlSegment();
            assertTrue(sql.contains("p.order_no") && sql.contains("p.deleted = 0") && sql.contains("已结案"));
            assertFalse(sql.contains("SC_01%"));
            assertTrue(wrapper.getParamNameValuePairs().containsValue("%SC\\_01\\%%"));
            assertTrue(sql.contains("ORDER BY total_quantity ASC,create_time DESC,id DESC"), sql);
            verify(fields, atLeastOnce()).canView("mpsOrder","productionId");
            when(fields.canView("productionOrderLine","quantity")).thenReturn(false);
            assertThrows(BusinessException.class, () -> query.applyHeaders(Wrappers.lambdaQuery(MpsOrder.class),service::authorized));
            query.setHeaderSort(null);
            when(fields.canView("mpsOrder","status")).thenReturn(false);
            assertThrows(BusinessException.class, () -> query.applyHeaders(Wrappers.lambdaQuery(MpsOrder.class),service::authorized));
            query.setHeaderFilters(List.of(filter,filter));
            assertThrows(BusinessException.class, () -> query.applyHeaders(Wrappers.lambdaQuery(MpsOrder.class),service::authorized));
            filter.setField("productionId");
            query.setHeaderFilters(List.of(filter));
            assertThrows(BusinessException.class, () -> query.applyHeaders(Wrappers.lambdaQuery(MpsOrder.class),service::authorized));
        }
    }

    @Test
    void stepWorkbookRejectsUnknownOrInaccessibleSectionsBeforeLoadingData() {
        var rights = permissions("mps:order:query", "mps:order:export", "mps:order:import",
                "order:productionorder:query", "product:item:query", "process:operation:query");
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            assertTrue(service.authorized("steps"));
            assertThrows(BusinessException.class, () -> service.rowWorkbook(7L, "routes", false));
            when(fields.canView("processOperation", "checkState")).thenReturn(false);
            assertFalse(service.authorized("steps"));
            assertThrows(BusinessException.class, () -> service.rowWorkbook(7L, "steps", true));
            assertThrows(BusinessException.class, () -> service.rowWorkbook(7L, "steps", false));
            verifyNoInteractions(orders, lines, production);
        }
    }

    /** 模拟生产单同步 -> 手工逆向被拒 -> 原单撤销只恢复本次联动制单。 */
    @Test
    void onlyLinkedProductionMayReopenItsOwnMps() {
        // 用原结案权和独立同步权，按真实数据范围生成持久化条件。
        var rights = permissions("mps:order:query", "order:productionorder:query", "product:item:query",
                "mps:order:close", "mps:order:reopen", "mps:order:syncClose");
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of()));
            // 从真实状态机验证关联标志和逆向约束。
            var mps = spy(service);
            var doc = new MpsOrder();
            doc.id = 5L;
            doc.productionId = 17L;
            doc.version = 3;
            doc.status = MpsService.APPROVED;
            doReturn(doc).when(mps).get(5L, true);
            when(orders.selectList(any())).thenReturn(List.of(doc));
            when(orders.update(eq(doc), any())).thenReturn(1);
            when(automation.get(MpsCostPolicies.COLLECT)).thenReturn(false);
            // 先结案，随后分别模拟手动撤销和越界订单撤销。
            mps.syncCloseOnOrder(17L, true);
            assertTrue(doc.closedByProduction);
            assertEquals(MpsService.CLOSED, doc.status);
            assertThrows(BusinessException.class, () -> mps.transition("reopen", new MpsUpdateDTO.Transition(5L, 3)));
            assertThrows(BusinessException.class, () -> mps.syncCloseOnOrder(18L, false));
            // 只有原订单可撤销其联动结案。
            mps.syncCloseOnOrder(17L, false);
            assertEquals(MpsService.APPROVED, doc.status);
            assertFalse(doc.closedByProduction);
            mps.transition("close", new MpsUpdateDTO.Transition(5L, 3));
            assertThrows(BusinessException.class, () -> mps.syncCloseOnOrder(17L, false));
            verify(orders, times(3)).update(eq(doc), any());
            verify(design).notifySuccess("mpsOrder", "close", List.of(5L));
            verify(design).notifySuccess("mpsOrder", "reopen", List.of(5L));
        }
    }

    /** 分别撤销批量、审核和整单导入权 -> 禁止触及数据库。 */
    @Test
    void existingDynamicImportAndOrdinaryTransferDoNotAuthorizeNewOperations() {
        // 原有导入和普通转单权限不能推演新动作权限。
        var rights = permissions("mps:order:query", "order:productionorder:query", "product:item:query",
                "mps:order:add", "mps:order:transfer", "order:productionorder:transfer", "mps:order:import");
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            var input = new MpsUpdateDTO.Batch(List.of(new MpsUpdateDTO.Transition(5L, 1)), true, true, null);
            assertThrows(BusinessException.class, () -> service.createBatch(input));
            assertThrows(BusinessException.class, service::requireImport);
            verifyNoInteractions(production, orders, lines);
        }
    }

    /** 关闭开关直接结案 -> 撤销结案保留成本 -> 启用后归集报错中止制单流转。 */
    @Test
    void collectOnlyOnEnabledCloseAndRejectFailureBeforeWriting() {
        var rights = permissions("mps:order:query", "order:productionorder:query", "product:item:query",
                "mps:order:close", "mps:order:reopen");
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of()));
            var mps = spy(service);
            var doc = new MpsOrder();
            doc.id = 5L;
            doc.version = 3;
            doc.status = MpsService.APPROVED;
            doReturn(doc).when(mps).get(5L, true);
            when(orders.update(eq(doc), any())).thenReturn(1);
            when(automation.get(MpsCostPolicies.COLLECT)).thenReturn(false, true);
            var input = new MpsUpdateDTO.Transition(5L, 3);
            // 先在默认设置下结案、重新打开。此时无需成本权限。
            mps.transition("close", input);
            assertEquals(MpsService.CLOSED, doc.status);
            mps.transition("reopen", input);
            assertEquals(MpsService.APPROVED, doc.status);
            verifyNoInteractions(costService, costs);
            // 模拟公司启用后缺少可归集的费用，不能写入成功状态及审计。
            var target = mock(MpsCostService.class);
            when(costService.getObject()).thenReturn(target);
            doThrow(BusinessException.class).when(target).collectOnClose(5L, 3);
            assertThrows(BusinessException.class, () -> mps.transition("close", input));
            assertEquals(MpsService.APPROVED, doc.status);
            verify(orders, times(2)).update(eq(doc), any());
            verify(audit).record(doc, "close", MpsService.APPROVED);
            verify(audit).record(doc, "reopen", MpsService.CLOSED);
        }
    }

    @Test
    void readRightsNeverAuthorizeTransitionsOrUnregisteredActions() {
        var rights = permissions("mps:order:query");
        var input = new MpsUpdateDTO.Transition(1L,0);
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            for (var op : MpsService.TRANSITIONS)
                assertThrows(BusinessException.class,() -> service.transition(op,input));
            assertThrows(BusinessException.class,() -> service.transition("post",input));
        }
    }

    /** 订单刷新同时需要接收权限、需求量来源和完整制单范围，缺一项不得部分成功。 */
    @Test
    void refreshMaterialsRequiresIndependentGrantAndWholeOrderScope() {
        var source = new TradeOrderEntity();
        source.setId(21L);
        try (var request = mockStatic(RequestUtil.class)) {
            var rights = permissions("mps:order:query", "mps:order:update", "order:productionorder:query", "product:item:query");
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            assertThrows(BusinessException.class, () -> service.refreshMaterials(source));
            var full = permissions("mps:order:query", "mps:order:update", "mps:order:refreshBom",
                    "order:productionorder:query", "product:item:query");
            request.when(RequestUtil::getUserPermission).thenReturn(full);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canView("productionOrderBom", "lossRate")).thenReturn(false, true);
            assertThrows(BusinessException.class, () -> service.refreshMaterials(source));
            verifyNoInteractions(orders);
            when(orders.selectCount(any())).thenReturn(0L, 2L);
            assertEquals(0, service.refreshMaterials(source));
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of()));
            when(orders.selectList(any())).thenReturn(List.of(new MpsOrder()));
            assertThrows(BusinessException.class, () -> service.refreshMaterials(source));
            verifyNoInteractions(audit, lines, design);
        }
    }

    /** 分别模拟未删除的有效占用和已作废引用 -> 校验撤审、删除及历史保护。 */
    @Test void downstreamReferencesBlockReversalAndPreserveHistory() {
        org.springframework.test.util.ReflectionTestUtils.setField(service, "cutting",
                mock(com.diluxue.diplus.boot.module.business.cutting.service.CuttingService.class));
        // 每类占用单独命中，多个域不能只校验其中之一。
        when(notices.inUseByMps(1L, false)).thenReturn(true);
        when(supplies.inUseByMps(2L, false)).thenReturn(true);
        when(cooperation.inUseByMps(3L, false)).thenReturn(true);
        when(stock.inUseByMps(4L, false)).thenReturn(true);
        when(costs.inUseByMps(5L, false)).thenReturn(true);
        when(inspections.inUseByMps(7L, false)).thenReturn(true);
        for (Long id : List.of(1L, 2L, 3L, 4L, 5L, 7L)) {
            // 统一拦截，不能泄露其他部门的占用记录。
            assertThrows(BusinessException.class, () -> service.requireUnused(id, false));
        }
        // 仅有历史行时允许反审；不允许删除来源。
        assertDoesNotThrow(() -> service.requireUnused(6L, false));
        when(supplies.inUseByMps(6L, true)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.requireUnused(6L, true));
        // 已作废的检验单保留技术资料来源，允许制单反审但禁止删除。
        assertDoesNotThrow(() -> service.requireUnused(8L, false));
        when(inspections.inUseByMps(8L, true)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.requireUnused(8L, true));
    }

    @Test void reverseHintDistinguishesHiddenFromDisabledAndNeverCachesWriteAccess() {
        var queryOnly = permissions("mps:order:query");
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(queryOnly);
            assertNull(service.reverseOrderEnabled());
            verifyNoInteractions(automation);
            var reverse = permissions("mps:order:query", "mps:order:reverseOrder",
                    "mps:order:add", "mps:order:transfer", "mps:order:approve", "product:item:query",
                    "customer:archive:query", "order:productionorder:query", "order:productionorder:add",
                    "order:productionorder:transfer", "order:productionorder:approve");
            request.when(RequestUtil::getUserPermission).thenReturn(reverse);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canEdit(anyString(), anyString())).thenReturn(true);
            when(automation.get(MpsPolicies.REVERSE)).thenReturn(false, true, false);
            assertEquals(Boolean.FALSE, service.reverseOrderEnabled());
            assertEquals(Boolean.TRUE, service.reverseOrderEnabled());
            assertThrows(BusinessException.class, () -> service.prepareReverse(81L, "PO-1"));
            when(fields.canEdit("productionOrderCreate", "partyId")).thenReturn(false);
            assertNull(service.reverseOrderEnabled());
            verify(automation, times(3)).get(MpsPolicies.REVERSE);
            verifyNoInteractions(production);
        }
    }

    /** 任一必要查看或新建字段丢失，均不得通过列表或直提获知开关及外部单号。 */
    @Test void reverseRequiresEveryMandatoryFieldBeforeReadingCompanySetting() {
        var grants = permissions("mps:order:query", "mps:order:reverseOrder", "mps:order:add", "mps:order:transfer",
                "mps:order:approve", "product:item:query", "customer:archive:query", "order:productionorder:query",
                "order:productionorder:add", "order:productionorder:transfer", "order:productionorder:approve");
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(grants);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canEdit(anyString(), anyString())).thenReturn(true);
            // 单字段撤权，其他条件维持满足，避免多个缺口互相遮蔽。
            var denied = Map.of(
                    "mpsOrder", List.of("productionId", "status", "available", "used", "orderQuantity", "date",
                            "dueDate", "lines", "productionLineId", "quantity"),
                    "mpsOrderCreate", List.of("productionId", "date", "dueDate", "lines", "productionLineId", "quantity"),
                    "productionOrder", List.of("partyId", "externalNo", "orderDate", "deliveryDate", "lines"),
                    "productionOrderCreate", List.of("partyId", "externalNo", "orderDate", "deliveryDate", "lines"),
                    "productionOrderLine", List.of("itemId", "quantity"),
                    "productItem", List.of("code", "name"),
                    "productionOrderLineCreate", List.of("itemId", "quantity"));
            denied.forEach((resource, keys) -> keys.forEach(key -> {
                boolean edit = resource.endsWith("Create");
                if (edit) when(fields.canEdit(resource, key)).thenReturn(false);
                else when(fields.canView(resource, key)).thenReturn(false);
                assertNull(service.reverseOrderEnabled(), resource + "." + key);
                assertThrows(BusinessException.class, () -> service.prepareReverse(81L, "PO-1"), resource + "." + key);
                if (edit) when(fields.canEdit(resource, key)).thenReturn(true);
                else when(fields.canView(resource, key)).thenReturn(true);
            }));
            // 建单选择器至少能显示一种已授权的款号标签。
            when(fields.canView("productionOrderLine", "itemCode")).thenReturn(false);
            when(fields.canView("productionOrderLine", "itemName")).thenReturn(false);
            assertNull(service.reverseOrderEnabled());
            assertThrows(BusinessException.class, () -> service.prepareReverse(81L, "PO-1"));
            when(fields.canView("productionOrderLine", "itemName")).thenReturn(true);
            // 入口检查允许，但最后的开放路由进一步撤回明细填写权。
            request.when(() -> RequestUtil.requireOpenRoute("POST /openapi/mps/order/transitions/approve")).thenAnswer(call -> {
                when(fields.canEdit("productionOrderLineCreate", "quantity")).thenReturn(false);
                return null;
            });
            assertThrows(BusinessException.class, () -> service.prepareReverse(81L, "PO-2"));
            request.verify(() -> RequestUtil.requireOpenRoute("POST /openapi/mps/order/transitions/approve"));
            verifyNoInteractions(automation, production, orders);
        }
    }

    @Test void reverseChecksSeparateApprovalsSwitchAndDuplicateBeforeIssuing() {
        var grants = permissions("mps:order:query", "mps:order:reverseOrder", "mps:order:add", "mps:order:transfer",
                "mps:order:approve", "product:item:query", "customer:archive:query", "order:productionorder:query",
                "order:productionorder:add", "order:productionorder:transfer", "order:productionorder:approve");
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(grants);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canEdit(anyString(), anyString())).thenReturn(true);
            when(automation.get(MpsPolicies.REVERSE)).thenReturn(false, true);
            assertThrows(BusinessException.class, () -> service.prepareReverse(81L, "PO-1"));
            assertThrows(BusinessException.class, () -> service.prepareReverse(81L, " "));
            verifyNoInteractions(production);
            when(production.selectCount(any())).thenReturn(1L, 0L);
            assertThrows(BusinessException.class, () -> service.prepareReverse(81L, "PO-1"));
            assertDoesNotThrow(() -> service.prepareReverse(81L, "PO-2"));
            when(fields.canEdit("productionOrderCreate", "externalNo")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.prepareReverse(81L, "PO-3"));
            verifyNoInteractions(orders);
        }
    }

    /** 撤销来源数量查看权 -> 候选与直接提交均在查询前中止。 */
    @Test void revokedQuantityStopsChooserAndExecution() {
        // 原角色仍有全部来源查询权。
        var rights = permissions("mps:order:query", "order:productionorder:query", "product:item:query");
        try (var request = mockStatic(RequestUtil.class)) {
            // 只收回生产单配码件数。
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canView("productionOrderLine", "quantity")).thenReturn(false);
            // 隐藏选择器后直接提交行键也不得占用。
            assertThrows(BusinessException.class, () -> service.executions(8L, null, null));
            assertThrows(BusinessException.class, () -> service.executionLine(2L, 9L, true));
            verifyNoInteractions(orders, lines, production);
        }
    }

    /** 逐项撤权 -> 验证空值键消失、长 ID 无损以及整单款号来源裁剪。 */
    @Test void executionCandidatesCheckSourceFieldsAndStyleScope() throws Exception {
        // 未额外授予工价、工序、BOM 等权限。
        var rights = permissions("mps:order:query", "order:productionorder:query", "product:item:query");
        try (var request = mockStatic(RequestUtil.class)) {
            // 切断颜色查看来源，并明确只允许原部门与本人范围。
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canView("productItem", "colors")).thenReturn(false);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of()));
            // 有权可用制单来自生产单 8。
            var doc = new MpsOrder();
            doc.id = 11L;
            doc.productionId = 8L;
            doc.number = "ZD-1";
            // 生产单标识与件数用于执行核验，非价格等敏感信息。
            var parent = new TradeOrderEntity();
            parent.setId(8L);
            parent.setOrderNo("MO-8");
            // 通过大于 JavaScript 安全范围的主键验证实际返回值。
            var row = new MpsLine();
            row.id = 9007199254740993L;
            row.productionLineId = 9L;
            row.orderId = 11L;
            row.itemId = 4L;
            row.color = "不应回传";
            row.quantity = new BigDecimal("10.00000000");
            // 二次查询时收回款号记录范围。
            var item = new ProductItemEntity();
            item.setId(4L);
            when(orders.selectPage(any(), any())).thenReturn(new Page<MpsOrder>().setRecords(List.of(doc)));
            when(production.selectList(any())).thenReturn(List.of(parent));
            when(lines.selectList(any())).thenReturn(List.of(row));
            when(styles.selectList(any())).thenReturn(List.of(item)).thenReturn(List.of());
            // 核对实际 JSON，确认隐藏颜色字段不会只返回 null 键。
            var result = service.executions(8L, "ZD", 9L).getFirst();
            assertEquals("9007199254740993", result.lines().getFirst().id());
            assertEquals("10", result.lines().getFirst().quantity());
            assertFalse(new ObjectMapper().writeValueAsString(result).contains("color"));
            assertTrue(service.executions(8L, null, 9L).isEmpty());
            verify(resolver, never()).read(any());
        }
    }

    /** 锁后核验 -> 仅允许当前制单中真实匹配的生产行，不接受错单、被换行或已反审的制单。 */
    @Test void executionUsesCurrentApprovedOrderAndMatchingRow() {
        // 先授权必要的来源读取。
        var rights = permissions("mps:order:query", "order:productionorder:query", "product:item:query");
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of()));
            // 同一组单头、款号和来源行用于对照。
            var doc = new MpsOrder();
            doc.id = 11L;
            doc.productionId = 8L;
            doc.status = MpsService.APPROVED;
            // 只下达生产行 9，禁止对其他生产行复用。
            var row = new MpsLine();
            row.id = 12L;
            row.orderId = 11L;
            row.itemId = 4L;
            row.productionLineId = 9L;
            // 当前款号在原范围内。
            var item = new ProductItemEntity();
            item.setId(4L);
            when(orders.selectOne(any())).thenReturn(doc);
            when(production.selectOne(any())).thenReturn(new TradeOrderEntity());
            when(lines.selectOne(any())).thenReturn(row);
            when(lines.selectList(any())).thenReturn(List.of(row));
            when(styles.selectList(any())).thenReturn(List.of(item));
            // 模拟初查已命中，锁后重查时行或单不再匹配。
            assertEquals(12L, service.executionLine(12L, 9L, true).id);
            assertThrows(BusinessException.class, () -> service.executionLine(12L, 10L, true));
            assertThrows(BusinessException.class, () -> service.execution(11L, 7L, true));
            doc.status = MpsService.DRAFT;
            assertThrows(BusinessException.class, () -> service.executionLine(12L, 9L, true));
        }
    }
}
