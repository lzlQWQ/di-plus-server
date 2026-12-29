package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.TradeOrderService;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 收发影响生产订单结案的方向、来源、状态和权限回归，不连接业务库。
 * @author DiPlus
 * @since 2026/12/29
 */
class ProductionCloseServiceTest {
    private final AutomationService automation = mock(AutomationService.class);
    private final TradeOrderDao dao = mock(TradeOrderDao.class);
    private final DemandLedger ledger = mock(DemandLedger.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final TradeOrderService service = mock(TradeOrderService.class);
    private final ObjectProvider<TradeOrderService> provider = new ObjectProvider<>() {
        /** 仅提供本次测试的订单服务，用于验证联动方向与订单版本。 */
        @Override public TradeOrderService getObject() { return service; }
    };
    /** 通过真实业务类检验策略和来源校验。 */
    private final ProductionCloseService closing = new ProductionCloseService(automation, dao, ledger, fields, provider);

    /** 组合已锁订单和当前收发净量 -> 仅保留一个已审批生产订单。 */
    private TradeOrderEntity prepare(String kind, String channel, String quantity) {
        // 实际操作单和同源结案类型可不同，例如客户退货抵减销售出库。
        when(dao.stockCloseSources(kind, channel, 2L)).thenReturn(Set.of(7L));
        // 默认尚未结案，累计净量以生产总数十件为基准。
        var order = new TradeOrderEntity();
        // 锁定版本与目标生产单不得采信外部传参。
        order.setId(7L);
        order.setStatus("FINANCED");
        order.setVersion(4);
        order.setTotalQty(BigDecimal.TEN);
        // 仅按生产订单的操作范围读取受控主单。
        when(ledger.lockHeaders(Set.of(7L), OrderKind.PRODUCTION_ORDER)).thenReturn(List.of(order));
        // 模拟持锁后汇总的真实过账数量。
        var balance = new OrderLineEntity();
        balance.setOrderId(7L);
        balance.setQuantity(new BigDecimal(quantity));
        when(dao.stockCloseAmounts(channel, Set.of(7L))).thenReturn(List.of(balance));
        // 字段和动作在后续测试中按需撤权。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        return order;
    }

    /** 设置未开启或销售方向不匹配 -> 不追查任何自动结案目标。 */
    @Test
    void disabledAndOtherDirectionsDoNotClose() {
        // 默认关闭，非关联类型安静返回。
        when(automation.get(OrderBomPolicies.CLOSE)).thenReturn(false);
        closing.afterStock(StockKind.selfin, 2L, false);
        closing.afterStock(StockKind.transfer, 2L, false);
        // 只允许自制、外协入库时不能统计销售出库。
        when(automation.get(OrderBomPolicies.CLOSE)).thenReturn(true);
        when(automation.get(OrderBomPolicies.CLOSE_TYPE)).thenReturn("0");
        closing.afterStock(StockKind.sale, 2L, false);
        verifyNoInteractions(dao, ledger, service);
    }

    /** 分数临界值测试 -> 精确比较实际量，拒绝不合法原单数量及非法比例。 */
    @Test
    void exactRatioAndNoZeroQuantity() {
        // 10000 件按 33.3333% 结案时，差 0.001 件仍未达量。
        var ratio = OrderBomPolicies.CLOSE_RATIO.parse("33.3333");
        assertFalse(ProductionCloseService.reached(new BigDecimal("3333.329"), new BigDecimal("10000"), ratio));
        assertTrue(ProductionCloseService.reached(new BigDecimal("3333.33"), new BigDecimal("10000"), ratio));
        assertThrows(IllegalArgumentException.class, () -> OrderBomPolicies.CLOSE_RATIO.parse("0"));
        assertThrows(IllegalArgumentException.class, () -> OrderBomPolicies.CLOSE_RATIO.parse("1.00005"));
        assertThrows(BusinessException.class, () -> ProductionCloseService.reached(BigDecimal.ONE, BigDecimal.ZERO, ratio));
    }

    /** 合格自制入库 -> 已审核未财审不变 -> 财审后按当前持锁版本结案。 */
    @Test
    void financeAndVersionAreRequiredForClosure() {
        // 满足 80% 但单据尚未财审，不能借入库自动越过审核。
        var order = prepare("selfin", "selfin", "8");
        order.setStatus("APPROVED");
        when(automation.get(OrderBomPolicies.CLOSE)).thenReturn(true);
        when(automation.get(OrderBomPolicies.CLOSE_TYPE)).thenReturn("0");
        when(automation.get(OrderBomPolicies.CLOSE_RATIO)).thenReturn(new BigDecimal("80"));
        closing.afterStock(StockKind.selfin, 2L, false);
        verifyNoInteractions(service);
        // 财审后审核路由和原单操作权限同时成立，才允许按原比例推进状态。
        order.setStatus("FINANCED");
        try (var permissions = mockStatic(DemandLedger.class); var api = mockStatic(RequestUtil.class)) {
            permissions.when(() -> DemandLedger.allowed(anyString())).thenReturn(true);
            closing.afterStock(StockKind.selfin, 2L, false);
            api.verify(() -> RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}"));
            api.verify(() -> RequestUtil.requireOpenRoute("PUT /openapi/order/production-order/close"));
            verify(service).transitionAfterStock(argThat(input -> input.getId() == 7L && input.getVersion() == 4),
                    eq("close"), eq("selfin"), eq(new BigDecimal("80")));
            assertNull(OrderKind.current());
        }
    }

    /** 退货降低净量 -> 只撤回同一渠道的历史达量结案 -> 测试公司开关关闭后仍可恢复。 */
    @Test
    void returnUsesSavedThresholdOnly() {
        // 手工关闭和错误渠道均不能被本次退货撤销。
        var order = prepare("salereturn", "sale", "7");
        order.setStatus("CLOSED");
        closing.afterStock(StockKind.salereturn, 2L, false);
        order.setStockCloseKind("selfin");
        closing.afterStock(StockKind.salereturn, 2L, false);
        verifyNoInteractions(service);
        // 原比例达量时不撤回，只在低于原阈值时撤回。
        order.setStockCloseKind("sale");
        order.setStockCloseRatio(new BigDecimal("70"));
        closing.afterStock(StockKind.salereturn, 2L, false);
        verifyNoInteractions(service);
        order.setStockCloseRatio(new BigDecimal("80"));
        try (var permissions = mockStatic(DemandLedger.class); var api = mockStatic(RequestUtil.class)) {
            permissions.when(() -> DemandLedger.allowed(anyString())).thenReturn(true);
            closing.afterStock(StockKind.salereturn, 2L, false);
            api.verify(() -> RequestUtil.requireOpenRoute("PUT /openapi/order/production-order/reopen"));
            verify(service).transitionAfterStock(any(OrderActionDTO.class), eq("reopen"), eq("sale"), eq(new BigDecimal("80")));
        }
        verifyNoInteractions(automation);
    }

    /** 冲销、外协退货和次品退厂均用原单整件归属，非整件入库不应影响已结案订单。 */
    @Test
    void onlyOriginalWholeReceiptsReopenTheMatchingOrder() {
        // 原单已按 90% 达量结案，此次退货后净量只剩 8 件。
        var order = prepare("processreturn", "processin", "8");
        order.setStatus("CLOSED");
        order.setStockCloseKind("processin");
        order.setStockCloseRatio(new BigDecimal("90"));
        when(dao.stockCloseSources("processin", "processin", 3L)).thenReturn(Set.of());
        closing.afterCooperation(CooperationKind.processin, 3L, true);
        verifyNoInteractions(ledger, service);
        when(dao.stockCloseSources("processin", "processin", 2L)).thenReturn(Set.of(7L));
        when(dao.stockCloseSources("factoryreject", "processin", 2L)).thenReturn(Set.of(7L));
        try (var permissions = mockStatic(DemandLedger.class); var api = mockStatic(RequestUtil.class)) {
            permissions.when(() -> DemandLedger.allowed(anyString())).thenReturn(true);
            closing.afterCooperation(CooperationKind.processreturn, 2L, false);
            closing.afterStock(StockKind.factoryreject, 2L, false);
            // 最后一个整件批次冲销后，原单仍能定位，已过账合计为空。
            when(dao.stockCloseAmounts("processin", Set.of(7L))).thenReturn(List.of());
            closing.afterCooperation(CooperationKind.processin, 2L, true);
            verify(service, times(3)).transitionAfterStock(argThat(input -> input.getId() == 7L),
                    eq("reopen"), eq("processin"), eq(new BigDecimal("90")));
        }
        verifyNoInteractions(automation);
    }

    /** 外协冲销降至零 -> 拒绝执行权或整件工序查看权缺失 -> 不产生半笔订单更新。 */
    @Test
    void missingPermissionBlocksAutomaticReopen() {
        // 冲销后没有任何有效记录即按零处理。
        var order = prepare("processin", "processin", "9");
        order.setStatus("CLOSED");
        order.setStockCloseKind("processin");
        order.setStockCloseRatio(new BigDecimal("90"));
        when(dao.stockCloseAmounts("processin", Set.of(7L))).thenReturn(List.of());
        try (var permissions = mockStatic(DemandLedger.class)) {
            permissions.when(() -> DemandLedger.allowed(anyString())).thenAnswer(call ->
                    !"order:productionorder:autoClose".equals(call.getArgument(0)));
            assertThrows(BusinessException.class, () -> closing.afterCooperation(CooperationKind.processin, 2L, true));
            permissions.when(() -> DemandLedger.allowed(anyString())).thenReturn(true);
            when(fields.canView("processOutsource", "isWholeOutsource")).thenReturn(false);
            assertThrows(BusinessException.class, () -> closing.afterCooperation(CooperationKind.processin, 2L, true));
        }
        verifyNoInteractions(service);
    }

    /** 多单同时达量 -> 第二张执行失败 -> 传播异常并清理来源上下文。 */
    @Test
    void multiOrderFailureEscapesAndRestoresContext() {
        // 真实过账同时覆盖两张订单，后者状态冲突必须使原事务失败。
        var first = prepare("sale", "sale", "10");
        var second = new TradeOrderEntity();
        second.setId(8L);
        second.setStatus("FINANCED");
        second.setVersion(9);
        second.setTotalQty(BigDecimal.TEN);
        // 两张单均满足销售出库百分之百，按锁定次序依次尝试状态更新。
        var ids = Set.of(7L, 8L);
        when(automation.get(OrderBomPolicies.CLOSE)).thenReturn(true);
        when(automation.get(OrderBomPolicies.CLOSE_TYPE)).thenReturn("1");
        when(automation.get(OrderBomPolicies.CLOSE_RATIO)).thenReturn(new BigDecimal("100"));
        when(dao.stockCloseSources("sale", "sale", 2L)).thenReturn(ids);
        when(ledger.lockHeaders(ids, OrderKind.PRODUCTION_ORDER)).thenReturn(List.of(first, second));
        // 聚合字段只返回生产单和生产净量。
        var totals = ids.stream().map(id -> {
            var line = new OrderLineEntity();
            line.setOrderId(id);
            line.setQuantity(BigDecimal.TEN);
            return line;
        }).toList();
        when(dao.stockCloseAmounts("sale", ids)).thenReturn(totals);
        // 验证第一张成功后，第二张拒绝可到达外层事务。
        doNothing().doThrow(new IllegalStateException("版本冲突")).when(service)
                .transitionAfterStock(any(), eq("close"), eq("sale"), any());
        try (var permissions = mockStatic(DemandLedger.class); var api = mockStatic(RequestUtil.class)) {
            permissions.when(() -> DemandLedger.allowed(anyString())).thenReturn(true);
            assertThrows(IllegalStateException.class, () -> closing.afterStock(StockKind.sale, 2L, false));
            verify(service, times(2)).transitionAfterStock(any(), eq("close"), eq("sale"), any());
            assertNull(OrderKind.current());
        }
    }

    /** 解析真实 XML -> 按三种口径绑定参数 -> 检查整件来源、净量与冲销条件。 */
    @Test
    void mappingFiltersSplitAndCountsOnlyPostedQuantities() throws Exception {
        // 与运行时相同的映射和条件表达式，避免手写示例漏分支。
        var configuration = new Configuration();
        var path = "mapper/business/order/TradeOrderDao.xml";
        try (var input = Resources.getResourceAsStream(path)) {
            new XMLMapperBuilder(input, configuration, path, configuration.getSqlFragments()).parse();
        }
        for (var channel : List.of("selfin", "processin", "sale")) {
            // 调拨不改变订单归属，递归批次必须从本次实际单头开始。
            var source = configuration.getMappedStatement(TradeOrderDao.class.getName() + ".stockCloseSources")
                    .getBoundSql(Map.of("kind", channel, "channel", channel, "documentId", 2L));
            assertEquals(1, source.getParameterMappings().size());
            assertTrue(source.getSql().contains("document_id=?"));
            // 只给锁定后的两张生产单计算已过账整件净量。
            var totals = configuration.getMappedStatement(TradeOrderDao.class.getName() + ".stockCloseAmounts")
                    .getBoundSql(Map.of("channel", channel, "ids", Set.of(7L, 8L))).getSql();
            assertTrue(totals.contains("m.set_item_id IS NULL"));
            assertTrue(totals.contains("h.status='POSTED'"));
            assertFalse(totals.contains("'APPROVED'"));
            // 原入库冲销后已回到已审，反查仍依入库时的整件标志。净量合计只保留已过账行。
            assertFalse(source.getSql().contains("process_outsource"));
            assertFalse(totals.contains("process_outsource"));
            assertEquals("processin".equals(channel), source.getSql().contains("h.whole_outsource_at_post=1"));
            assertEquals("processin".equals(channel), totals.contains("h.whole_outsource_at_post=1"));
            assertEquals("sale".equals(channel), totals.contains("'salereturn'"));
        }
    }
}
