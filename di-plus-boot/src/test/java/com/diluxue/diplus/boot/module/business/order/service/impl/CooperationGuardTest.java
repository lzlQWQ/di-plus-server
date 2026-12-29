package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.ExtensionSqlFixture;
import com.diluxue.diplus.boot.module.business.basic.covenant.dao.BasicCovenantDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsOrderDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeDao;
import com.diluxue.diplus.boot.module.business.sample.dao.SampleDocumentDao;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.task.dao.OrderTaskDao;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 外协单据对来源的反向保护。不访问开发库。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class CooperationGuardTest {
    /** 生产订单转报价后，撤审检查有效报价，删除还须保护作废记录。 */
    @Test
    void productionQuoteProtectsSourceWithoutDisclosingNumbers() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), SampleDocument.class);
        var supply = mock(SupplyDao.class);
        var quotes = mock(SampleDocumentDao.class);
        var ledger = new DemandLedger(supply, null, null, null, null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(ledger, "sampleDocuments", quotes);
        var source = new TradeOrderEntity();
        source.setId(775L);
        OrderKind.PRODUCTION_ORDER.withTarget(() -> {
            for (var deleting : List.of(false, true)) {
                doAnswer(invocation -> {
                    LambdaQueryWrapper<SampleDocument> filter = invocation.getArgument(0);
                    assertTrue(filter.getSqlSegment().contains("production_order_id"));
                    assertTrue(filter.getParamNameValuePairs().containsValue(775L));
                    assertEquals(!deleting, filter.getParamNameValuePairs().containsValue("VOID"));
                    return true;
                }).when(quotes).exists(any());
                var error = assertThrows(BusinessException.class, () -> ledger.guard(source, List.of(), deleting));
                assertTrue(error.getMessage().contains("报价"));
                assertFalse(error.getMessage().contains("775"));
            }
            return null;
        });
        var sequence = inOrder(supply, quotes);
        for (int i = 0; i < 2; i++) {
            sequence.verify(supply).lockOrder(775L);
            sequence.verify(quotes).exists(any());
        }
    }

    /** 订单锁串行化制单下达与订单变更。删除保护作废历史，普通回退只保护有效制单。 */
    @Test
    void dispatchPreventsProductionRollbackAndPreservesHistoryOnDelete() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), MpsOrder.class);
        var supply = mock(SupplyDao.class);
        var production = new TradeOrderEntity();
        production.setId(762L);
        var mps = mock(MpsOrderDao.class);
        var ledger = new DemandLedger(supply, mock(CooperationDocumentDao.class), null, null, null, null,
                null, null, null, null, mps);
        // 通知和任务各自检查占用，均未占用时才能进入本用例覆盖的制单锁校验。
        ReflectionTestUtils.setField(ledger, "noticeDocuments", mock(NoticeDao.class));
        ReflectionTestUtils.setField(ledger, "sampleDocuments", mock(SampleDocumentDao.class));
        var tasks = mock(OrderTaskDao.class);
        ReflectionTestUtils.setField(ledger, "tasks", tasks);
        try (var route = mockStatic(OrderKind.class)) {
            route.when(OrderKind::current).thenReturn(OrderKind.PRODUCTION_ORDER);
            for (var deleting : List.of(false,true)) {
                doAnswer(call -> {
                    LambdaQueryWrapper<MpsOrder> q = call.getArgument(0);
                    var sql = q.getSqlSegment();
                    assertTrue(sql.contains("production_id") && sql.contains("FOR UPDATE"));
                    assertTrue(q.getParamNameValuePairs().containsValue(762L));
                    assertEquals(!deleting,q.getParamNameValuePairs().containsValue("VOID"));
                    return List.of(new MpsOrder());
                }).when(mps).selectList(any());
                var error = assertThrows(BusinessException.class, () -> ledger.guard(production,List.of(),deleting));
                assertTrue(error.getMessage().contains("生产制单"));
                assertFalse(error.getMessage().contains("762"));
            }
            // 每次都在来源锁后先核在办任务，删除时同时核任务历史。
            var sequence = inOrder(supply, tasks, mps);
            for (var deleting : List.of(false, true)) {
                sequence.verify(supply).lockOrder(762L);
                sequence.verify(tasks).references(762L, deleting);
                sequence.verify(mps).selectList(any());
            }
        }
    }

    /** 执行流程：模拟已占用生产单 -> 验证锁定顺序及回退拦截 -> 删除时检查历史引用。 */
    @Test
    void locksBeforeCheckingAndNeverReturnsDownstreamNumbers() {
        // 只替换生产单锁与占用查询，失败后不得继续写入。
        var supply = mock(SupplyDao.class);
        // 外协引用只返回布尔值，不能拼接后续单据标识。
        var cooperation = mock(CooperationDocumentDao.class);
        // 未用到的依赖保持空，若越过保护继续查询，则测试失败。
        var ledger = new DemandLedger(supply, cooperation, null, null, null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(ledger, "sampleDocuments", mock(SampleDocumentDao.class));
        // 代表已通过范围检查的生产单。
        var source = new TradeOrderEntity();
        // 使用固定测试主键以核对绑定。
        source.setId(751L);
        // 同一接口由实际入口选择单据范围。
        try (var route = mockStatic(OrderKind.class)) {
            // 模拟生产订单入口。
            route.when(OrderKind::current).thenReturn(OrderKind.PRODUCTION_ORDER);
            // 作废单保护删除，其他有效单也保护变更。
            when(cooperation.referencesProduction(eq(751L), anyBoolean())).thenReturn(true);
            // 验证普通变更在检查后立即停止。
            var error = assertThrows(BusinessException.class, () -> ledger.guard(source, List.of()));
            // 只允许通用错误说明。
            assertFalse(error.getMessage().contains("751"));
            // 验证删除入口也会被拦截。
            assertThrows(BusinessException.class, () -> ledger.guard(source, List.of(), true));
            // 等待并发转单释放来源锁后才允许检查占用。
            var sequence = inOrder(supply, cooperation);
            // 两次请求各自先取得生产单行锁。
            sequence.verify(supply).lockOrder(751L);
            sequence.verify(cooperation).referencesProduction(751L, false);
            sequence.verify(supply).lockOrder(751L);
            sequence.verify(cooperation).referencesProduction(751L, true);
        }
    }

    /** 面辅采购先锁单再查各自的费用列，草稿拦截回退，删除另须保护全部历史。 */
    @Test
    void purchaseExpenseChecksUseLockedOwnerAndCorrectSource() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), FinanceDocument.class);
        // 两类采购入口用相同主键验证列不会串用。
        var source = new TradeOrderEntity();
        source.setId(831L);
        for (var kind : List.of(OrderKind.FABRIC_PURCHASE, OrderKind.ACCESSORY_PURCHASE)) {
            // 替身记录锁及读取顺序。
            var supply = mock(SupplyDao.class);
            var finance = mock(FinanceDocumentDao.class);
            var ledger = new DemandLedger(supply, null, finance, null, null, null, null, null, null, null, null);
            try (var route = mockStatic(OrderKind.class)) {
                route.when(OrderKind::current).thenReturn(kind);
                when(finance.exists(any())).thenAnswer(invocation -> {
                    // 解析实际 MP 条件，不只验证是否调用了 DAO。
                    LambdaQueryWrapper<FinanceDocument> query = invocation.getArgument(0);
                    String sql = query.getSqlSegment();
                    assertTrue(sql.contains(kind.accessory() ? "accessory_purchase_id" : "fabric_purchase_id"));
                    assertFalse(sql.contains(kind.accessory() ? "fabric_purchase_id" : "accessory_purchase_id"));
                    assertTrue(sql.contains("status NOT IN"));
                    assertTrue(query.getParamNameValuePairs().values().containsAll(List.of("payableexpense", 831L, "VOID", "REVERSED")));
                    return true;
                }).thenAnswer(invocation -> {
                    // 删除时所有未删除的费用都要追溯到原单，不按状态过滤。
                    LambdaQueryWrapper<FinanceDocument> query = invocation.getArgument(0);
                    assertFalse(query.getSqlSegment().contains("status"));
                    assertTrue(query.getParamNameValuePairs().values().containsAll(List.of("payableexpense", 831L)));
                    return true;
                }).thenReturn(false);
                assertFalse(assertThrows(BusinessException.class, () -> ledger.guard(source, List.of())).getMessage().contains("831"));
                var sequence = inOrder(supply, finance);
                sequence.verify(supply).lockOrder(831L);
                sequence.verify(finance).exists(any());
                assertTrue(assertThrows(BusinessException.class, () -> ledger.guard(source, List.of(), true))
                        .getMessage().contains("保留采购单历史"));
                assertDoesNotThrow(() -> ledger.guard(source, List.of(), true));
            }
        }
    }

    /**
     * 执行流程：先解析调用方映射 -> 注册共享片段 -> 绑定带权限入口的反向检查，验证删除与回退的不同语义。
     * @throws IOException 正式 Mapper 读取失败
     */
    @Test
    void referencesUseLiveHeadersAndKeepVoidedHistory() throws IOException {
        // 故意先解析消费方以覆盖实际 Mapper 加载顺序不确定的场景。
        var config = new Configuration();
        // 仅核对实际存在删除入口的主档。
        // 仓库引用检查复用预警采购和样衣流水片段，仅随仓库映射注册。
        for (String file : List.of("business/basic/BasicCovenant", "business/basic/BasicWarehouse", "business/order/WarningPurchase",
                "business/sample/SampleStock", "business/process/ProcessOutsource", "business/product/item/ProductItem",
                "business/material/MaterialItem", "system/user/User")) {
            // 解析生产环境使用的映射。
            String xml = "mapper/" + file + "Dao.xml";
            try (var stream = Resources.getResourceAsStream(xml)) {
                // 跨域片段尚未注册时应允许延迟解析。
                new XMLMapperBuilder(stream, config, xml, config.getSqlFragments()).parse();
            }
        }
        // 复用业务测试注册路径，一次装载公共片段。
        ExtensionSqlFixture.register(config);
        // 检查每个来源使用自己的键，并准确区分主档与行。
        var references = Map.of(
                BasicCovenantDao.class, "contract_id = ?",
                BasicWarehouseDao.class, "warehouse_id = ?",
                ProcessOutsourceDao.class, "process_id = ?",
                UserDao.class, "employee_id IN",
                MaterialItemDao.class, "l.material_id = ?",
                ProductItemDao.class, "l.style_id = ?");
        // 每项绑定一行或一批真实参数占位。
        references.forEach((type, key) -> {
            // 现有仓库和工序沿用不同的检查入口。
            String method = type == BasicWarehouseDao.class ? "referenced"
                    : type == ProcessOutsourceDao.class ? "referencedBySupply" : "usedByOrder";
            // 生成 MyBatis 绑定语句，不能由客户端指定列名。
            String sql = config.getMappedStatement(type.getName() + "." + method)
                    .getBoundSql(Map.of("id", 751L, "ids", List.of(751L, 752L))).getSql();
            // 外协片段必须存在而且使用共享锁读取当前引用。
            String check = sql.substring(sql.lastIndexOf("cooperation_document"));
            // 作废仅释放数量，不解除来源删除保护。
            assertTrue(check.contains(key) && check.contains("deleted = 0") && check.contains("FOR SHARE"));
            assertFalse(check.contains("status"));
            // 不应残留已软删的行或主单。
            if (key.startsWith("l.")) assertTrue(check.contains("l.deleted = 0 AND h.deleted = 0"));
        });
        // 生产单变更时必须允许已全部作废的订单重新调整，删除仍保护其历史。
        var query = config.getMappedStatement(CooperationDocumentDao.class.getName() + ".referencesProduction");
        // 校验同一参数在删除与非删除时的两条动态 SQL。
        for (boolean deleting : List.of(false, true)) {
            // 渲染生产行锁之后的当前读。
            var sql = query.getBoundSql(Map.of("id", 751L, "deleting", deleting)).getSql();
            // 忽略已删除外协单。
            assertTrue(sql.contains("production_id = ? AND deleted = 0") && sql.contains("FOR SHARE"));
            // 作废只在非删除场景释放。
            assertEquals(!deleting, sql.contains("status != 'VOID'"));
            // 物料加工同样保护采购历史，作废单仅在非删除场景释放占用。
            var purchase = config.getMappedStatement(CooperationDocumentDao.class.getName() + ".processingReferenced")
                    .getBoundSql(Map.of("id", 751L, "deleting", deleting)).getSql();
            assertEquals(!deleting, purchase.contains("h.status != 'CANCELLED'"));
            assertTrue(purchase.contains("l.processing_line_id = s.id") && purchase.contains("l.requisition_line_id IS NULL"));
        }
        // 改单排除自身，其他采购草稿继续占用。校验索引左前缀及精准行键过滤。
        var purchases = config.getMappedStatement(CooperationDocumentDao.class.getName() + ".processingPurchases")
                .getBoundSql(Map.of("ids", List.of(881L, 882L), "except", 992L)).getSql();
        assertTrue(purchases.contains("l.order_id != ?") && purchases.contains("l.requisition_line_id IS NULL"));
        assertTrue(purchases.contains("l.processing_line_id IN") && purchases.contains("GROUP BY l.processing_line_id, l.order_id"));
    }
}
