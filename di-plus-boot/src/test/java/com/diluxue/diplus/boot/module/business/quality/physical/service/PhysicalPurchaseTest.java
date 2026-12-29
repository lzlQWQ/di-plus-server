package com.diluxue.diplus.boot.module.business.quality.physical.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity.Source;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.vo.PhysicalVO;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 独立物测采购明细来源和反向引用验证。
 * @author Codex
 * @since 2026/12/29
 */
class PhysicalPurchaseTest {
    /** 加载实际映射 -> 检查采购和档案范围 -> 核对反向占用。 */
    @Test
    void sourceAndReverseGuards() throws IOException {
        // 按真实映射依赖顺序加载，不连接数据库。
        var config = new Configuration();
        for (var path : List.of("mapper/business/notice/NoticeClaimDao.xml", "mapper/business/supply/SupplyDao.xml",
                "mapper/business/order/TradeOrderDao.xml")) {
            try (var input = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(input, config, path, config.getSqlFragments()).parse();
            }
        }
        // 面料候选必须同时满足订单创建人与档案部门限制，且排除已结案采购行。
        var statement = config.getMappedStatement(SupplyDao.class.getName() + ".physicalPurchases");
        var args = new HashMap<String, Object>();
        args.put("purchase", new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of()));
        args.put("material", new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 7L, List.of(16L)));
        args.put("active", true);
        args.put("accessory", false);
        args.put("keyword", "CG");
        var sql = statement.getBoundSql(args).getSql();
        for (var part : List.of("p.create_by = ?", "m.department_id IN", "'FABRIC_PURCHASE'", "m.disabled_flag=0",
                "p.order_no LIKE", "l.deleted=0", "p.deleted=0", "m.deleted=0", "p.status IN", "MAX(v.revision)")) {
            assertTrue(sql.contains(part), sql);
        }
        // 历史可回显停用来源，但档案撤权仍须返回空。
        args.put("material", new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 7L, List.of()));
        args.put("active", false);
        args.put("accessory", true);
        args.put("subset", List.of(9L));
        var history = statement.getBoundSql(args).getSql();
        assertTrue(history.contains("'ACCESSORY_PURCHASE'") && history.contains("AND 1=0") && history.contains("l.id IN"));
        assertFalse(history.contains("disabled_flag") || history.contains("line_closed_at"));
        // 批量关行仅限所选两行，不能阻塞同单其他行，也不能把送货和检验记录混入采购占用。
        var lineClaim = config.getMappedStatement(TradeOrderDao.class.getName() + ".hasUnfinishedPhysicalLines");
        var batch = lineClaim.getBoundSql(Map.of("lineIds", List.of(7L, 9L)));
        assertEquals(2, batch.getParameterMappings().size());
        for (var part : List.of("l.id IN", "p.status NOT IN ('VOID','APPROVED')", "p.source_type='FabricPurchase'",
                "p.source_type='AccessoryPurchase'", "FOR SHARE")) assertTrue(batch.getSql().contains(part));
        assertTrue(lineClaim.getBoundSql(Map.of("lineIds", List.of())).getSql().contains("AND 1=0"));
        // 退出可用状态时核全部未作废报告，仅结案允许保留已审核报告。
        for (var name : List.of("hasPhysical", "hasUnfinishedPhysical")) {
            var inverse = config.getMappedStatement(TradeOrderDao.class.getName() + "." + name)
                    .getBoundSql(Map.of("orderId", 1L, "sourceType", Source.FabricPurchase.name())).getSql();
            assertTrue(inverse.contains("p.source_id=l.id") && inverse.contains("p.source_type=?")
                    && inverse.contains("p.status!='VOID'") && inverse.contains("FOR SHARE"));
            assertEquals("hasUnfinishedPhysical".equals(name), inverse.contains("p.status!='APPROVED'"));
        }
    }

    /** 锁定采购行对应的订单 -> 核对版本和仓 -> 拒绝跨类别及撤权送检。 */
    @Test
    void locksAuthorizedOrderAndRechecksVersion() {
        // 采用真实 MP 数据范围构造条件，不用模拟查询条件代替。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "purchase-source");
        TableInfoHelper.initTableInfo(assistant, TradeOrderEntity.class);
        TableInfoHelper.initTableInfo(assistant, OrderLineEntity.class);
        var resolver = mock(DataScopeResolver.class);
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of());
        when(resolver.resolve(DataScopeTypeEnum.FABRIC_PURCHASE)).thenReturn(self);
        when(resolver.resolve(DataScopeTypeEnum.MATERIAL_ITEM)).thenReturn(self);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 模拟同一采购第一行，行键与订单键不同。
        var order = new TradeOrderEntity();
        order.setId(2L);
        order.setOrderNo("CG-01");
        order.setVersion(4);
        var line = new OrderLineEntity();
        line.setId(9L);
        line.setOrderId(2L);
        line.setPositionNo(1);
        line.setItemName("棉布");
        var orders = mock(TradeOrderDao.class);
        var lines = mock(OrderLineDao.class);
        var supply = mock(SupplyService.class);
        var supplies = mock(SupplyDao.class);
        when(orders.selectList(any())).thenReturn(List.of(order));
        when(lines.selectList(any())).thenReturn(List.of(line));
        when(supplies.physicalPurchases(false, self, self, List.of(9L), null, true)).thenReturn(List.of(line));
        when(supply.transportWarehouse(order, true, true)).thenReturn(true);
        var service = new PhysicalService(null, fields, new DataScopeOperations(resolver), resolver, null, null, null,
                null, null, supply, supplies, null, null, null, orders, lines, null, null, null, null, null, null, null);
        // 仅授面料相关入口，辅料不得借用同一个明细键。
        var grants = new UserPermission();
        grants.setPermissionList(List.of("order:fabricpurchase:query", "material:item:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        try {
            PhysicalVO.Candidate candidate = ReflectionTestUtils.invokeMethod(service, "lockSource", Source.FabricPurchase, 9L, 4);
            assertEquals(new PhysicalVO.Candidate(9L, 4, "CG-01 / 第1行 / 棉布"), candidate);
            verify(orders).selectList(argThat(q -> q.getCustomSqlSegment().contains("create_by")
                    && q.getCustomSqlSegment().endsWith("FOR UPDATE")));
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "lockSource", Source.FabricPurchase, 9L, 3));
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "lockSource", Source.AccessoryPurchase, 9L, 4));
            when(supply.transportWarehouse(order, true, true)).thenReturn(false);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "lockSource", Source.FabricPurchase, 9L, 4));
            when(supply.transportWarehouse(order, true, true)).thenReturn(true);
            when(fields.canView("materialItem", "name")).thenReturn(false);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "lockSource", Source.FabricPurchase, 9L, 4));
        } finally {
            RequestUtil.remove();
            RequestUtil.setPermissionSource(null);
        }
    }
}
