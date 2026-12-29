package com.diluxue.diplus.boot.module.business.quality.physical.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.util.RequestUtil;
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
import com.diluxue.diplus.boot.module.business.quality.physical.domain.vo.PhysicalExcelVO;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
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
                null, null, null, null, null, null, null, null, stock, docs, null, null);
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
