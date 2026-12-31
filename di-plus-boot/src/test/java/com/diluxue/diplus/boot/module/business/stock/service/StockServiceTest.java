package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductCustomerPriceService;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.controller.admin.StockController.Lookup;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 验证库存单据的状态边界、来源替换、版本校验和金额裁剪。账本写入另由库存引擎测试覆盖。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class StockServiceTest {

    /** 领料通知生成的其他出库拒绝手工改写和删除，其他独立出库仍可正常编辑。 */
    @Test
    void protectsOnlyOtherOutboundReferencesOwnedByNotices() {
        var mapper = mock(com.diluxue.diplus.boot.module.business.notice.dao.NoticeAllocationDao.class);
        var allocation = new com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeAllocation();
        if (TableInfoHelper.getTableInfo(allocation.getClass()) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "notice-issue"), allocation.getClass());
        }
        allocation.targetId = 72L;
        when(mapper.selectList(any())).thenReturn(List.of(allocation));
        var service = new StockService(null, null, null, null, null, null, null, null, null, null, null, null);
        org.springframework.test.util.ReflectionTestUtils.setField(service, "noticeAllocations", mapper);
        var doc = new StockDocument();
        doc.kind = otherout.name();
        doc.id = allocation.targetId;
        assertThrows(BusinessException.class, () -> org.springframework.test.util.ReflectionTestUtils
                .invokeMethod(service, "checkManualEdit", doc));
        assertThrows(BusinessException.class, () -> org.springframework.test.util.ReflectionTestUtils
                .invokeMethod(service, "transitionLocked", otherout, "delete", doc));
        when(mapper.selectList(any())).thenReturn(List.of());
        org.springframework.test.util.ReflectionTestUtils.invokeMethod(service, "checkManualEdit", doc);
        verify(mapper, times(3)).selectList(any());
    }

    /** 预筛取得交接键 -> 交接字段失权则整单不计数 -> 报工失权不得再进入明细查询。 */
    @Test
    void receiptUsageExcludesHiddenDispatchBeforeCounting() {
        // 通过真实的 MyBatis 投影检查交接键，避免测试行具备实际查询未选取的字段。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "receipt-usage");
        TableInfoHelper.initTableInfo(assistant, StockLine.class);
        TableInfoHelper.initTableInfo(assistant, StockDocument.class);
        var documents = mock(StockDocumentDao.class);
        var lines = mock(StockLineDao.class);
        var fields = mock(FieldAccess.class);
        var refs = mock(StockReferences.class);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 8L, List.of()));
        var scopes = mock(DataScopeOperations.class, org.mockito.AdditionalAnswers.returnsFirstArg());
        var service = new StockService(documents, lines, fields, null, scopes, resolver, null, refs, null, null, null, null);
        // 仅交接单来源不可见，报工和款号可见。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView(selfin.resource, "dispatchId")).thenReturn(false);
        when(refs.visible(any(), anyString())).thenReturn(true);
        when(refs.label(selfin, "progressId", 20L)).thenReturn("报工");
        when(refs.label(selfin, "styleId", 51L)).thenReturn("款号");
        var doc = new StockDocument();
        doc.id = 9L;
        when(documents.selectList(any())).thenReturn(List.of(doc));
        when(lines.selectList(any())).thenAnswer(call -> {
            LambdaQueryWrapper<StockLine> wrapper = call.getArgument(0);
            assertTrue(wrapper.getSqlSelect().contains("dispatch_id"));
            var row = new StockLine();
            row.documentId = doc.id;
            row.styleId = 51L;
            row.progressId = 20L;
            row.dispatchId = 30L;
            return List.of(row);
        });
        // 只授予查询，不需要转单或审核权限。
        var permissions = new UserPermission();
        permissions.setPermissionList(List.of("stock:selfin:query", "basic:warehouse:query"));
        RequestUtil.setPermissionSource(() -> permissions);
        var query = new PageParam();
        query.setPageNum(1L);
        query.setPageSize(20L);
        try {
            assertEquals(0L, service.styleUsage(selfin, 51L, query).total());
            when(fields.canView(selfin.resource, "progressId")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.styleUsage(selfin, 51L, query));
            verify(lines, times(1)).selectList(any());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 装运候选按真实行检查批次、单位和合计，指定来源失效时不得静默跳过。 */
    @Test
    void transportSourcesRequireVisibleLotsAndComparableUnits() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "transport-source");
        TableInfoHelper.initTableInfo(assistant, StockLine.class);
        TableInfoHelper.initTableInfo(assistant, StockDocument.class);
        var documents = mock(StockDocumentDao.class);
        var lines = mock(StockLineDao.class);
        var fields = mock(FieldAccess.class);
        var refs = mock(StockReferences.class);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 8L, List.of()));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(refs.visible(any(), anyString())).thenReturn(true);
        when(refs.canSeeLot(any(), anyLong())).thenReturn(true);
        when(refs.canSeeDimension(any(), any(), eq("unit"))).thenReturn(true);
        var scopes = mock(DataScopeOperations.class, org.mockito.AdditionalAnswers.returnsFirstArg());
        var service = new StockService(documents, lines, fields, null, scopes, resolver,
                null, refs, null, null, null, null);
        // 同仓不同批次的两行，只能在计量基准一致时整单取数。
        var doc = new StockDocument();
        doc.id = 9L;
        doc.totalQuantity = BigDecimal.TWO;
        var first = new StockLine();
        first.documentId = doc.id;
        first.lotId = 10L;
        first.unit = "件";
        var other = new StockLine();
        other.documentId = doc.id;
        other.lotId = 11L;
        other.unit = "套";
        var page = new Page<StockDocument>();
        page.setRecords(List.of(doc));
        doReturn(page).when(documents).selectPage(any(), any());
        when(lines.selectList(any())).thenReturn(List.of(first, other));
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            assertTrue(service.transportSources(sale, null, null, false).isEmpty());
            assertThrows(BusinessException.class, () -> service.transportSources(sale, null, doc.id, false));
            other.unit = first.unit;
            assertEquals(List.of(doc), service.transportSources(sale, null, null, false));
            doc.totalQuantity = null;
            assertTrue(service.transportSources(sale, null, null, false).isEmpty());
            doc.totalQuantity = BigDecimal.TWO;
            // 模拟配货冲销后的精确查询，现办入口仍须限定已过账状态。
            doc.status = "APPROVED";
            doc.number = "PH9";
            doAnswer(call -> {
                com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<StockDocument> query = call.getArgument(1);
                var sql = query.getSqlSegment();
                assertTrue(sql.contains("kind =") && sql.contains("id ="));
                assertTrue(query.getParamNameValuePairs().containsValue(doc.id));
                return sql.contains("status =") ? new Page<StockDocument>() : page;
            }).when(documents).selectPage(any(), any());
            assertThrows(BusinessException.class, () -> service.transportSources(allocate, null, doc.id, false));
            assertEquals("PH9", service.transportHistoryLabel(allocate, doc.id));
            assertThrows(BusinessException.class, () -> service.transportHistoryLabel(allocate, null));
            doReturn(page).when(documents).selectPage(any(), any());
            when(refs.canSeeDimension(sale, other, "unit")).thenReturn(false);
            assertTrue(service.transportSources(sale, null, null, false).isEmpty());
            assertThrows(BusinessException.class, () -> service.transportHistoryLabel(sale, doc.id));
            when(refs.canSeeLot(allocate, first.lotId)).thenReturn(false);
            assertTrue(service.transportSources(allocate, null, null, false).isEmpty());
            assertThrows(BusinessException.class, () -> service.transportHistoryLabel(allocate, doc.id));
            when(fields.canView(anyString(), eq("unit"))).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.transportSources(sale, null, null, false));
            assertThrows(BusinessException.class, () -> service.transportHistoryLabel(allocate, doc.id));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 同一套装订单 -> 核对排产、报工和子件归属 -> 禁止无制单整套入库和配码串用。 */
    @Test
    void selfInRequiresExactSetAndChildAllocation() {
        var order = new OrderLineEntity();
        order.setId(11L);
        order.setOrderId(12L);
        order.setItemId(13L);
        order.setColor("套装色");
        order.setSizeName("M");
        var child = new MpsLine();
        child.id = 14L;
        child.productionLineId = order.getId();
        child.itemId = 15L;
        child.setItemId = order.getItemId();
        child.piecesPerSet = 2;
        child.color = "子件色";
        child.sizeName = "L";
        child.childSkuId = 16L;
        var report = new SupplyRecord();
        var schedule = new SupplyRecord();
        for (var row : List.of(report, schedule)) {
            row.productionId = order.getId();
            row.orderId = order.getOrderId();
            row.styleId = child.itemId;
            row.mpsLineId = child.id;
        }
        var source = new StockReferences.ReceiptSource(order, child, "ZD-01");
        assertTrue(source.matches(report, schedule, true, true));
        assertEquals("子件色", source.color());
        assertEquals("L", source.size());
        assertFalse(source.matches(report, schedule, true, false));
        // 当前锁定的规格即便色码相同也不得换成另一规格。
        var changed = new MpsLine();
        changed.itemId = child.itemId;
        changed.setItemId = child.setItemId;
        changed.childSkuId = 17L;
        changed.piecesPerSet = child.piecesPerSet;
        changed.color = child.color;
        changed.sizeName = child.sizeName;
        assertThrows(BusinessException.class, () -> source.checkLocked(changed));
        source.checkLocked(child);
        child.setItemId = 18L;
        assertFalse(source.matches(report, schedule, true, true));
        child.setItemId = order.getItemId();
        schedule.mpsLineId = 19L;
        assertFalse(source.matches(report, schedule, true, true));
        // 可追溯历史整套来源，拆单后不允许继续用整套报工新增入库。
        report.mpsLineId = schedule.mpsLineId = null;
        report.styleId = schedule.styleId = order.getItemId();
        var whole = new StockReferences.ReceiptSource(order, null, null);
        assertFalse(whole.matches(report, schedule, true, true));
        assertTrue(whole.matches(report, schedule, false, true));
        assertTrue(whole.matches(report, schedule, true, false));
    }

    /** 三套各需两件上衣、一件裤子 -> 核销九件 -> 任一配码或报工超量时整单拒绝。 */
    @Test
    void selfInCountsPiecesByChildInsteadOfSummingAsSuits() {
        var order = new OrderLineEntity();
        order.setId(11L);
        order.setQuantity(BigDecimal.valueOf(3));
        var top = new MpsLine();
        top.id = 30L;
        top.setItemId = 23L;
        var pants = new MpsLine();
        pants.id = 31L;
        pants.setItemId = 23L;
        var first = new SupplyRecord();
        first.id = 1L;
        first.quantity = BigDecimal.valueOf(6);
        var second = new SupplyRecord();
        second.id = 2L;
        second.quantity = BigDecimal.valueOf(3);
        var a = new StockLine();
        a.progressId = first.id;
        a.quantity = first.quantity;
        a.mpsLineId = top.id;
        var b = new StockLine();
        b.progressId = second.id;
        b.quantity = second.quantity;
        b.mpsLineId = pants.id;
        var sources = Map.of(first.id, new StockReferences.ReceiptSource(order, top, "ZD-01"),
                second.id, new StockReferences.ReceiptSource(order, pants, "ZD-02"));
        var rows = List.of(a, b);
        var reports = List.of(first, second);
        StockReferences.checkReceipts(rows, sources, reports, Map.of(), Map.of());
        StockReferences.checkMpsReceipts(rows, Map.of(top.id, a.quantity, pants.id, b.quantity));
        // 裤子多余的额度不抵扣上衣已被外协占用的件数。
        assertThrows(BusinessException.class, () -> StockReferences.checkMpsReceipts(rows,
                Map.of(top.id, BigDecimal.valueOf(5), pants.id, BigDecimal.valueOf(4))));
        first.rejected = BigDecimal.ONE;
        assertThrows(BusinessException.class, () -> StockReferences.checkReceipts(rows, sources, reports, Map.of(), Map.of()));
    }

    /** 执行流程：已售十件、其他单已占三件 -> 同单多行正好七件 -> 拒绝超额、串客、错仓及已撤回来源。 */
    @Test
    void returnedLinesShareOneSaleLimitAndInheritPrice() {
        // 隔离运行时初始化主从表字段元数据，避免依赖其他测试的执行顺序。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "distribution-source");
        TableInfoHelper.initTableInfo(assistant, StockLine.class);
        TableInfoHelper.initTableInfo(assistant, StockDocument.class);
        // 模拟原销售单和同仓客户退货单；业务量仍按真实数量算法核减。
        var saleHead = new StockDocument();
        saleHead.id = 101L;
        saleHead.status = "POSTED";
        saleHead.customerId = 31L;
        saleHead.warehouseId = 51L;
        var target = new StockDocument();
        target.id = 102L;
        target.date = LocalDate.of(2026, 12, 28);
        target.customerId = saleHead.customerId;
        target.warehouseId = saleHead.warehouseId;
        // 原销售行单价只有数据库可以决定。
        var original = new StockLine();
        original.id = 81L;
        original.documentId = saleHead.id;
        original.lotId = 45L;
        original.quantity = BigDecimal.TEN;
        original.price = new BigDecimal("2.50");
        var first = new StockLine();
        first.sourceLineId = original.id;
        first.quantity = BigDecimal.valueOf(3);
        var second = new StockLine();
        second.sourceLineId = original.id;
        second.quantity = BigDecimal.valueOf(4);
        // 锁后重读原单状态，排除本单的其他占用恒为三件。
        var documents = mock(StockDocumentDao.class);
        when(documents.lock(saleHead.id)).thenReturn(saleHead.id);
        when(documents.selectList(any())).thenReturn(List.of(saleHead));
        var lines = mock(StockLineDao.class);
        when(lines.selectList(any())).thenReturn(List.of(original));
        when(lines.sourceUsed(Set.of(original.id), target.id)).thenReturn(List.of(first));
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 9L, List.of()));
        // 授予全部菜单权限，字段撤回仍应生效。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 使用真实转单校验，只替换数据库与权限依赖。
            var refs = new StockReferences(fields, mock(DataScopeOperations.class), resolver, null, null, null, null,
                    null, null, null, null, null, null, null, null, null, lines, documents, null, null, null, null, null, null);
            var service = new StockService(documents, lines, fields, null, null, resolver, null, refs, null, null, null, null);
            var rows = List.of(first, second);
            refs.verifyDistribution(salereturn, target, rows, "save");
            StockService.calculate(salereturn, target, rows);
            assertEquals(original.lotId, second.lotId);
            assertEquals(0, target.totalAmount.compareTo(new BigDecimal("17.50")));
            // 审核和过账接受同值不同精度，但不会修正失配价格或阻塞撤回。
            second.price = new BigDecimal("2.5000000000");
            refs.verifyDistribution(salereturn, target, rows, "approve");
            second.price = new BigDecimal("2.5000000001");
            assertThrows(BusinessException.class, () -> refs.verifyDistribution(salereturn, target, rows, "approve"));
            assertThrows(BusinessException.class, () -> refs.verifyDistribution(salereturn, target, rows, "post"));
            assertEquals(new BigDecimal("2.5000000001"), second.price);
            refs.verifyDistribution(salereturn, target, rows, "reverse");
            second.price = null;
            assertThrows(BusinessException.class, () -> refs.verifyDistribution(salereturn, target, rows, "post"));
            refs.verifyDistribution(salereturn, target, rows, "save");
            assertEquals(original.price, second.price);
            assertTrue(service.authorized(salereturn, "totalAmount"));
            // 原销售单价撤权后，不能透过退货行金额或单头合计反推。
            when(fields.canView(sale.resource, "price")).thenReturn(false);
            assertFalse(service.authorized(salereturn, "amount"));
            assertFalse(service.authorized(salereturn, "totalAmount"));
            // 同原行的合计不能超出尚余七件的额度。
            second.quantity = new BigDecimal("4.0000000001");
            assertThrows(BusinessException.class, () -> refs.verifyDistribution(salereturn, target, rows, "save"));
            second.quantity = BigDecimal.ONE;
            // 任一来源维度漂移都应拒绝继续操作。
            target.customerId = 32L;
            assertThrows(BusinessException.class, () -> refs.verifyDistribution(salereturn, target, rows, "save"));
            target.customerId = saleHead.customerId;
            target.warehouseId = 52L;
            assertThrows(BusinessException.class, () -> refs.verifyDistribution(salereturn, target, rows, "post"));
            target.warehouseId = saleHead.warehouseId;
            saleHead.status = "APPROVED";
            assertThrows(BusinessException.class, () -> refs.verifyDistribution(salereturn, target, rows, "save"));
            // 销售承接时禁止偷换同款的其他批次。
            saleHead.status = "POSTED";
            first.lotId = 46L;
            assertThrows(BusinessException.class, () -> refs.verifyDistribution(sale, target, rows, "save"));
            // 销售冲销只在原配货整批通过授权、同仓同客时明确提示恢复，不向失权人员透露其状态。
            saleHead.status = "CLOSED";
            first.lotId = original.lotId;
            assertTrue(assertThrows(BusinessException.class, () -> refs.verifyDistribution(sale, target, rows, "reverse"))
                    .getMessage().contains("请先恢复已关闭的原配货单"));
            target.customerId = 32L;
            assertFalse(assertThrows(BusinessException.class, () -> refs.verifyDistribution(sale, target, rows, "reverse"))
                    .getMessage().contains("已关闭"));
            target.customerId = saleHead.customerId;
            when(fields.canView(allocate.resource, "quantity")).thenReturn(false);
            assertFalse(assertThrows(BusinessException.class, () -> refs.verifyDistribution(sale, target, rows, "reverse"))
                    .getMessage().contains("已关闭"));
            assertFalse(service.authorized(sale, "sourceLineId"));
            assertTrue(service.authorized(sale, "lotId"));
        } finally {
            // 清除线程上的模拟用户，避免污染其他权限用例。
            RequestUtil.remove();
        }
    }

    /** 有目标字段权、缺来源制单列时，逐行查选过滤，列表批转和保存均拒绝。 */
    @Test
    void mpsCandidateAndSaveShareDirectAndIndirectSourceGrants() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var refs = new StockReferences(fields, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null);
        var row = new StockLine();
        when(fields.canView(allocate.resource, "mpsLineId")).thenReturn(false);
        // 旧配货没有制单，不额外要求制单列。
        assertTrue(refs.allowedSourceMps(sale, row, true));
        row.mpsLineId = 91L;
        assertFalse(refs.allowedSourceMps(sale, row, false));
        assertThrows(BusinessException.class, () -> refs.allowedSourceMps(sale, row, true));
        // 直接销售退货只查销售，配货承接的退货还要查配货。
        assertTrue(refs.allowedSourceMps(salereturn, row, true));
        row.sourceLineId = 92L;
        assertFalse(refs.allowedSourceMps(salereturn, row, false));
        assertThrows(BusinessException.class, () -> refs.allowedSourceMps(salereturn, row, true));
        when(fields.canView(allocate.resource, "mpsLineId")).thenReturn(true);
        assertTrue(refs.allowedSourceMps(salereturn, row, true));
        when(fields.canView(sale.resource, "mpsLineId")).thenReturn(false);
        assertFalse(refs.allowedSourceMps(salereturn, row, false));
        assertThrows(BusinessException.class, () -> refs.allowedSourceMps(salereturn, row, true));
    }

    /** 同一制单多退厂行只取一把制单锁，先锁生产单，冲销也不能与核算并发写入。 */
    @Test
    void rejectCostLocksMatchCostConfirmationOrder() {
        var supply = mock(SupplyDao.class);
        var mps = mock(MpsService.class);
        var refs = new StockReferences(null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, supply, null, null, null, null, null, null, null, null, null);
        org.springframework.test.util.ReflectionTestUtils.setField(refs, "mps", mps);
        var low = new MpsService.Source(11L, "A", 22L, List.of());
        var high = new MpsService.Source(12L, "B", 21L, List.of());
        var sources = Map.of(1L, high, 2L, low, 3L, high);
        refs.lockRejectCosts(factoryreject, "save", sources);
        refs.lockRejectCosts(transfer, "post", sources);
        verifyNoInteractions(supply, mps);
        when(supply.lockOrder(anyLong())).thenAnswer(call -> call.getArgument(0));
        var a = new MpsOrder();
        a.productionId = 22L;
        var b = new MpsOrder();
        b.productionId = 21L;
        when(mps.get(11L, true)).thenReturn(a);
        when(mps.get(12L, true)).thenReturn(b);
        for (String action : List.of("post", "reverse")) {
            refs.lockRejectCosts(factoryreject, action, sources);
            var order = inOrder(supply, mps);
            order.verify(supply).lockOrder(21L);
            order.verify(supply).lockOrder(22L);
            order.verify(mps).get(11L, true);
            order.verify(mps).get(12L, true);
            order.verifyNoMoreInteractions();
            clearInvocations(supply, mps);
        }
    }

    /** 调拨只按新批行键回溯原批；同款错码、越仓、歧义主键和被撤销的调拨字段都不能通过。 */
    @Test
    void traceTransferOnlyByItsAuthorizedOriginalLot() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "transfer-source");
        TableInfoHelper.initTableInfo(assistant, StockLine.class);
        TableInfoHelper.initTableInfo(assistant, StockDocument.class);
        // 一条从仓 1 到仓 2 的调拨，批号可改变，实际款色码和 PO 不可更换。
        var head = new StockDocument();
        head.id = 101L;
        head.warehouseId = 1L;
        head.targetWarehouseId = 2L;
        var row = new StockLine();
        row.id = 10L;
        row.documentId = head.id;
        row.lotId = 9L;
        var child = new StockLots.Lot();
        child.id = row.id;
        child.originId = head.id;
        child.warehouseId = 2L;
        child.styleId = 31L;
        child.size = "M";
        var parent = new StockLots.Lot();
        parent.id = row.lotId;
        parent.warehouseId = 1L;
        parent.styleId = 31L;
        parent.size = "M";
        var documents = mock(StockDocumentDao.class);
        when(documents.selectList(any())).thenReturn(List.of(head));
        var lines = mock(StockLineDao.class);
        when(lines.selectList(any())).thenReturn(List.of(row));
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 9L, List.of()));
        var lots = mock(StockLots.class);
        when(lots.byIds(Set.of(9L), false)).thenReturn(List.of(parent));
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 只替换仓库和单据持久层，实际批次关系仍由库存引擎核验。
            var refs = new StockReferences(fields, mock(DataScopeOperations.class), resolver, null, null, null, null,
                    null, null, null, null, lots, null, null, null, null, lines, documents, null, null, null, null, null, null);
            var level = Map.of(child.id, child);
            assertEquals(parent, refs.transferParents(level, true).get(row.id));
            parent.size = "S";
            assertTrue(refs.transferParents(level, true).isEmpty());
            parent.size = "M";
            parent.warehouseId = 3L;
            assertTrue(refs.transferParents(level, true).isEmpty());
            parent.warehouseId = 1L;
            when(lots.byIds(Set.of(9L), false)).thenReturn(List.of(parent, parent));
            assertTrue(refs.transferParents(level, true).isEmpty());
            when(lots.byIds(Set.of(9L), false)).thenReturn(List.of(parent));
            when(fields.canView(transfer.resource, "lotId")).thenReturn(false);
            assertTrue(refs.transferParents(level, true).isEmpty());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 列表批转只能新增，禁止在无新增权或无明细写权限时查询整批来源；拒绝重复选单和排除自身占用。 */
    @Test
    void batchTransferRequiresDestinationCreateAndRejectsAmbiguousSelection() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var refs = mock(StockReferences.class);
        when(refs.visible(any(), anyString())).thenReturn(true);
        var service = new StockService(null, null, fields, null, null, null, null, refs, null, null, null, null);
        var input = new Lookup(null, 41L, 26L, null, List.of(3L, 4L), null);
        var permissions = new UserPermission();
        permissions.setPermissionList(List.of("stock:sale:query", "stock:sale:transfer"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permissions);
        try {
            assertThrows(BusinessException.class, () -> service.options(sale, "sourceLineId", input));
            permissions.setPermissionList(List.of("stock:sale:query", "stock:sale:transfer", "stock:sale:add"));
            assertThrows(BusinessException.class, () -> service.options(sale, "sourceLineId", input));
            verify(refs, never()).sourceOptions(any(), any());
            when(fields.canEdit(anyString(), anyString())).thenReturn(true);
            service.options(sale, "sourceLineId", input);
            verify(refs).sourceOptions(sale, input);
            // 直接检查已授权后的参数约束，非法组合在任何 DAO 读取前拒绝。
            doCallRealMethod().when(refs).sourceOptions(any(), any());
            assertThrows(BusinessException.class, () -> refs.sourceOptions(sale,
                    new Lookup(null, 41L, 26L, null, List.of(3L, 3L), null)));
            assertThrows(BusinessException.class, () -> refs.sourceOptions(sale,
                    new Lookup(null, 41L, 26L, 2L, List.of(3L), null)));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 同色同码的其他品牌、子款即使不可见也不能借当前可见条码定位旧账。 */
    @Test
    void barcodeCannotGuessAnAmbiguousHistoricalVariant() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var prices = mock(ProductCustomerPriceService.class);
        var lines = mock(StockLineDao.class);
        var lots = mock(StockLots.class);
        var sku = new ProductCustomerPriceVO();
        sku.setItemId(21L);
        sku.setColorName("海蓝");
        sku.setSizeName("S");
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 先由产品服务返回一个已授权条码，库存旧账仍有多个可能来源。
            var refs = new StockReferences(fields, null, null, null, null, null, null, null, null, null, null, lots,
                    null, null, null, null, lines, null, null, null, null, null, null, prices);
            var skus = mock(StockSkuCatalog.class);
            when(skus.scan("00071")).thenReturn(null);
            org.springframework.test.util.ReflectionTestUtils.setField(refs, "skus", skus);
            var input = new Lookup(null, null, 4L, null, null, "00071");
            when(prices.queryBarcode("00071")).thenReturn(List.of(sku));
            when(lines.uniqueVariant(21L, "海蓝", "S", "00071")).thenReturn(false);
            assertTrue(assertThrows(BusinessException.class, () -> refs.barcodeLots(sale, input))
                    .getMessage().contains("完整批次标签"));
            verify(lines).uniqueVariant(21L, "海蓝", "S", "00071");
            // 多个可见规格也不得去重或取首项；查不到授权条码则保持空候选。
            when(prices.queryBarcode("00071")).thenReturn(List.of(sku, sku));
            assertThrows(BusinessException.class, () -> refs.barcodeLots(allocate, input));
            when(prices.queryBarcode("00071")).thenReturn(List.of());
            assertTrue(refs.barcodeLots(sale, input).isEmpty());
            verifyNoInteractions(lots);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 每种单据只能按规定顺序审核、过账和冲销，不能直接修改已过账流水。 */
    @Test
    void transitionsRespectLifecycle() {
        for (var kind : StockKind.values()) {
            assertEquals("APPROVED", StockService.next(kind, "DRAFT", "approve"));
            assertEquals("DRAFT", StockService.next(kind, "APPROVED", "unapprove"));
            assertEquals("VOID", StockService.next(kind, "APPROVED", "void"));
            assertEquals("DRAFT", StockService.next(kind, "DRAFT", "delete"));
            assertEquals("VOID", StockService.next(kind, "VOID", "delete"));
            // 关闭只适用于已过账的配货单，关闭后必须先恢复才能继续承接销售。
            if (kind == allocate) {
                assertEquals("CLOSED", StockService.next(kind, "POSTED", "close"));
                assertEquals("POSTED", StockService.next(kind, "CLOSED", "reopen"));
                assertThrows(BusinessException.class, () -> StockService.next(kind, "CLOSED", "reverse"));
                assertThrows(BusinessException.class, () -> StockService.next(kind, "APPROVED", "close"));
            } else {
                assertThrows(BusinessException.class, () -> StockService.next(kind, "POSTED", "close"));
                assertThrows(BusinessException.class, () -> StockService.next(kind, "CLOSED", "reopen"));
            }
            assertThrows(BusinessException.class, () -> StockService.next(kind, "APPROVED", "delete"));
            for (String action : List.of("post", "approve", "unapprove", "delete", "void")) {
                assertThrows(BusinessException.class, () -> StockService.next(kind, "POSTED", action));
            }
            if (kind == safety) {
                assertThrows(BusinessException.class, () -> StockService.next(kind, "APPROVED", "post"));
                assertThrows(BusinessException.class, () -> StockService.next(kind, "POSTED", "reverse"));
            } else {
                assertEquals("POSTED", StockService.next(kind, "APPROVED", "post"));
                assertEquals("APPROVED", StockService.next(kind, "POSTED", "reverse"));
            }
        }
    }

    /** 来源链字段独立授权，转单权与查询权分开，编辑草稿不能回加别人的占用。 */
    @Test
    void selfInVerifiesSourceGrantsAndTransferBeforeLookingUpProgress() {
        // 模拟普通用户拥有各个来源的操作权，暂不授从报工转入的权限。
        var permissions = new UserPermission();
        permissions.setPermissionList(List.of("stock:selfin:query", "stock:selfin:update", "stock:selfin:import", "product:item:query",
                "supply:progress:query", "supply:schedule:query", "order:productionorder:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permissions);
        try {
            // 调用真实字段与入口校验，所有 DAO 留空以保证拒绝时不查询数据库。
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            var references = new StockReferences(fields, null, null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
            var service = new StockService(null, null, fields, null, null, null, null, references,
                    null, null, null, null);
            // 报工单号列可看，不等于可通过候选接口转入。
            assertTrue(service.authorized(selfin, "progressId"));
            assertThrows(BusinessException.class, () -> service.options(selfin, "progressId", null, null, null));
            // 即使拥有导入、编辑权，明细动态列预览仍要求转单授权。
            assertThrows(BusinessException.class, () -> service.workbook(selfin, 42L, true));
            // 有转单权但无本单编辑权，不可排除一张草稿来探测其他入库单的数量。
            permissions.setPermissionList(List.of("stock:selfin:query", "stock:selfin:transfer", "product:item:query",
                    "supply:progress:query", "supply:schedule:query", "order:productionorder:query"));
            assertThrows(BusinessException.class, () -> service.options(selfin, "progressId", null, 42L, null));
            // 字段撤权后不能使用报工及其合格量，不能用生产订单中的颜色替代失权款色。
            when(fields.canView("supplyProgress", "rejected")).thenReturn(false);
            assertFalse(service.authorized(selfin, "progressId"));
            assertFalse(service.authorized(selfin, "available"));
            assertFalse(service.authorized(selfin, "styleId"));
            assertThrows(BusinessException.class, () -> service.options(selfin, "progressId", null, null, null));
            when(fields.canView("supplyProgress", "rejected")).thenReturn(true);
            when(fields.canView("productionOrderLine", "color")).thenReturn(false);
            var row = new StockLine();
            row.styleId = 42L;
            assertFalse(references.canSeeDimension(selfin, row, "color"));
            assertTrue(references.canSeeDimension(selfin, row, "size"));
            when(fields.canView("productItem", "sizes")).thenReturn(false);
            assertFalse(references.canSeeDimension(selfin, row, "size"));
        } finally {
            // 不把当前身份及权限带入其他测试。
            RequestUtil.remove();
        }
    }

    /** 同一报工分库位拆单 -> 不合格数及历史占用不能再次入库 -> 多报工共享生产行上限。 */
    @Test
    void selfInUsesBothGoodQuantityAndSharedProductionCapacity() {
        // 首次报工十件，其中一件不合格。
        var first = new SupplyRecord();
        first.id = 1L;
        first.quantity = BigDecimal.TEN;
        first.rejected = BigDecimal.ONE;
        // 第二次报工与第一次使用同一生产行。
        var second = new SupplyRecord();
        second.id = 2L;
        second.quantity = BigDecimal.TEN;
        // 生产单行总量十五件，独立于单笔报工的合格上限。
        var production = new OrderLineEntity();
        production.setId(3L);
        production.setQuantity(BigDecimal.valueOf(15));
        // 同一来源行合计不可按两笔报工重复入库。
        var source = new StockReferences.ReceiptSource(production, null, null);
        var sources = Map.of(1L, source, 2L, source);
        // 报工按原主键分别限制。
        var reports = List.of(first, second);
        // 另单预占首次报工一件。
        var prior = Map.of(1L, BigDecimal.ONE);
        // 生产行合计已有自制和外协占用五件。
        var combined = Map.of(3L, BigDecimal.valueOf(5));
        // 首次报工的第一库位。
        var left = new StockLine();
        left.progressId = 1L;
        left.quantity = BigDecimal.valueOf(4);
        // 第二库位故意超过十位小数边界的最小增量。
        var right = new StockLine();
        right.progressId = 1L;
        right.quantity = new BigDecimal("4.0000000001");
        // 末行单独占用第二报工。
        var last = new StockLine();
        last.progressId = 2L;
        last.quantity = BigDecimal.ONE;
        // 跨库位、报工累计，分别验证超额与精确等额的边界。
        var receipts = List.of(left, right, last);
        assertThrows(BusinessException.class,
                () -> StockReferences.checkReceipts(receipts, sources, reports, prior, combined));
        right.quantity = BigDecimal.valueOf(4);
        last.quantity = BigDecimal.valueOf(3);
        assertThrows(BusinessException.class,
                () -> StockReferences.checkReceipts(receipts, sources, reports, prior, combined));
        last.quantity = BigDecimal.valueOf(2);
        StockReferences.checkReceipts(receipts, sources, reports, prior, combined);
        last.quantity = BigDecimal.ZERO;
        assertThrows(BusinessException.class,
                () -> StockReferences.checkReceipts(receipts, sources, reports, prior, combined));
    }

    /** 两次报工同制单行合并校验，不挤占同生产单的另一批制单；历史无制单行仍只受原限额约束。 */
    @Test
    void mpsReceiptBalancesDoNotPoolAcrossLines() {
        var first = new StockLine();
        first.progressId = 1L;
        first.mpsLineId = 11L;
        first.quantity = new BigDecimal("3.0000000001");
        var second = new StockLine();
        second.progressId = 2L;
        second.mpsLineId = 11L;
        second.quantity = BigDecimal.ONE;
        var legacy = new StockLine();
        legacy.quantity = BigDecimal.TEN;
        var rows = List.of(first, second, legacy);
        var remaining = Map.of(11L, BigDecimal.valueOf(4), 12L, BigDecimal.TEN);
        assertThrows(BusinessException.class, () -> StockReferences.checkMpsReceipts(rows, remaining));
        second.mpsLineId = 12L;
        StockReferences.checkMpsReceipts(rows, remaining);
        first.quantity = BigDecimal.valueOf(4);
        StockReferences.checkMpsReceipts(rows, remaining);
        assertThrows(BusinessException.class, () -> StockReferences.checkMpsReceipts(rows, Map.of(11L, BigDecimal.TEN)));
        StockReferences.checkMpsReceipts(List.of(legacy), Map.of());
    }

    /** 未传并发标识的新增盘点、伪造标识绕过期间变化均拒绝，重新选批次才重建快照。 */
    @Test
    void stocktakeSnapshotOnlyChangesWithLot() {
        var row = new StockLine();
        assertThrows(BusinessException.class, () -> StockService.snapshot(row, new LinkedHashMap<>()));
        var input = new LinkedHashMap<>(Map.of("lotId", "777", "eventMark", "0"));
        StockService.snapshot(row, input);
        assertEquals(Map.of("lotId", "777"), input);
        assertEquals(0L, row.eventMark);
        row.id = 1001L;
        row.lotId = 777L;
        row.bookQuantity = BigDecimal.TEN;
        row.difference = BigDecimal.ONE;
        StockService.snapshot(row, input);
        assertEquals(BigDecimal.TEN, row.bookQuantity);
        input.put("eventMark", "26");
        assertThrows(BusinessException.class, () -> StockService.snapshot(row, input));
        input.put("lotId", "778");
        assertThrows(BusinessException.class, () -> StockService.snapshot(row, input));
        input.put("eventMark", "9999999999999999999");
        assertThrows(BusinessException.class, () -> StockService.snapshot(row, input));
        input.put("eventMark", "26");
        StockService.snapshot(row, input);
        assertEquals(26L, row.eventMark);
        assertNull(row.bookQuantity);
        assertNull(row.difference);
    }

    /** 数量可带符号，价格不得为负；数字和日期均按数据库精度校验。 */
    @Test
    void precisionAndBounds() {
        assertEquals(new BigDecimal("-0.0000000001"), StockService.parse(BigDecimal.class, "-0.0000000001", "quantity"));
        assertThrows(BusinessException.class, () -> StockService.parse(BigDecimal.class, "0.00000000001", "quantity"));
        assertThrows(BusinessException.class, () -> StockService.parse(BigDecimal.class, "-0.01", "price"));
        assertThrows(BusinessException.class, () -> StockService.parse(String.class, "A".repeat(201), "barcode"));
        assertThrows(BusinessException.class, () -> StockService.parse(Long.class, "0", "lotId"));
        assertThrows(BusinessException.class, () -> StockService.parse(LocalDate.class, "2026-02-29", "date"));
    }

    /** 商品换码不能沿用隐藏规格。入库必须选择唯一商品，物料维度不得超过共用台账长度。 */
    @Test
    void changingProductMustNotReuseHiddenFields() {
        var row = new StockLine();
        row.styleId = 1L;
        row.po = "线上";
        row.color = "蓝";
        assertThrows(BusinessException.class, () -> StockService.checkReplacement(row, Map.of("styleId", "2", "color", "")));
        StockService.checkReplacement(row, Map.of("styleId", "2", "color", "", "po", ""));
        var doc = new StockDocument();
        doc.warehouseId = 1L;
        doc.date = LocalDate.of(2026, 12, 28);
        row.materialId = 2L;
        row.quantity = BigDecimal.ONE;
        assertThrows(BusinessException.class, () -> StockService.calculate(otherin, doc, List.of(row)));
        row.styleId = null;
        row.po = null;
        row.spec = "A".repeat(201);
        assertThrows(BusinessException.class, () -> StockService.calculate(otherin, doc, List.of(row)));
        row.spec = "B".repeat(200);
        StockService.calculate(otherin, doc, List.of(row));
        assertEquals(BigDecimal.ONE, doc.totalQuantity);
    }

    /** 先按行舍入，未定价不展示误导性总金额，拒绝超过数据库整数位数的金额。 */
    @Test
    void moneyIsCalculatedPerLine() {
        var doc = new StockDocument();
        doc.date = LocalDate.of(2026, 12, 28);
        doc.customerId = 9L;
        doc.warehouseId = 2L;
        var first = new StockLine();
        first.lotId = 31L;
        first.quantity = new BigDecimal("1.5");
        first.price = new BigDecimal("0.0000000001");
        var second = new StockLine();
        second.lotId = 32L;
        second.quantity = new BigDecimal("2.5");
        second.price = first.price;
        var rows = List.of(first, second);
        StockService.calculate(sale, doc, rows);
        assertEquals(new BigDecimal("4.0"), doc.totalQuantity);
        assertEquals(new BigDecimal("0.0000000005"), doc.totalAmount);
        first.price = null;
        StockService.calculate(sale, doc, rows);
        assertNull(first.amount);
        assertNull(doc.totalAmount);
        second.price = new BigDecimal("9".repeat(26));
        assertThrows(BusinessException.class, () -> StockService.calculate(sale, doc, rows));
    }

    /** 价格、行组、账面数量无权查看时不允许通过金额、汇总和盘点差异反推。 */
    @Test
    void calculatedFieldsDependOnSourceGrants() {
        var fields = mock(FieldAccess.class);
        var references = mock(StockReferences.class);
        var service = new StockService(null, null, fields, null, null, null, null, references, null, null, null, null);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(references.visible(any(), anyString())).thenReturn(true);
        assertTrue(service.authorized(sale, "totalAmount"));
        when(fields.canView(sale.resource, "price")).thenReturn(false);
        assertFalse(service.authorized(sale, "amount"));
        assertFalse(service.authorized(sale, "totalAmount"));
        assertTrue(service.authorized(sale, "totalQuantity"));
        when(fields.canView(sale.resource, "lines")).thenReturn(false);
        assertFalse(service.authorized(sale, "totalQuantity"));
        assertTrue(service.authorized(count, "difference"));
        when(fields.canView(count.resource, "bookQuantity")).thenReturn(false);
        assertFalse(service.authorized(count, "difference"));
    }

    /** 组合面料和成品 -> 拒绝展示混合单位数量 -> 同一单位恢复展示。 */
    @Test
    void mixedUnitsHaveNoQuantityTotal() {
        // 同一调拨单可能同时调拨布匹和成衣，不能合计成一个数量。
        var fabric = new StockLine();
        fabric.unit = "米";
        var product = new StockLine();
        product.unit = "件";
        var mixed = List.of(fabric, product);
        assertFalse(StockService.singleUnit(mixed));
        product.unit = null;
        assertFalse(StockService.singleUnit(mixed));
        product.unit = "米";
        assertTrue(StockService.singleUnit(mixed));
    }

    /** 撤回档案颜色权限 -> 含颜色或库位标签的映射整批拒发 -> 不相关的备注不受影响。 */
    @Test
    void webhookCannotSilentlyReplaceDeniedDimensionsWithNull() {
        // 保留本模块权限，只撤回实际商品所在档案的字段授权。
        var fields = mock(FieldAccess.class);
        var references = mock(StockReferences.class);
        var service = new StockService(null, null, fields, null, null, null, null, references, null, null, null, null);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(references.visible(any(), anyString())).thenReturn(true);
        var row = new StockLine();
        row.styleId = 11L;
        row.color = "海蓝";
        when(references.canSeeDimension(otherin, row, "lineRemark")).thenReturn(true);
        service.verifyMappings(otherin, row, Set.of("lines.lineRemark"));
        assertThrows(BusinessException.class, () -> service.verifyMappings(otherin, row, Set.of("lines.color")));
        assertThrows(BusinessException.class, () -> service.verifyMappings(otherin, row, Set.of("lines.binName")));
        when(references.canSeeDimension(otherin, row, "color")).thenReturn(true);
        service.verifyMappings(otherin, row, Set.of("lines.color"));
    }

    /** 执行流程：成品多单导入按整批预锁 -> 动态列多单编辑也先预锁仓 -> 单笔保持共享并发。 */
    @Test
    void multiDocumentDistributionLocksAllWarehousesBeforeAnyDocument() {
        // 管理员免菜单校验，来源仍须经过与普通操作相同的锁序。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 两张独立销售单反向选择仓库；原单锁必须晚于整批仓库锁。
            var first = new StockDocument();
            first.id = 101L;
            first.warehouseId = 19L;
            var second = new StockDocument();
            second.id = 102L;
            second.warehouseId = 12L;
            var documents = mock(StockDocumentDao.class);
            when(documents.selectList(any())).thenReturn(List.of(first, second));
            // 首把单头锁失败，断言失败前仍然完整执行了跨单预锁。
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canEdit(anyString(), anyString())).thenReturn(true);
            var refs = mock(StockReferences.class);
            when(refs.visible(any(), anyString())).thenReturn(true);
            var resolver = mock(DataScopeResolver.class);
            when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                    .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 9L, List.of()));
            var service = new StockService(documents, null, fields, null, mock(DataScopeOperations.class), resolver,
                    null, refs, null, null, null, null);
            // 导入按单头收集，单笔不升级为独占锁。
            var a = new StockUpdateDTO();
            a.put("warehouseId", "19");
            var b = new StockUpdateDTO();
            b.put("warehouseId", "12");
            service.lockImportWarehouses(sale, List.of(a, b));
            service.lockImportWarehouses(allocate, List.of(a));
            assertThrows(BusinessException.class, () -> service.lockExtensionUpdates(salereturn, List.of(first.id, second.id)));
            // 动态维护和导入共用同一优先级，空调入仓由公共仓库入口过滤。
            var order = inOrder(refs, documents);
            order.verify(refs).lockDistributionWarehouses(List.of(19L, 12L));
            order.verify(refs).lockWarehouses(allocate, List.of(19L));
            order.verify(refs).lockDistributionWarehouses(Arrays.asList(19L, null, 12L, null));
            order.verify(documents).lock(first.id);
        } finally {
            // 释放测试请求身份。
            RequestUtil.remove();
        }
    }

    /** 逆序勾选两张调拨单 -> 锁齐仓库并重读两个单头 -> 末单版本或状态冲突均不触达库存引擎。 */
    @Test
    void lastTransferConflictStopsWholeBatchBeforeStockOrAudit() {
        var metadata = new MapperBuilderAssistant(new MybatisConfiguration(), "transfer-batch");
        if (TableInfoHelper.getTableInfo(StockDocument.class) == null) {
            TableInfoHelper.initTableInfo(metadata, StockDocument.class);
        }
        var grants = new UserPermission();
        grants.setPermissionList(List.of(transfer.permission + "query", transfer.permission + "post",
                transfer.permission + "fabric", transfer.permission + "accessory", "basic:warehouse:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        try {
            // 按数据库主键返回，第二张与第一张的调出、调入仓顺序相反。
            var first = new StockDocument();
            first.id = 11L;
            first.version = 1;
            first.status = "APPROVED";
            first.warehouseId = 17L;
            first.targetWarehouseId = 7L;
            var last = new StockDocument();
            last.id = 22L;
            last.version = 4;
            last.status = "APPROVED";
            last.warehouseId = 7L;
            last.targetWarehouseId = 17L;
            var documents = mock(StockDocumentDao.class);
            when(documents.selectList(any())).thenReturn(List.of(first, last));
            when(documents.lock(anyLong())).thenAnswer(call -> call.getArgument(0));
            when(documents.selectOne(any())).thenReturn(first, last, first, last);
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            var resolver = mock(DataScopeResolver.class);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 9L, List.of()));
            var refs = mock(StockReferences.class);
            var lines = mock(StockLineDao.class);
            var engine = mock(StockEngine.class);
            var audit = mock(StockAudit.class);
            var service = new StockService(documents, lines, fields, null, new DataScopeOperations(resolver), resolver,
                    null, refs, engine, audit, null, null);
            var batch = new StockUpdateDTO.TransferBatch(List.of(
                    new StockUpdateDTO.Transition(22L, 3), new StockUpdateDTO.Transition(11L, 1)));
            // 先模拟末单早已提版，再模拟刷新版本后该单未审。不能只办第一张。
            assertThrows(BusinessException.class, () -> service.transitionTransfers("post", batch));
            last.version = 3;
            last.status = "DRAFT";
            assertThrows(BusinessException.class, () -> service.transitionTransfers("post", batch));
            var order = inOrder(refs, documents);
            for (int round = 0; round < 2; round++) {
                order.verify(refs).lockWarehouses(transfer, List.of(17L, 7L, 7L, 17L));
                order.verify(documents).lock(11L);
                order.verify(documents).selectOne(any());
                order.verify(documents).lock(22L);
                order.verify(documents).selectOne(any());
            }
            verifyNoInteractions(lines, engine, audit);
            verify(documents, never()).update(any(StockDocument.class), any());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 调拨换仓 -> 先锁旧仓和新仓再锁原单 -> 锁等待时版本变化则不触发任何库存动作。 */
    @Test
    void movingTransferLocksAllWarehousesBeforeDocumentAndRechecksVersion() {
        // 以管理员简化操作权限，仓库和单据版本仍走正常服务流程。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 预读到版本一，等待持锁事务提交后版本二已生效。
            var first = new StockDocument();
            first.id = 51L;
            first.warehouseId = 17L;
            first.targetWarehouseId = 7L;
            first.version = 1;
            var changed = new StockDocument();
            changed.id = 51L;
            changed.warehouseId = 17L;
            changed.targetWarehouseId = 7L;
            changed.version = 2;
            var documents = mock(StockDocumentDao.class);
            when(documents.selectList(any())).thenReturn(List.of(first));
            when(documents.lock(51L)).thenReturn(51L);
            when(documents.selectOne(any())).thenReturn(changed);
            // 允许换仓，验证对新旧仓库的操作权必须早于原单锁。
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canEdit(anyString(), anyString())).thenReturn(true);
            var references = mock(StockReferences.class);
            when(references.visible(any(), anyString())).thenReturn(true);
            var resolver = mock(DataScopeResolver.class);
            when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY))
                    .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 9L, List.of()));
            var engine = mock(StockEngine.class);
            var service = new StockService(documents, null, fields, null, mock(DataScopeOperations.class), resolver,
                    null, references, engine, null, null, null);
            var input = new StockUpdateDTO();
            input.setId(51L);
            input.setVersion(1);
            input.put("targetWarehouseId", "18");
            assertThrows(BusinessException.class, () -> service.save(transfer, input, false));
            // 锁方法内部按仓库键排序，业务层必须一次性提交完整集合。
            var order = inOrder(references, documents);
            order.verify(references).lockWarehouses(transfer, List.of(17L, 7L, 18L));
            order.verify(documents).lock(51L);
            order.verify(documents).selectOne(any());
            verifyNoInteractions(engine);
        } finally {
            RequestUtil.remove();
        }
    }
}
