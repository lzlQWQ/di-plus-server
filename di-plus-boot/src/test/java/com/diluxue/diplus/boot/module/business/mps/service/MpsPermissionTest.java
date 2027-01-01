package com.diluxue.diplus.boot.module.business.mps.service;

import java.time.LocalDate;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsData;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.ProductionBomDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSizeDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import org.springframework.test.util.ReflectionTestUtils;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsQueryDTO;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cost.dao.MpsCostDao;
import com.diluxue.diplus.boot.module.business.cost.service.MpsCostPolicies;
import com.diluxue.diplus.boot.module.business.cost.service.MpsCostService;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingPolicies;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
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
import java.util.LinkedHashMap;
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
    @Mock OrderLineDao sourceLines;
    @Mock ProductionBomDao boms;
    @Mock ProductItemColorDao colors;
    @Mock ProductItemSizeDao sizes;
    @Mock MaterialItemDao materials;
    @Mock ProductItemDao styles;
    /** 范围组合使用真实逻辑，避免将本人关联范围误用为执行权限。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    @Spy DataScopeOperations scopes = new DataScopeOperations(resolver);
    @InjectMocks MpsService service;

    /** 初始化实体字段元数据 -> 允许不连接数据库时解析受控查询的投影和筛选列。 */
    @BeforeAll static void metadata() {
        for (var type : List.of(TradeOrderEntity.class, MpsOrder.class, MpsLine.class, ProductItemEntity.class,
                OrderLineEntity.class, ProductionBomEntity.class, ProductItemColorEntity.class, ProductItemSizeEntity.class,
                MaterialItemEntity.class)) {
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

    /** 同款两行以真实主键、颜色、尺码和 PO 定位，部分下达或替换任一配码都必须拒绝。 */
    @Test
    void salesAdjustmentRequiresExactlyOneCompleteAllocationPerProductionLine() {
        var doc = new MpsOrder();
        doc.id = 8L;
        doc.productionId = 7L;
        doc.totalQuantity = new BigDecimal("15");
        var first = productionLine(11L, "黑", "A", "10");
        var second = productionLine(12L, "白", "B", "5");
        var source = Map.of(11L, productionLine(11L, "黑", "A", "13"), 12L, second);
        var a = draftLine(first, 21L);
        var b = draftLine(second, 22L);
        var rows = List.of(a, b);
        var qty = new BigDecimal("13");
        assertSame(a, MpsService.saleQuantityLine(doc, rows, source, first, qty));
        assertThrows(BusinessException.class, () -> MpsService.saleQuantityLine(doc, List.of(a), source, first, qty));
        assertThrows(BusinessException.class, () -> MpsService.saleQuantityLine(doc, List.of(a, a), source, first, qty));
        b.quantity = BigDecimal.ONE;
        assertThrows(BusinessException.class, () -> MpsService.saleQuantityLine(doc, rows, source, first, qty));
        b.quantity = second.getQuantity();
        b.color = "黑";
        assertThrows(BusinessException.class, () -> MpsService.saleQuantityLine(doc, rows, source, first, qty));
        b.color = second.getColor();
        a.po = "另一个 PO";
        assertThrows(BusinessException.class, () -> MpsService.saleQuantityLine(doc, rows, source, first, qty));
        a.po = first.getPo();
        a.piecesPerSet = 1;
        assertThrows(BusinessException.class, () -> MpsService.saleQuantityLine(doc, rows, source, first, qty));
        a.piecesPerSet = null;
        a.orderId = 88L;
        assertThrows(BusinessException.class, () -> MpsService.saleQuantityLine(doc, rows, source, first, qty));
        assertEquals(BigDecimal.TEN, a.quantity);
    }

    /** 销售侧授权不能代替制单修改权。逐项撤回编辑权、范围和来源可见性，最终按原用量只改一行。 */
    @Test
    void salesQuantityRequiresDirectDraftWriteAndPreservesFrozenMaterials() {
        var reader = permissions("mps:order:query", "order:productionorder:query", "product:item:query");
        var editor = permissions("mps:order:query", "mps:order:update", "order:productionorder:query",
                "product:item:query", "material:item:query");
        var owner = new TradeOrderEntity();
        owner.setId(7L);
        owner.setStatus("APPROVED");
        owner.setVersion(5);
        owner.setTotalQty(new BigDecimal("18"));
        owner.setSuitData(new TradeOrderEntity.SuitData(List.of()));
        var first = productionLine(11L, "黑", "A", "10");
        var second = productionLine(12L, "白", "B", "5");
        var next = productionLine(11L, "黑", "A", "13");
        var qty = next.getQuantity();
        var a = draftLine(first, 21L);
        var b = draftLine(second, 22L);
        var doc = new MpsOrder();
        doc.id = 8L;
        doc.productionId = 7L;
        doc.date = doc.dueDate = LocalDate.of(2026, 12, 31);
        doc.productionVersion = 4;
        doc.version = 2;
        doc.status = MpsService.DRAFT;
        doc.totalQuantity = new BigDecimal("15");
        var originalMaterial = new MpsData.Material(71L, 81L, false, "M", "面布", null, null, null, null, null, null,
                null, new BigDecimal("1.50"), BigDecimal.TEN, List.of(11L, 12L));
        var frozen = new MpsData(List.of(originalMaterial), List.of(), List.of(), List.of(), List.of());
        doc.productionData = frozen;
        var bom = new ProductionBomEntity();
        bom.setId(71L);
        bom.setMaterialId(81L);
        bom.setItemId(50L);
        bom.setAccessoryFlag(false);
        bom.setMaterialCode("M");
        bom.setMaterialName("面布");
        bom.setQuantity(new BigDecimal("1.50000000"));
        bom.setLossRate(BigDecimal.TEN);
        var item = new ProductItemEntity();
        item.setId(50L);
        var material = new MaterialItemEntity();
        material.setId(81L);
        var linked = new MpsOrder();
        linked.id = doc.id;
        linked.version = 2;
        var cutting = mock(CuttingService.class);
        ReflectionTestUtils.setField(service, "cutting", cutting);
        // 查询返回首条引用主键，无行时为 null。默认模拟的 0L 也是非空引用。
        when(orders.workstationUsage(doc.id, false)).thenReturn(null);
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(reader);
            Runnable sync = () -> service.synchronizeSaleQuantity(owner, 4, linked, first, qty);
            assertThrows(BusinessException.class, sync::run);
            request.when(RequestUtil::getUserPermission).thenReturn(editor);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canEdit("mpsOrder", "lines")).thenReturn(true);
            when(fields.canEdit("mpsOrder", "quantity")).thenReturn(false, true);
            assertThrows(BusinessException.class, sync::run);
            verifyNoInteractions(production, orders, lines, audit);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of()));
            when(production.selectOne(any())).thenReturn(owner);
            when(orders.selectOne(any())).thenReturn(null, doc);
            assertThrows(BusinessException.class, sync::run);
            verify(orders).selectOne(argThat(q -> q.getCustomSqlSegment().contains("create_by")));
            when(lines.selectList(any())).thenReturn(List.of(a, b));
            when(styles.selectList(any())).thenReturn(List.of(), List.of(item));
            assertThrows(BusinessException.class, sync::run);
            doc.status = MpsService.APPROVED;
            assertThrows(BusinessException.class, sync::run);
            doc.status = MpsService.DRAFT;
            doc.productionVersion = 3;
            assertThrows(BusinessException.class, sync::run);
            doc.productionVersion = 4;
            linked.version = 1;
            assertThrows(BusinessException.class, sync::run);
            linked.version = 2;
            doThrow(new BusinessException("已有执行占用")).doNothing().when(cutting).requireMpsFree(8L, false);
            assertThrows(BusinessException.class, sync::run);
            when(sourceLines.selectList(any())).thenReturn(List.of(next, second));
            when(boms.selectList(any())).thenReturn(List.of(bom));
            when(materials.selectList(any())).thenReturn(List.of(), List.of(material));
            assertThrows(BusinessException.class, sync::run);
            bom.setQuantity(BigDecimal.ONE);
            assertThrows(BusinessException.class, sync::run);
            assertSame(frozen, doc.productionData);
            assertEquals(BigDecimal.TEN, a.quantity);
            verify(orders, never()).update(any(MpsOrder.class), any());
            verifyNoInteractions(audit);
            bom.setQuantity(new BigDecimal("1.5"));
            when(orders.update(eq(doc), any())).thenAnswer(call -> {
                doc.version++;
                return 1;
            });
            when(lines.update(same(a), any())).thenReturn(1);
            sync.run();
            assertEquals(5, doc.productionVersion);
            assertEquals(3, doc.version);
            assertEquals(0, owner.getTotalQty().compareTo(doc.totalQuantity));
            assertSame(frozen, doc.productionData);
            assertEquals(21L, a.id);
            assertEquals("保留备注", a.lineRemark);
            assertEquals(qty, a.quantity);
            assertEquals(second.getQuantity(), b.quantity);
            assertEquals(22L, b.id);
            var allocated = MpsService.allocate(originalMaterial, List.of(a, b));
            assertEquals(0, new BigDecimal("21.45").compareTo(allocated.getFirst().quantity()));
            assertEquals(0, new BigDecimal("8.25").compareTo(allocated.getLast().quantity()));
            verify(lines).update(same(a), any());
            verify(lines, never()).update(same(b), any());
            verify(audit).record(doc, "syncQuantity", MpsService.DRAFT);
            verify(design).notifySuccess("mpsOrder", "update", List.of(8L));
        }
    }

    private static OrderLineEntity productionLine(Long id, String color, String po, String quantity) {
        var source = new OrderLineEntity();
        source.setId(id);
        source.setItemId(50L);
        source.setOrderId(7L);
        source.setColor(color);
        source.setSizeName("M");
        source.setPo(po);
        source.setQuantity(new BigDecimal(quantity));
        return source;
    }

    private static MpsLine draftLine(OrderLineEntity source, Long id) {
        var line = MpsService.from(source);
        line.id = id;
        line.orderId = 8L;
        line.version = 1;
        line.quantity = source.getQuantity();
        line.lineRemark = "保留备注";
        return line;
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

    /** 专权和字段独立校验，隐藏开裁动作摘要，配置只在管理端按批读取。 */
    @Test
    void cutAllowanceHintsAndHistoryRespectCurrentGrants() {
        // 审核人员仅可审单，许可专员仅有允许开裁的写权限。
        var viewer = permissions("mps:order:query", "product:item:query", "order:productionorder:query", "mps:order:approve");
        // 允许和取消须分别授权，保留查询来源的基本权限。
        var operator = permissions("mps:order:query", "product:item:query", "order:productionorder:query", "mps:order:allowCut");
        // 未授权时禁止进入取单环节，单号和版本仅用于构造合法请求。
        var input = new MpsUpdateDTO.Transition(7L, 4);
        // 页面包含已允许、尚未允许和已被字段投影裁剪三类制单。
        var rows = List.<Map<String,Object>>of(new LinkedHashMap<>(Map.of("cutAllowedFlag", true)),
                new LinkedHashMap<>(Map.of("cutAllowedFlag", false)), new LinkedHashMap<>());
        try (var request = mockStatic(RequestUtil.class)) {
            // 浏览器直访没有应用身份。Long 型账户未指定时模拟框架会返回 0，误入代办分支。
            request.when(RequestUtil::getOpenAccount).thenReturn(null);
            request.when(RequestUtil::getUserPermission).thenReturn(viewer);
            request.when(RequestUtil::getInterfaceEntry).thenReturn(ApiEntryEnum.ADMIN);
            // 审核不能替代允许或取消，未获允许权也看不到公司开关。
            service.appendCutRequirement(rows);
            assertThrows(BusinessException.class, () -> service.transition("allowCut", input));
            assertThrows(BusinessException.class, () -> service.transition("cancelCut", input));
            verifyNoInteractions(orders, automation);
            request.when(RequestUtil::getUserPermission).thenReturn(operator);
            assertThrows(BusinessException.class, () -> service.transition("cancelCut", input));
            // 即使代办入口使用管理端路由且人员有专权，也不能查出公司配置。
            request.when(RequestUtil::getOpenAccount).thenReturn(8L);
            service.appendCutRequirement(rows);
            verifyNoInteractions(automation);
            request.when(RequestUtil::getOpenAccount).thenReturn(null);
            // 开裁查看权撤回时不查开关，恢复后同页只查一次。
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canView("mpsOrder", "cutAllowedFlag")).thenReturn(false, true);
            service.appendCutRequirement(rows);
            verifyNoInteractions(automation);
            when(automation.get(CuttingPolicies.CUT_REQUIRED)).thenReturn(true);
            service.appendCutRequirement(rows);
            assertEquals(true, rows.get(0).get("cutAllowanceRequired"));
            assertEquals(true, rows.get(1).get("cutAllowanceRequired"));
            assertFalse(rows.get(2).containsKey("cutAllowanceRequired"));
            verify(automation).get(CuttingPolicies.CUT_REQUIRED);
        }
        // 原业务姓名和内容不参与摘要，许可隐藏后两个方向采用同样的受控文案。
        for (var op : List.of("允许开裁·生产制单", "取消开裁·套装子款制单")) {
            assertEquals(op, MpsAudit.summary(op, true));
            assertEquals("修改生产制单", MpsAudit.summary(op, false));
        }
        assertEquals("审核生产制单", MpsAudit.summary("审核生产制单", false));
    }

    /** 在开放入口回读制单投影，确认返回布尔值，撤权后省略原键，不能外发公司设置。 */
    @Test
    void openProjectionDropsHiddenAllowanceAndNeverReturnsCompanySwitch() {
        var rights = permissions("mps:order:query", "product:item:query", "order:productionorder:query", "mps:order:allowCut");
        var doc = new MpsOrder();
        doc.id = 12L;
        doc.status = MpsService.APPROVED;
        doc.cutAllowedFlag = false;
        var owner = new TradeOrderEntity();
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            request.when(RequestUtil::getInterfaceEntry).thenReturn(ApiEntryEnum.OPEN_API);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            // 使用同一记录的真实单头投影，不能把未允许变成字符串或与缺失权限混淆。
            Map<String,Object> row = org.springframework.test.util.ReflectionTestUtils.invokeMethod(
                    service, "output", doc, owner, false, false);
            assertNotNull(row);
            service.appendCutRequirement(List.of(row));
            assertEquals(Boolean.FALSE, row.get("cutAllowedFlag"));
            assertFalse(row.containsKey("cutAllowanceRequired"));
            when(fields.canView("mpsOrder", "cutAllowedFlag")).thenReturn(false);
            doc.cutAllowedFlag = true;
            Map<String,Object> hidden = org.springframework.test.util.ReflectionTestUtils.invokeMethod(
                    service, "output", doc, owner, false, false);
            assertNotNull(hidden);
            assertFalse(hidden.containsKey("cutAllowedFlag"));
            verifyNoInteractions(automation);
        }
    }

    /** 使用真实状态流转，分别覆盖正量、版本、停用、下游占用、撤审及解除。 */
    @Test
    void cutAllowanceUsesLockedApprovedMpsAndDoesNotImplicitlyRevoke() {
        var rights = permissions("mps:order:query", "order:productionorder:query", "product:item:query",
                "mps:order:allowCut", "mps:order:cancelCut", "mps:order:unapprove");
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of()));
            // 只替换已验权的来源查找和下游 DAO，继续执行版本、状态、开关及最终写入校验。
            var mps = spy(service);
            var cutting = mock(CuttingService.class);
            org.springframework.test.util.ReflectionTestUtils.setField(mps, "cutting", cutting);
            var doc = new MpsOrder();
            doc.id = 5L;
            doc.productionId = 17L;
            doc.version = 3;
            doc.totalQuantity = BigDecimal.TEN;
            doc.cutAllowedFlag = false;
            doReturn(doc).when(mps).get(5L, true);
            var input = new MpsUpdateDTO.Transition(5L, 3);
            // 草稿、已结案、作废或过期版本不能操作。
            for (var status : List.of("DRAFT", "CLOSED", "VOID")) {
                doc.status = status;
                assertThrows(BusinessException.class, () -> mps.transition("allowCut", input));
                assertThrows(BusinessException.class, () -> mps.transition("cancelCut", input));
            }
            doc.status = MpsService.APPROVED;
            assertThrows(BusinessException.class, () -> mps.transition("allowCut", new MpsUpdateDTO.Transition(5L, 2)));
            when(fields.canView("mpsOrder", "cutAllowedFlag")).thenReturn(false, true);
            assertThrows(BusinessException.class, () -> mps.transition("allowCut", input));
            when(fields.canView("productionOrderLine", "quantity")).thenReturn(false, true);
            assertThrows(BusinessException.class, () -> mps.transition("allowCut", input));
            verifyNoInteractions(automation, orders, audit, cutting);
            // 开关默认关闭，开启后仍需有效的正整数件数和生产订单。
            when(automation.get(CuttingPolicies.CUT_REQUIRED)).thenReturn(false, true);
            assertThrows(BusinessException.class, () -> mps.transition("allowCut", input));
            for (var amount : List.of(BigDecimal.ZERO, BigDecimal.ONE.negate(), new BigDecimal("1.5"))) {
                doc.totalQuantity = amount;
                assertThrows(BusinessException.class, () -> mps.transition("allowCut", input));
            }
            doc.totalQuantity = new BigDecimal("10.00000000");
            when(production.selectOne(any())).thenReturn(null, new TradeOrderEntity());
            assertThrows(BusinessException.class, () -> mps.transition("allowCut", input));
            verifyNoInteractions(orders, audit, cutting);
            when(orders.update(eq(doc), any())).thenReturn(1);
            assertEquals("5", mps.transition("allowCut", input));
            assertTrue(doc.cutAllowedFlag);
            assertEquals(MpsService.APPROVED, doc.status);
            verify(audit).record(doc, "allowCut", MpsService.APPROVED);
            // 模拟写入后增加版本，旧请求、重复允许和绕过取消的反审核都被拒绝。
            doc.version = 4;
            var current = new MpsUpdateDTO.Transition(5L, 4);
            assertThrows(BusinessException.class, () -> mps.transition("cancelCut", input));
            assertThrows(BusinessException.class, () -> mps.transition("allowCut", current));
            assertThrows(BusinessException.class, () -> mps.transition("unapprove", current));
            verifyNoInteractions(cutting);
            // 公司后来停用开裁许可，取消仍独立检查跨部门有效裁剪占用。
            clearInvocations(automation);
            doThrow(new BusinessException("已有裁剪计划")).doNothing().when(cutting).requireMpsFree(5L, false);
            assertThrows(BusinessException.class, () -> mps.transition("cancelCut", current));
            assertTrue(doc.cutAllowedFlag);
            assertEquals("5", mps.transition("cancelCut", current));
            assertFalse(doc.cutAllowedFlag);
            assertEquals(MpsService.APPROVED, doc.status);
            verify(audit).record(doc, "cancelCut", MpsService.APPROVED);
            assertThrows(BusinessException.class, () -> mps.transition("cancelCut", current));
            verify(orders, times(2)).update(eq(doc), any());
            verify(cutting, times(2)).requireMpsFree(5L, false);
            verifyNoInteractions(automation);
        }
    }

    /** 许可列用中文筛选，撤回字段权后不能沿用原查询或排序。 */
    @Test
    void cutAllowanceHeaderUsesAuthorizedBooleanText() {
        var query = new MpsQueryDTO();
        var filter = new PageParam.HeaderFilter();
        filter.setField("cutAllowedFlag");
        filter.setValue("是");
        query.setHeaderFilters(List.of(filter));
        var sort = new PageParam.HeaderSort();
        sort.setField("cutAllowedFlag");
        sort.setAsc(true);
        query.setHeaderSort(sort);
        try (var current = mockStatic(FieldAccess.class)) {
            current.when(FieldAccess::current).thenReturn(fields);
            when(fields.canView("mpsOrder", "cutAllowedFlag")).thenReturn(true);
            var wrapper = Wrappers.lambdaQuery(MpsOrder.class);
            query.applyHeaders(wrapper, service::authorized);
            var sql = wrapper.getSqlSegment();
            assertTrue(sql.contains("cut_allowed_flag") && sql.contains("是") && sql.contains("否"), sql);
            when(fields.canView("mpsOrder", "cutAllowedFlag")).thenReturn(false);
            assertThrows(BusinessException.class, () -> query.applyHeaders(Wrappers.lambdaQuery(MpsOrder.class), service::authorized));
            query.setHeaderFilters(null);
            assertThrows(BusinessException.class, () -> query.applyHeaders(Wrappers.lambdaQuery(MpsOrder.class), service::authorized));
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
        when(orders.workstationUsage(anyLong(), anyBoolean())).thenReturn(null);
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
        // 有效工位方案阻断撤审。只剩历史方案时可撤审，仍禁止删除原单。
        when(orders.workstationUsage(9L, false)).thenReturn(61L, (Long) null);
        when(orders.workstationUsage(9L, true)).thenReturn(61L);
        assertThrows(BusinessException.class, () -> service.requireUnused(9L, false));
        assertDoesNotThrow(() -> service.requireUnused(9L, false));
        assertThrows(BusinessException.class, () -> service.requireUnused(9L, true));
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
