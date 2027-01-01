package com.diluxue.diplus.boot.module.business.product.pattern.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.pattern.dao.ProductPatternDao;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternDTO.IeCopy;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternEntity;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternEntity.Line;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.SimpleTransactionStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 已保存版单之间的动作复制与整笔事务回滚。
 * @author DiPlus
 * @since 2027/01/01
 */
class ProductPatternIeCopyTest {
    private static final long FIRST = 9007199254740993123L;
    private static final long SECOND = FIRST + 1;

    /** 每条动作真实值 1.236 秒，原单保留 2 位，新单按当前 1 位计算。 */
    private static Line line(long id, String seq, String node) {
        var line = new Line();
        line.setId(id);
        line.setNode(node);
        line.setSequence(seq);
        line.setMotion("平缝");
        line.setOperation("合缝");
        line.setRateUnit("SECOND");
        line.setRate(new BigDecimal("2"));
        line.setFrequency(BigDecimal.ONE);
        line.setSeconds(new BigDecimal("1.236"));
        return line;
    }

    /** 两个不同款号的版单，目标含历史尺寸。 */
    private static ProductPatternEntity sheet(long id, Line... lines) {
        var row = new ProductPatternEntity();
        row.setKind("PATTERN");
        row.setId(id);
        row.setVersion(2);
        row.setItemId(id + 10L);
        row.setApproved(false);
        row.setIeApproved(false);
        row.setActions(List.of(lines));
        row.setSizes(List.of(new Line()));
        ProductPatternService.calculate(row, 2, false);
        return row;
    }

    private final ProductPatternEntity target = sheet(2L, line(21L, "1", "领"));
    private final ProductPatternEntity source = sheet(1L, line(FIRST, "2", "袖"), line(SECOND, "3", "袖"));
    private final IeCopy append = new IeCopy(2L, 2, 1L, 2, List.of(SECOND, FIRST), false, List.of(21L));
    private final IeCopy replace = new IeCopy(2L, 2, 1L, 2, List.of(SECOND), true, List.of(21L));

    private ProductPatternEntity copy(IeCopy input) {
        return ProductPatternService.copiedIeRows(target, source, input, 1, true);
    }

    /** 组内选中顺序相反也按来源排序。旧审批、价格和尺寸均不变，新动作不复制动态值。 */
    @Test
    void appendsInSourceOrderAndKeepsOriginalPrices() {
        target.getActions().getFirst().setNodeApproved(true);
        source.getActions().forEach(line -> {
            line.setNodeApproved(true);
            line.setRowExtensions(Map.of("x", List.of("人员")));
        });
        source.setApproved(true);
        source.setIeApproved(true);
        var row = copy(append);
        assertEquals(3, row.getActions().size());
        assertSame(target.getActions().getFirst(), row.getActions().getFirst());
        assertSame(target.getSizes(), row.getSizes());
        assertEquals(target.getItemId(), row.getItemId());
        assertFalse(row.getApproved());
        assertFalse(row.getIeApproved());
        assertEquals(0, new BigDecimal("3.64").compareTo(row.getTotalSeconds()));
        assertEquals(0, new BigDecimal("7.28").compareTo(row.getTotalPrice()));
        assertEquals(1, target.getActions().size());
        var added = row.getActions().get(1);
        assertNotEquals(FIRST, added.getId());
        assertEquals(FIRST, added.getOriginLineId());
        assertEquals(SECOND, row.getActions().getLast().getOriginLineId());
        assertEquals(1L, added.getOriginPatternId());
        assertEquals(2, added.getOriginPatternVersion());
        assertNull(added.getNodeApproved());
        assertNull(added.getRowExtensions());
        assertEquals("人员", source.getActions().getFirst().getRowExtensions().get("x").getFirst());
        assertThrows(BusinessException.class, () -> ProductPatternService.copiedIeRows(row, source,
                new IeCopy(2L, 2, 1L, 2, List.of(FIRST), false, row.getActions().stream().map(Line::getId).toList()), 1, false));
    }

    /** 覆盖明确选中一行。旧版只有一个原行，缺少它或源键不在原单均不能清空目标。 */
    @Test
    void replacesExplicitlyAndRejectsMissingOrForeignRows() throws Exception {
        var result = copy(replace);
        assertEquals(1, result.getActions().size());
        assertEquals(SECOND, result.getActions().getFirst().getOriginLineId());
        assertEquals(0, new BigDecimal("2.4").compareTo(result.getTotalPrice()));
        assertEquals(21L, target.getActions().getFirst().getId());
        var mapper = new ObjectMapper();
        var payload = mapper.readTree(mapper.writeValueAsString(replace));
        assertTrue(payload.path("lineIds").get(0).isTextual());
        assertEquals(replace, mapper.treeToValue(payload, IeCopy.class));
        for (var input : List.of(
                new IeCopy(2L, 2, 1L, 1, List.of(FIRST), true, List.of(21L)),
                new IeCopy(2L, 3, 1L, 2, List.of(FIRST), false, List.of(21L)),
                new IeCopy(2L, 2, 1L, 2, List.of(FIRST), true, List.of()),
                new IeCopy(2L, 2, 1L, 2, List.of(), true, List.of(21L)),
                new IeCopy(2L, 2, 1L, 2, List.of(FIRST, FIRST), true, List.of(21L)),
                new IeCopy(2L, 2, 1L, 2, List.of(FIRST, 21L), false, List.of(21L)))) {
            assertThrows(BusinessException.class, () -> copy(input));
        }
    }

    /** 库引用、审核锁、已审批组输入、动作号冲突、错误合计和同单复制一律拒绝。 */
    @Test
    void preservesBusinessLocks() {
        target.setBankId(4L);
        assertThrows(BusinessException.class, () -> copy(append));
        target.setBankId(null);
        target.setApproved(true);
        assertThrows(BusinessException.class, () -> copy(append));
        target.setApproved(false);
        target.setIeApproved(true);
        assertThrows(BusinessException.class, () -> copy(append));
        target.setIeApproved(false);
        var original = target.getActions().getFirst();
        original.setNodeApproved(true);
        assertThrows(BusinessException.class, () -> copy(replace));
        original.setNode("袖");
        assertThrows(BusinessException.class, () -> copy(append));
        original.setNodeApproved(false);
        original.setNode("领");
        original.setSequence("2");
        assertThrows(BusinessException.class, () -> copy(append));
        assertEquals(3, ProductPatternService.copiedIeRows(target, source, append, 1, false).getActions().size());
        assertThrows(BusinessException.class, () -> ProductPatternService.copiedIeRows(target, target, append, 1, false));
        source.setTotalPrice(BigDecimal.ZERO);
        assertThrows(BusinessException.class, () -> copy(replace));
    }

    /** 通过真实 Spring 事务拦截器，仅模拟持久层与授权上下文，不连接数据库。 */
    @SuppressWarnings("unchecked")
    private static final class Fixture {
        private final ProductPatternDao dao = mock(ProductPatternDao.class);
        private final PageDesignService design = mock(PageDesignService.class);
        private final FieldAccess fields = mock(FieldAccess.class);
        private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
        private final SimpleTransactionStatus status = new SimpleTransactionStatus();
        private final LambdaQueryChainWrapper<ProductItemEntity> chain = mock(LambdaQueryChainWrapper.class, RETURNS_SELF);
        private final ProductPatternService service;

        private Fixture(ProductPatternEntity first, ProductPatternEntity second) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "pattern-ie"), ProductPatternEntity.class);
            var resolver = mock(DataScopeResolver.class);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 8L, List.of())
                    .withProductStage(ResolvedDataScope.ProductStage.BOTH));
            var scopes = mock(DataScopeOperations.class, invocation -> invocation.getArgument(0));
            var items = mock(ProductItemService.class);
            when(items.lambdaQuery()).thenReturn(chain);
            // 泛型链式接口的擦除返回值可能是 Object，须显式衔接条件及行锁。
            doReturn(chain).when(chain).eq(any(), any());
            doReturn(chain).when(chain).last("FOR SHARE");
            var active = new ProductItemEntity();
            active.setDisabledFlag(false);
            when(chain.one()).thenReturn(active);
            when(dao.selectOne(any())).thenReturn(first, second);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canEdit(anyString(), anyString())).thenReturn(true);
            ObjectProvider<AutomationService> config = mock(ObjectProvider.class);
            var policy = mock(AutomationService.class);
            when(policy.get(any())).thenAnswer(call -> {
                AutomationService.Key<?> key = call.getArgument(0);
                return "patternTimeDigits".equals(key.code()) ? BigDecimal.ONE : Boolean.TRUE;
            });
            when(config.getObject()).thenReturn(policy);
            var raw = new ProductPatternService(dao, fields, design, scopes, resolver, items, null, null, null, null, config);
            when(manager.getTransaction(any())).thenReturn(status);
            var interceptor = new TransactionInterceptor();
            interceptor.setTransactionManager(manager);
            interceptor.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
            interceptor.afterPropertiesSet();
            var proxy = new ProxyFactory(raw);
            proxy.setProxyTargetClass(true);
            proxy.addAdvice(interceptor);
            service = (ProductPatternService) proxy.getProxy();
        }

        private void rolledBack() {
            verify(manager).rollback(status);
            verify(manager, never()).commit(any());
        }
    }

    /** 显式赋予经办人操作权限，不模拟管理员绕过。 */
    private UserPermission permissions() {
        var permissions = new UserPermission();
        permissions.setPermissionList(List.of("product:item:query", "product:pattern:query", "product:pattern:copyIe",
                "product:pattern:copy", "product:pattern:update"));
        return permissions;
    }

    /** 双方按键升序加锁，只有目标更新，原行动态值跟随原键。 */
    @Test
    void updatesOnlyTargetAndCommitsOnce() {
        try (var context = mockStatic(RequestUtil.class)) {
            context.when(RequestUtil::getUserPermission).thenReturn(permissions());
            var f = new Fixture(source, target);
            when(f.dao.update(any(ProductPatternEntity.class), any())).thenReturn(1);
            assertEquals(2L, f.service.copyIePattern(append));
            var capture = ArgumentCaptor.forClass(ProductPatternEntity.class);
            verify(f.dao).update(capture.capture(), any());
            assertEquals(2L, capture.getValue().getId());
            assertEquals(3, capture.getValue().getActions().size());
            verify(f.chain, times(2)).one();
            verify(f.design).saveRows(eq("productPattern"), eq(2L), eq("actions"), anyList(),
                    eq(java.util.Arrays.asList(21L, null, null)), anyList(), eq(false));
            verify(f.manager).commit(f.status);
            verify(f.manager, never()).rollback(any());
            context.verify(() -> RequestUtil.requireOpenRoute("GET /openapi/product/pattern/{id}"));
            context.verify(() -> RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}"));
        }
    }

    /** 失权、来源不可见和目标任一旧动作动态值均阻断。不得先写入部分新行。 */
    @Test
    void deniesRestrictedSourcesAndOccupiedTargets() {
        try (var context = mockStatic(RequestUtil.class)) {
            var granted = permissions();
            context.when(RequestUtil::getUserPermission).thenReturn(granted);
            var hidden = new Fixture(source, target);
            when(hidden.fields.canView("productPattern", "rate")).thenReturn(false);
            assertThrows(BusinessException.class, () -> hidden.service.copyIePattern(append));
            hidden.rolledBack();
            verifyNoInteractions(hidden.dao, hidden.design);
            var readOnly = new Fixture(source, target);
            when(readOnly.fields.canEdit("productPattern", "seconds")).thenReturn(false);
            assertThrows(BusinessException.class, () -> readOnly.service.copyIePattern(append));
            readOnly.rolledBack();
            verifyNoInteractions(readOnly.dao, readOnly.design);
            var missing = new Fixture(null, target);
            assertThrows(BusinessException.class, () -> missing.service.copyIePattern(append));
            missing.rolledBack();
            verifyNoInteractions(missing.design);
            var child = new ProductItemEntity();
            child.setDisabledFlag(false);
            child.setOwnerSetId(9L);
            var independent = new ProductItemEntity();
            independent.setDisabledFlag(false);
            for (boolean childIsSource : List.of(true, false)) {
                var nested = new Fixture(source, target);
                when(nested.chain.one()).thenReturn(childIsSource ? independent : child, childIsSource ? child : independent);
                assertThrows(BusinessException.class, () -> nested.service.copyIePattern(append));
                nested.rolledBack();
                verifyNoInteractions(nested.design);
            }
            var occupied = new Fixture(source, target);
            when(occupied.dao.occupiedAction(2L, List.of(21L))).thenReturn(21L);
            assertThrows(BusinessException.class, () -> occupied.service.copyIePattern(replace));
            occupied.rolledBack();
            verifyNoInteractions(occupied.design);
            var denied = new Fixture(source, target);
            granted.setPermissionList(List.of("product:item:query", "product:pattern:query", "product:pattern:update", "product:pattern:copy"));
            assertThrows(BusinessException.class, () -> denied.service.copyIePattern(append));
            denied.rolledBack();
            verifyNoInteractions(denied.dao, denied.design);
        }
    }

    /** 明细已走到保存阶段后，模拟最后一次带版本的主表更新失败，必须调用回滚且不得提交。 */
    @Test
    void staleHeadRollsBackAfterDynamicValues() {
        try (var context = mockStatic(RequestUtil.class)) {
            context.when(RequestUtil::getUserPermission).thenReturn(permissions());
            var f = new Fixture(source, target);
            // 模拟查询无原动作占用，确认先写动态列再触发主表乐观锁失败。
            when(f.dao.occupiedAction(2L, List.of(21L))).thenReturn(null);
            when(f.design.saveRows(eq("productPattern"), eq(2L), eq("actions"), anyList(), anyList(), anyList(), eq(false))).thenReturn(true);
            when(f.dao.update(any(ProductPatternEntity.class), any())).thenReturn(0);
            assertThrows(BusinessException.class, () -> f.service.copyIePattern(replace));
            var order = inOrder(f.design, f.dao, f.manager);
            order.verify(f.dao).occupiedAction(2L, List.of(21L));
            order.verify(f.design).saveRows(eq("productPattern"), eq(2L), eq("actions"), anyList(), anyList(), anyList(), eq(false));
            order.verify(f.dao).update(any(ProductPatternEntity.class), any());
            order.verify(f.manager).rollback(f.status);
            f.rolledBack();
        }
    }
}
