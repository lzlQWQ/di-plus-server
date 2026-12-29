package com.diluxue.diplus.boot.module.business.quality.physical.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.verify;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.vo.PhysicalVO;
import com.diluxue.diplus.boot.module.business.quality.domain.entity.QualityCriterionEntity;
import com.diluxue.diplus.boot.module.business.quality.service.QualityCriterionService;
import com.diluxue.diplus.boot.module.business.quality.constant.PhysicalType;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.vo.PhysicalExcelVO;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity.Source;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity.State.*;
import static com.diluxue.diplus.boot.module.business.quality.physical.service.PhysicalService.OperationType.*;
import static com.diluxue.diplus.boot.module.business.quality.physical.service.PhysicalService.*;
import static org.junit.jupiter.api.Assertions.*;

/** 核对物测流转、精度及整单完成判定。 */
class PhysicalServiceTest {
    /** 送检时锁定生产订单，拒绝非色行首键、过期版本及撤回的颜色字段权。 */
    @Test
    void orderColorLockRechecksAnchorAndVersion() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "order-color-lock");
        TableInfoHelper.initTableInfo(assistant, TradeOrderEntity.class);
        TableInfoHelper.initTableInfo(assistant, OrderLineEntity.class);
        TableInfoHelper.initTableInfo(assistant, ProductItemEntity.class);
        var resolver = mock(DataScopeResolver.class);
        var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of());
        when(resolver.resolve(DataScopeTypeEnum.PRODUCTION_ORDER)).thenReturn(all);
        when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(all);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var orders = mock(TradeOrderDao.class);
        var lines = mock(OrderLineDao.class);
        var styles = mock(ProductItemDao.class);
        var owner = new TradeOrderEntity();
        owner.setId(71L);
        owner.setVersion(4);
        owner.setOrderNo("SC-01");
        var style = new ProductItemEntity();
        style.setId(8L);
        when(orders.selectList(any())).thenReturn(List.of(owner));
        when(lines.selectList(any())).thenReturn(List.of(colorLine(1L, 71L, "A", "01"), colorLine(2L, 71L, "A", "01")));
        when(styles.selectList(any())).thenReturn(List.of(style));
        var service = new PhysicalService(null, fields, new DataScopeOperations(resolver), resolver, null, null, null,
                null, null, null, null, null, null, null, orders, lines, styles, null, null, null, null, null, null);
        var rights = new UserPermission();
        rights.setPermissionList(List.of("order:productionorder:query", "product:item:query"));
        RequestUtil.setPermissionSource(() -> rights);
        try {
            PhysicalVO.Candidate result = ReflectionTestUtils.invokeMethod(service, "lockSource", Source.OrderColor, 1L, 4);
            assertNotNull(result);
            assertEquals(1L, result.sourceId());
            verify(orders).selectList(argThat(q -> q.getCustomSqlSegment().contains("adjustment_status")
                    && q.getCustomSqlSegment().endsWith("FOR UPDATE")));
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "lockSource", Source.OrderColor, 2L, 4));
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "lockSource", Source.OrderColor, 1L, 3));
            when(fields.canView("productItem", "colors")).thenReturn(false);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "lockSource", Source.OrderColor, 1L, 4));
        } finally {
            RequestUtil.setPermissionSource(null);
        }
    }

    /** 订单同色跨码仅一次送检。不同 PO、订单或色号均须独立，不允许借其他款号权限读取。 */
    @Test
    void orderColorsGroupSizesWithoutLeakingHiddenStyles() {
        var first = new TradeOrderEntity();
        first.setId(71L);
        first.setOrderNo("SC-01");
        first.setVersion(4);
        var second = new TradeOrderEntity();
        second.setId(72L);
        second.setOrderNo("SC-02");
        second.setVersion(7);
        var masters = Map.of(71L, first, 72L, second);
        var rows = List.of(colorLine(1L, 71L, "A", "01"), colorLine(2L, 71L, "A", "01"),
                colorLine(3L, 71L, "B", "01"), colorLine(4L, 71L, "B", "02"),
                colorLine(5L, 72L, "B", "02"), colorLine(6L, 73L, "B", "02"));
        rows.get(1).setSizeName("L");
        assertTrue(colorCandidates(masters, rows, Set.of(9L), true).isEmpty());
        assertEquals(5, colorCandidates(masters, rows, Set.of(8L), false).size());
        var choices = colorCandidates(masters, rows, Set.of(8L), true);
        assertEquals(List.of(1L, 3L, 4L, 5L), choices.stream().map(PhysicalVO.Candidate::sourceId).toList());
        assertEquals(new PhysicalVO.Candidate(1L, 4, "SC-01 / PO A / K01 / 01 藏青"), choices.get(0));
        assertEquals(7, choices.get(3).sourceVersion());
    }

    /** 生产订单色行取原有配码键，款号和颜色来自订单明细。 */
    private static OrderLineEntity colorLine(Long id, Long orderId, String po, String code) {
        var row = new OrderLineEntity();
        row.setId(id);
        row.setOrderId(orderId);
        row.setPo(po);
        row.setItemId(8L);
        row.setItemCode("K01");
        row.setColorCode(code);
        row.setColor("藏青");
        row.setSizeName("M");
        return row;
    }

    /** 预缩撤盘 -> 分别核实查看仓和操作仓 -> 锁定可操作的本人盘点。 */
    @Test
    void lockCountRetainsWarehouseAndOwner() {
        // 仅模拟数据来源和授权结果，保留实际查询条件组合。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "count-lock"), StockDocument.class);
        var resolver = mock(DataScopeResolver.class);
        // 仓库授权独立于盘点单的创建人授权。
        var warehouse = new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 42L, List.of(), null, List.of(9L));
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).thenReturn(warehouse);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE)).thenReturn(warehouse);
        when(resolver.resolve(StockKind.count.scope))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 42L, List.of()));
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var stock = mock(StockService.class);
        when(stock.authorized(eq(StockKind.count), anyString())).thenReturn(true);
        var docs = mock(StockDocumentDao.class);
        var count = new StockDocument();
        count.id = 7L;
        count.number = "COUNT";
        when(docs.selectList(any())).thenReturn(List.of(count));
        when(docs.selectOne(any())).thenReturn(count);
        var service = new PhysicalService(null, fields, new DataScopeOperations(resolver), resolver, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, stock, docs, null, null, null);
        // 开启查询权限后仍必须保留操作仓与盘点本人条件。
        var grant = new UserPermission();
        grant.setPermissionList(List.of(StockKind.count.permission + "query"));
        RequestUtil.setPermissionSource(() -> grant);
        try {
            assertSame(count, ReflectionTestUtils.invokeMethod(service, "lockCount", count.id));
            verify(docs).selectOne(argThat(q -> q.getCustomSqlSegment().contains("warehouse_id")
                    && q.getCustomSqlSegment().contains("create_by") && q.getCustomSqlSegment().endsWith("FOR UPDATE")));
        } finally {
            RequestUtil.setPermissionSource(null);
        }
    }

    /** 空库和来源全部撤权时，使用真实 MP 和范围组件验证计数条件，不连接数据库。 */
    @Test
    void sourceConditionsSurvivePermissionGrouping() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "physical-source-filter");
        TableInfoHelper.initTableInfo(assistant, PhysicalEntity.class);
        var resolver = mock(DataScopeResolver.class);
        var scopes = new DataScopeOperations(resolver);
        var type = DataScopeTypeEnum.QUALITY_PHYSICAL;
        for (var kind : List.of(ResolvedDataScope.Kind.ALL, ResolvedDataScope.Kind.SELF)) {
            var scope = new ResolvedDataScope(kind, 7L, List.of());
            when(resolver.read(type)).thenReturn(scope);
            when(resolver.resolve(type)).thenReturn(scope);
            for (boolean reading : List.of(true, false)) {
                var empty = Wrappers.lambdaQuery(PhysicalEntity.class);
                restrictSources(empty, Map.of());
                empty.orderByDesc(PhysicalEntity::getCreateTime, PhysicalEntity::getId);
                if (reading) scopes.read(empty, type, PhysicalEntity::getDepartmentId, PhysicalEntity::getCreateBy);
                else scopes.query(empty, type, PhysicalEntity::getDepartmentId, PhysicalEntity::getCreateBy);
                var sql = empty.getCustomSqlSegment();
                assertTrue(sql.contains("id IS NULL"), sql);
                assertFalse(sql.contains("()"), sql);
                assertEquals(kind == ResolvedDataScope.Kind.SELF, sql.contains("create_by"), sql);
            }
        }
        var visible = Wrappers.lambdaQuery(PhysicalEntity.class);
        restrictSources(visible, Map.of(Source.MpsLine, List.of(1L), Source.Inbound, List.of(2L)));
        scopes.read(visible, type, PhysicalEntity::getDepartmentId, PhysicalEntity::getCreateBy);
        var sql = visible.getCustomSqlSegment();
        assertTrue(sql.contains("source_type") && sql.contains("source_id") && sql.contains(" OR "), sql);
        assertFalse(sql.contains("()"), sql);
    }

    /** 输出、独立新增和导出必须共用已登记的可见字段，计算结果不可授予写权。 */
    @Test
    void permissions() {
        var access = new FieldAccess(PhysicalVO.class, PhysicalVO.Create.class, PhysicalExcelVO.class);
        var names = access.catalog().stream().map(d -> d.resourceCode() + "." + d.fieldCode()).toList();
        assertTrue(names.containsAll(List.of("qualityPhysical.passed", "qualityPhysical.reportImages",
                "qualityPhysicalCreate.reportImages", "qualityPhysicalCreate.tests")));
        assertFalse(names.contains("qualityPhysicalCreate.passed"));
        assertFalse(names.contains("qualityPhysical.id"));
    }
    /** 仅有其他部门权限、无范围和部门迁移时不能冒用原创建部门。 */
    @Test
    void departmentScope() {
        assertTrue(canCreate(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of()), 8L, 7L));
        assertFalse(canCreate(new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 7L, List.of()), 8L, 7L));
        assertFalse(canCreate(new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 7L, List.of(9L)), 8L, 7L));
        assertFalse(canCreate(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of(), 8L), 9L, 7L));
        assertTrue(canCreate(new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 7L, List.of(9L)), 8L, 7L));
    }
    /** 待转退回、关闭的反向路径不能跳过前置状态。 */
    @Test
    void pool() {
        assertEquals(RETURNED, next(WAIT, REJECT, false));
        assertEquals(WAIT, next(RETURNED, RESTORE, false));
        assertEquals(CLOSED, next(WAIT, CLOSE, false));
        assertEquals(WAIT, next(CLOSED, REOPEN, false));
        assertEquals(DRAFT, next(WAIT, GENERATE, false));
        assertThrows(BusinessException.class, () -> next(CLOSED, GENERATE, false));
        assertThrows(BusinessException.class, () -> next(DRAFT, GENERATE, false));
        assertThrows(BusinessException.class, () -> next(RETURNED, SUBMIT, false));
    }

    /** 公司要求提交时不可跳审，关停后仍能撤回历史提交。 */
    @Test
    void approvals() {
        assertFalse(PhysicalPolicies.SUBMIT == null);
        assertThrows(BusinessException.class, () -> next(DRAFT, APPROVE, true));
        assertEquals(SUBMITTED, next(DRAFT, SUBMIT, true));
        assertEquals(DRAFT, next(SUBMITTED, WITHDRAW, false));
        assertEquals(APPROVED, next(SUBMITTED, APPROVE, true));
        assertEquals(APPROVED, next(DRAFT, APPROVE, false));
        assertEquals(DRAFT, next(APPROVED, UNAPPROVE, false));
        assertThrows(BusinessException.class, () -> next(APPROVED, APPROVE, false));
        assertThrows(BusinessException.class, () -> next(DRAFT, COUNT, false));
        assertEquals(APPROVED, next(APPROVED, CANCELCOUNT, false));
    }

    /** 按真实来源选择模板 -> 缺少行新增权限时不写入 -> 授权后使用新的稳定行键。 */
    @Test
    void generationChecksCurrentRowRightsAndOnlyWritesApplicableBounds() {
        // 模拟物测单只允许维护下限的场景。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit("qualityPhysicalCreate", "upperLimit")).thenReturn(false);
        when(fields.canEdit("qualityPhysicalCreate", "lowerLimit")).thenReturn(false);
        var criteria = mock(QualityCriterionService.class);
        var template = new QualityCriterionEntity();
        template.setId(95L);
        template.setName("拉力");
        template.setPhysicalMin(BigDecimal.TEN);
        when(criteria.physicalDefaults(PhysicalType.ACCESSORY)).thenReturn(List.of(template));
        var design = mock(PageDesignService.class);
        var ids = mock(SnowflakeIdGenerator.class);
        when(ids.nextLongId()).thenReturn(117L);
        var service = new PhysicalService(null, fields, null, null, design, null, null, ids, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, criteria);
        var doc = new PhysicalEntity();
        doc.setSourceType(Source.AccessoryPurchase.name());
        doc.setId(12L);
        doc.setTests(List.of());
        var user = new UserPermission();
        user.setPermissionList(List.of("quality:physical:update"));
        RequestUtil.setPermissionSource(() -> user);
        try {
            // 撤权不能跳过上下限。重新授权后仍不要求未使用的上限写权。
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "generateDefaults", doc));
            assertTrue(doc.getTests().isEmpty());
            when(fields.canEdit("qualityPhysicalCreate", "lowerLimit")).thenReturn(true);
            ReflectionTestUtils.invokeMethod(service, "generateDefaults", doc);
            assertEquals(117L, doc.getTests().getFirst().getRowKey());
            assertEquals("拉力", doc.getTests().getFirst().getTestName());
            assertNull(doc.getTests().getFirst().getUpperLimit());
            assertNull(doc.getPassed());
            // 同一明细不允许覆盖。
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "generateDefaults", doc));
        } finally {
            RequestUtil.setPermissionSource(null);
        }
    }

    /** 由参数生成待测行 -> 模板修改后保留原值和版本 -> 验证边界判定。 */
    @Test
    void templateRowsDoNotCarryMeasurementsOrTrackLaterChanges() {
        // 模拟一条允许负值且只有下限的缩水率项目。
        var template = new QualityCriterionEntity();
        template.setId(10L);
        template.setVersion(3);
        template.setName("经向缩水率");
        template.setPhysicalMin(new BigDecimal("-2.500000"));
        var line = newTest(template, 22L);
        template.setName("改名");
        template.setPhysicalMin(BigDecimal.ONE);
        assertEquals(22L, line.getRowKey());
        assertEquals(10L, line.getCriterionId());
        assertEquals(3, line.getCriterionVersion());
        assertEquals("经向缩水率", line.getTestName());
        assertTrue(line.getReportImages().isEmpty());
        assertNull(result(List.of(line)));
        // 实测等于旧下限时通过，不随模板后续修改改变。
        line.setMeasured(new BigDecimal("-2.5"));
        assertTrue(result(List.of(line)));
    }

    /** 有符号十进制、单边界和未测完的报告。 */
    @Test
    void measurements() {
        var low = new PhysicalEntity.Test();
        low.setLowerLimit(decimal("-1.234567", null));
        low.setMeasured(decimal("-1.234567", null));
        assertEquals(Boolean.TRUE, evaluate(low));
        var high = new PhysicalEntity.Test();
        high.setUpperLimit(BigDecimal.ZERO);
        assertNull(result(List.of(low, high)));
        high.setMeasured(decimal("0.000001", null));
        assertFalse(result(List.of(low, high)));
        high.setMeasured(BigDecimal.ZERO);
        assertTrue(result(List.of(low, high)));
        high.setLowerLimit(BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> evaluate(high));
        assertNull(result(List.of()));
        assertNull(decimal("", BigDecimal.TEN));
        assertEquals(BigDecimal.ONE, decimal(null, BigDecimal.ONE));
        assertThrows(BusinessException.class, () -> decimal("1.1234567", null));
        assertThrows(BusinessException.class, () -> decimal("1e-4", null));
    }
}
