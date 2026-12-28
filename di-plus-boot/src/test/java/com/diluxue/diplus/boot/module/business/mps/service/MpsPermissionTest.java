package com.diluxue.diplus.boot.module.business.mps.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cost.dao.MpsCostDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsOrderDao;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsUpdateDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

    /** 分别模拟未删除的有效占用和已作废引用 -> 校验撤审、删除及历史保护。 */
    @Test void downstreamReferencesBlockReversalAndPreserveHistory() {
        // 每类占用单独命中，多个域不能只校验其中之一。
        when(notices.inUseByMps(1L, false)).thenReturn(true);
        when(supplies.inUseByMps(2L, false)).thenReturn(true);
        when(cooperation.inUseByMps(3L, false)).thenReturn(true);
        when(stock.inUseByMps(4L, false)).thenReturn(true);
        when(costs.inUseByMps(5L, false)).thenReturn(true);
        for (Long id : List.of(1L, 2L, 3L, 4L, 5L)) {
            // 统一拦截，不能泄露其他部门的占用记录。
            assertThrows(BusinessException.class, () -> service.requireUnused(id, false));
        }
        // 仅有历史行时允许反审；不允许删除来源。
        assertDoesNotThrow(() -> service.requireUnused(6L, false));
        when(supplies.inUseByMps(6L, true)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.requireUnused(6L, true));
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
