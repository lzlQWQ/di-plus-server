package com.diluxue.diplus.boot.module.system.datascope;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.ProductStage;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import org.springframework.test.util.ReflectionTestUtils;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.query.ProductColorQueryDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.entity.ProductColorEntity;
import com.diluxue.diplus.boot.module.system.datascope.DataScopeSqlFixture.Row;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 通过实际 MP 条件树和 Mapper 的绑定 SQL 验证单片段业务筛选。 */
class DataScopeSingleSegmentTest {
    private static final DataScopeTypeEnum TYPE = DataScopeTypeEnum.PRODUCT_COLOR;
    private final MybatisConfiguration configuration = new MybatisConfiguration();
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final DataScopeOperations operations = new DataScopeOperations(resolver);

    @BeforeEach
    void initialize() throws IOException {
        DataScopeSqlFixture.register(configuration);
    }

    /** 单个 apply 内的 OR 要先成组，范围必须作用于两支，并且保留逻辑删除、参数和排序。 */
    @Test
    void boundOrAndScopeStayInSeparateGroups() {
        var filters = Map.of(
                Kind.ALL, "",
                Kind.SELF, " AND (create_by = ?)",
                Kind.NONE, " AND (receive_merchant_id IS NULL AND receive_merchant_id IS NOT NULL)",
                Kind.DEPARTMENTS, " AND (receive_merchant_id IN (?,?))",
                Kind.SELF_OR_DEPARTMENTS, " AND (create_by = ? OR receive_merchant_id IN (?,?))");
        filters.forEach((kind, scopeSql) -> {
            boolean departments = kind == Kind.DEPARTMENTS || kind == Kind.SELF_OR_DEPARTMENTS;
            when(resolver.read(TYPE)).thenReturn(new ResolvedDataScope(kind, 100L, departments ? List.of(10L, 20L) : List.of()));
            var query = Wrappers.lambdaQuery(Row.class).apply("marker = {0} OR marker = {1}", 7, 9)
                    .orderByDesc(Row::getId);
            operations.read(query, TYPE, Row::getReceiveMerchantId);
            var sql = configuration.getMappedStatement(DataScopeSqlFixture.Mapper.class.getName() + ".selectList")
                    .getBoundSql(Map.of("ew", query));
            var text = sql.getSql().replaceAll("\\s+", " ").replace(" = 0", "=0");
            assertTrue(text.contains("deleted=0 AND ((marker = ? OR marker = ?)" + scopeSql + ") ORDER BY id DESC"), text);
            var parameters = configuration.newMetaObject(sql.getParameterObject());
            var values = sql.getParameterMappings().stream().map(m -> parameters.getValue(m.getProperty())).toList();
            var expected = new java.util.ArrayList<Object>(List.of(7, 9));
            if (kind == Kind.SELF || kind == Kind.SELF_OR_DEPARTMENTS) expected.add(100L);
            if (departments) expected.addAll(List.of(10L, 20L));
            assertEquals(expected, values, text);
        });
    }

    @PageParam.Headers({"createByName", "updateByName"})
    private static class NameQuery extends PageParam {}

    /** 只筛选单个姓名列时，保留固定关联子查询，通配符仍按字面绑定。 */
    @Test
    void actorNameFilterRetainsBoundText() {
        when(resolver.read(TYPE)).thenReturn(new ResolvedDataScope(Kind.SELF, 100L, List.of()));
        Map.of("createByName", "create_by", "updateByName", "update_by").forEach((key, column) -> {
            var filter = new PageParam.HeaderFilter();
            filter.setField(key);
            filter.setValue("甲%乙_");
            var input = new NameQuery();
            input.setHeaderFilters(List.of(filter));
            var query = PageUtil.applyHeaders(input, Wrappers.lambdaQuery(Row.class), Map.of());
            operations.read(query, TYPE, Row::getReceiveMerchantId);
            String sql = query.getTargetSql();
            assertTrue(sql.contains("actor.id = " + DataScopeSqlFixture.TABLE + "." + column + ") LIKE ?) AND (create_by = ?)"), sql);
            assertFalse(sql.contains("甲"));
            assertTrue(query.getParamNameValuePairs().containsValue("%甲\\%乙\\_%"));
        });
    }

    /** 实际颜色选择器只传成衣标志时，NOT EXISTS 与默认排序均须保留。 */
    @Test
    void garmentOnlyRetainsUnboundSubquery() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), ProductColorEntity.class);
        when(resolver.read(TYPE)).thenReturn(new ResolvedDataScope(Kind.ALL, 100L, List.of()));
        var input = new ProductColorQueryDTO();
        input.setGarmentOnly(true);
        var query = operations.read(input.toWrapper(), TYPE, ProductColorEntity::getDepartmentId);
        String sql = query.getTargetSql();
        assertTrue(sql.contains("NOT EXISTS (SELECT 1 FROM product_color_category"), sql);
        assertTrue(sql.contains("c.category_type = 2)") && sql.contains("ORDER BY sort_order ASC"), sql);
    }

    /** 单个已嵌套条件、普通等值、业务或条件与严格更新继续保留原有分组。 */
    @Test
    void strictReadAndUpdateRetainTheirOriginalGuards() {
        when(resolver.resolve(TYPE)).thenReturn(new ResolvedDataScope(Kind.SELF, 100L, List.of()));
        var nested = Wrappers.lambdaQuery(Row.class).and(w -> w.eq(Row::getMarker, 7).or().eq(Row::getMarker, 9));
        var simple = Wrappers.lambdaQuery(Row.class).eq(Row::getMarker, 7);
        var update = Wrappers.lambdaUpdate(Row.class).apply("marker = {0} OR marker = {1}", 7, 9);
        for (var query : List.of(nested, simple)) operations.query(query, TYPE, Row::getReceiveMerchantId);
        operations.update(update, TYPE, Row::getReceiveMerchantId);
        assertEquals("((marker = ? OR marker = ?) AND (create_by = ?))", nested.getTargetSql());
        assertEquals("((marker = ?) AND (create_by = ?))", simple.getTargetSql());
        assertEquals(nested.getTargetSql(), update.getTargetSql());
    }

    /** 权限撤到空集合时归属仍为全部，却不再允许读取任一款类。 */
    @Test
    void productStageUsesEffectiveCodesEvenForAllOwnership() {
        var type = DataScopeTypeEnum.PRODUCT_ITEM;
        var actor = UserEntity.builder().id(11L).administratorFlag(false).build();
        var rights = new UserPermission();
        rights.setDataScopeItemList(List.of(new UserPermission.ScopeRule(type.getValue(),
                DataScopeViewTypeEnum.ALL.getValue(), List.of())));
        var service = new DataScopeResolver(null, null);
        String formal = "product:item:queryFormalItem";
        String design = "product:item:queryDesignItem";
        var grants = Map.of(ProductStage.BOTH, List.of(formal, design), ProductStage.FORMAL, List.of(formal),
                ProductStage.DESIGN, List.of(design), ProductStage.NONE, List.of("product:item:query", "product:item:editFormalItem"));
        grants.forEach((expected, codes) -> {
            rights.setPermissionList(codes);
            var scope = service.resolveFor(actor, type, rights);
            assertEquals(Kind.ALL, scope.kind());
            assertEquals(expected, scope.productStage());
            assertEquals(codes.contains(formal), scope.productStage().allows(false));
            assertEquals(codes.contains(design), scope.productStage().allows(true));
            assertFalse(scope.productStage().allows(null));
            assertEquals(ProductStage.UNRESOLVED, service.resolveFor(actor, TYPE, rights).productStage());
        });
        rights.setPermissionList(List.of());
        assertEquals(ProductStage.NONE, service.resolveFor(actor, type, rights).productStage());
        actor.setAdministratorFlag(true);
        assertEquals(ProductStage.BOTH, service.resolveFor(actor, type, null).productStage());
    }

    /** 本人固定或动态关联仅扩展可读归属，禁止绕开阶段，也不参与写入条件。 */
    @Test
    void productStageIsOutsideOwnershipAndBusinessAlternatives() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), ProductItemEntity.class);
        var type = DataScopeTypeEnum.PRODUCT_ITEM;
        var base = new ResolvedDataScope(Kind.SELF, 19L, List.of()).withProductStage(ProductStage.DESIGN);
        var service = spy(new DataScopeResolver(null, null));
        doReturn(base).when(service).resolve(type);
        var designs = mock(PageDesignService.class);
        ReflectionTestUtils.setField(service, "designs", designs);
        when(designs.readLinks(type)).thenReturn(new ResolvedDataScope.ReadLinks(
                "productItem", List.of("technologistId"), List.of("ext_13")));
        var guarded = new DataScopeOperations(service);
        var read = Wrappers.lambdaQuery(ProductItemEntity.class).apply("id = {0} OR id = {1}", 1, 2);
        String sql = guarded.read(read, type, ProductItemEntity::getDepartmentId).getTargetSql();
        assertTrue(sql.contains("(id = ? OR id = ?) AND (") && sql.contains("OR technologist_id IN (?)"), sql);
        assertTrue(sql.contains("support_page_value") && sql.contains(") AND design_flag = ?"), sql);
        assertTrue(read.getParamNameValuePairs().containsValue(true));
        var edit = Wrappers.lambdaUpdate(ProductItemEntity.class).apply("id = {0} OR id = {1}", 1, 2);
        String changed = guarded.update(edit, type, ProductItemEntity::getDepartmentId).getTargetSql();
        assertTrue(changed.contains("(id = ? OR id = ?) AND (create_by = ?) AND design_flag = ?"), changed);
        assertFalse(changed.contains("support_page_value") || changed.contains("technologist_id"));
        var all = new ResolvedDataScope(Kind.ALL, 19L, List.of());
        for (var grant : ProductStage.values()) {
            when(resolver.resolve(type)).thenReturn(all.withProductStage(grant));
            var rows = Wrappers.lambdaQuery(ProductItemEntity.class).apply("id = {0} OR id = {1}", 1, 2);
            String query = operations.query(rows, type, ProductItemEntity::getDepartmentId).getTargetSql();
            assertTrue(query.contains("(id = ? OR id = ?) AND "), query);
            switch (grant) {
                case UNRESOLVED, NONE -> assertTrue(query.contains("1 = 0"), query);
                case FORMAL, DESIGN -> assertTrue(query.contains("design_flag = ?")
                        && rows.getParamNameValuePairs().containsValue(grant == ProductStage.DESIGN), query);
                case BOTH -> assertTrue(query.contains("design_flag IN (0, 1)"), query);
            }
        }
        assertThrows(BusinessException.class, () -> operations.query(Wrappers.lambdaQuery(Row.class),
                type, Row::getReceiveMerchantId));
        assertThrows(BusinessException.class, () -> operations.query(Wrappers.lambdaQuery(ProductItemEntity.class),
                TYPE, ProductItemEntity::getDepartmentId));
    }

    /** 非法前缀、注释及尾缀在范围解析前就要拒绝。 */
    @Test
    void unsafeWrapperIsStillRejectedBeforeResolvingScope() {
        var unsafe = List.of(Wrappers.lambdaQuery(Row.class).last("LIMIT 1"),
                Wrappers.lambdaQuery(Row.class).first("first"), Wrappers.lambdaQuery(Row.class).comment("comment"));
        for (var query : unsafe) {
            query.apply("marker = {0}", 7);
            assertThrows(BusinessException.class, () -> operations.read(query, TYPE, Row::getReceiveMerchantId));
        }
        verifyNoInteractions(resolver);
    }
}
