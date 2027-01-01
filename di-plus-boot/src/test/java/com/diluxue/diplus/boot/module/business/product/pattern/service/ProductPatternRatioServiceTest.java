package com.diluxue.diplus.boot.module.business.product.pattern.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.pattern.dao.ProductPatternDao;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternRatioDTO;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternEntity;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.entity.ProductPatternRatioEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.SimpleTransactionStatus;
import static com.diluxue.diplus.boot.module.business.product.pattern.service.ProductPatternRatiosTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 用原版单服务和 Spring 事务代理验证访问、锁内版本、动态值授权失败和逆向保护。
 * @author Codex
 * @since 2027/01/01
 */
class ProductPatternRatioServiceTest {
    /** 不使用管理员旁路的最小查询权限。 */
    private static UserPermission grants(String... extra) {
        // 每次得到独立会话，不复用上一用例授权。
        var access = new UserPermission();
        // 模拟当前授权人的显式查询和已选择的附加操作。
        var actions = new java.util.ArrayList<>(List.of("product:pattern:query", "product:item:query"));
        actions.addAll(List.of(extra));
        access.setPermissionList(actions);
        return access;
    }

    /** 原有两侧主档均为正常独立记录，仅边界 DAO 和事务管理器由替身承接。 */
    private static final class Fixture {
        /** 单版默认草稿。 */
        final ProductPatternEntity head = pattern();
        /** 版单的真正关联款号。 */
        final ProductItemEntity parent = item();
        /** 版单与系数共用持久化入口。 */
        final ProductPatternDao dao = mock(ProductPatternDao.class);
        /** 查询全部未删除款码。 */
        final ProductItemDao sizes = mock(ProductItemDao.class);
        /** 模拟每个具体字段的权限。 */
        final FieldAccess fields = mock(FieldAccess.class);
        /** 仅动态行变动参与本次写入。 */
        final PageDesignService design = mock(PageDesignService.class);
        /** 真实事务拦截器委托的事务管理器。 */
        final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
        /** 逐例独立的事务完成状态。 */
        final SimpleTransactionStatus status = new SimpleTransactionStatus();
        /** 经事务代理的业务实例。 */
        final ProductPatternRatioService service;

        /** 初始化版单原服务、来源、字段、动态值及真实事务拦截器。 */
        @SuppressWarnings("unchecked")
        Fixture() {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "pattern-ratios"), ProductPatternEntity.class);
            // 显式选择本款两种状态的查询来源。
            var resolver = mock(DataScopeResolver.class);
            when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 8L, List.of())
                    .withProductStage(ResolvedDataScope.ProductStage.BOTH));
            // 版单自带来源子查询，测试用范围只传回原包装器。
            var scopes = mock(DataScopeOperations.class, invocation -> invocation.getArgument(0));
            // 泛型链式接口需显式返回原实例以承接加锁条件。
            LambdaQueryChainWrapper<ProductItemEntity> chain = mock(LambdaQueryChainWrapper.class);
            doReturn(chain).when(chain).eq(any(), any());
            doReturn(chain).when(chain).last("FOR SHARE");
            when(chain.one()).thenReturn(parent);
            // 原版单服务和尺码服务使用同一批真实关联键。
            var items = mock(ProductItemService.class);
            when(items.lambdaQuery()).thenReturn(chain);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canEdit(anyString(), anyString())).thenReturn(true);
            when(dao.selectOne(any())).thenReturn(head);
            when(dao.ratioRows(eq(2L), anyBoolean())).thenReturn(List.of(stored(false)));
            when(sizes.readSizes(eq(4L), eq(false), any())).thenReturn(List.of(size(FIRST, "01", false), size(SECOND, "02", false)));
            when(dao.updateRatio(any(), eq(false))).thenReturn(1);
            when(dao.insertRatio(any())).thenReturn(1);
            when(dao.update(any(ProductPatternEntity.class), any())).thenReturn(1);
            // 版单权限与审批状态复用正式方法。
            var owner = new ProductPatternService(dao, fields, design, scopes, resolver, items, null, null, null, null, null);
            // 真实业务对象不持有外部连接。
            var raw = new ProductPatternRatioService(owner, dao, sizes, fields, design, resolver);
            when(manager.getTransaction(any())).thenReturn(status);
            // 按服务方法实际注解开启事务。
            var interceptor = new TransactionInterceptor();
            interceptor.setTransactionManager(manager);
            interceptor.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
            interceptor.afterPropertiesSet();
            // 通过类代理保留实际拦截效果。
            var factory = new ProxyFactory(raw);
            factory.setProxyTargetClass(true);
            factory.addAdvice(interceptor);
            service = (ProductPatternRatioService) factory.getProxy();
        }

        /** 被拒绝时只能回滚，不得提交。 */
        void rolledBack() {
            verify(manager).rollback(status);
            verify(manager, never()).commit(any());
        }
    }

    /** 构造同版单手工修改。 */
    private static ProductPatternRatioDTO change() {
        return new ProductPatternRatioDTO(3, 5, List.of(line(FIRST, "2")));
    }

    /** 只读无修改权，另核合计和工作簿仅返回已存行。 */
    @Test
    void filtersTotalAndWorkbookAndRequiresImportAction() {
        try (var context = mockStatic(RequestUtil.class)) {
            context.when(RequestUtil::getUserPermission).thenReturn(grants());
            // 合计撤权不影响其余可见内容。
            var reader = new Fixture();
            when(reader.fields.canView("productPattern", "ratioTotal")).thenReturn(false);
            assertNull(reader.service.detail(2L).total());
            assertEquals(1, reader.service.sheet(2L, false).getSizeRatios().size());
            verify(reader.dao, times(2)).ratioRows(2L, false);
            verify(reader.dao, never()).updateRatio(any(), anyBoolean());
            context.verify(() -> RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}"), times(2));
            context.verify(() -> RequestUtil.requireOpenRoute("GET /openapi/product/pattern/{id}/size-ratios"));
            // 缺少编辑权不能用普通查询绕过。
            var noEdit = new Fixture();
            assertThrows(BusinessException.class, () -> noEdit.service.save(2L, change()));
            noEdit.rolledBack();
            // 通用动态列导入权不等同业务导入，读模板和最终提交都需重新核权。
            context.when(RequestUtil::getUserPermission).thenReturn(grants("product:pattern:update", "product:pattern:import"));
            // 模拟仅有普通明细导入授权的岗位。
            var noImport = new Fixture();
            assertThrows(BusinessException.class, () -> noImport.service.importSource(2L, 3, 5));
            assertThrows(BusinessException.class, () -> noImport.service.saveImported(2L, 3, 5, change().rows()));
            verifyNoInteractions(noImport.sizes);
        }
    }

    /** 明细字段、关联来源和两类审核任一不允许时，不进入款码或动态写入。 */
    @Test
    void refusesHiddenOrLockedRecordsBeforeWriting() {
        try (var context = mockStatic(RequestUtil.class)) {
            context.when(RequestUtil::getUserPermission).thenReturn(grants("product:pattern:update"));
            for (var key : List.of("sizes", "sizeName", "ratio", "sizeRatios", "ratioCoefficient", "ratioItemSizeId")) {
                // 每轮只撤销一项，以免控制器成功掩盖服务层漏检。
                var denied = new Fixture();
                when(denied.fields.canView("productPattern", key)).thenReturn(false);
                assertThrows(BusinessException.class, () -> denied.service.save(2L, change()));
                denied.rolledBack();
                verifyNoInteractions(denied.sizes, denied.design);
            }
            for (var key : List.of("sizeRatios", "ratioCoefficient")) {
                // 可看不可改也不允许提交。
                var denied = new Fixture();
                when(denied.fields.canEdit("productPattern", key)).thenReturn(false);
                assertThrows(BusinessException.class, () -> denied.service.save(2L, change()));
                denied.rolledBack();
            }
            for (var key : List.of("approved", "ie", "owner", "disabled", "version", "itemVersion", "scope", "size")) {
                // 各业务条件单独失败，其他条件均有效。
                var blocked = new Fixture();
                switch (key) {
                    case "approved" -> blocked.head.setApproved(true);
                    case "ie" -> blocked.head.setIeApproved(true);
                    case "owner" -> blocked.parent.setOwnerSetId(10L);
                    case "disabled" -> blocked.parent.setDisabledFlag(true);
                    case "version" -> blocked.head.setVersion(4);
                    case "itemVersion" -> blocked.parent.setVersion(6);
                    case "scope" -> when(blocked.dao.selectOne(any())).thenReturn(null);
                    case "size" -> when(blocked.fields.canView("productItemSize", "disabledFlag")).thenReturn(false);
                    default -> fail();
                }
                assertThrows(BusinessException.class, () -> blocked.service.save(2L, change()));
                blocked.rolledBack();
                verifyNoInteractions(blocked.sizes, blocked.design);
            }
        }
    }

    /** 普通保存只修改指定行，保留其他来源和历史值。 */
    @Test
    void updatesCurrentRecordAndRespectsNoOpsAndClear() {
        try (var context = mockStatic(RequestUtil.class)) {
            context.when(RequestUtil::getUserPermission).thenReturn(grants("product:pattern:update"));
            context.when(RequestUtil::getRequestUserId).thenReturn(8L);
            // 相同系数无动态变动不增加主档版本。
            var same = new Fixture();
            same.service.save(2L, new ProductPatternRatioDTO(3, 5, List.of(line(FIRST, "1.25"))));
            verify(same.dao, never()).updateRatio(any(), anyBoolean());
            verify(same.dao, never()).update(any(ProductPatternEntity.class), any());
            verify(same.manager).commit(same.status);
            // 显式清除按稳定行键删除动态列，不动另一尺码。
            var clearOne = new Fixture();
            assertEquals(2L, clearOne.service.save(2L, new ProductPatternRatioDTO(3, 5, List.of(clear(FIRST)))));
            // 用实际主键、归属与乐观版本判断写入目标。
            var captured = ArgumentCaptor.forClass(ProductPatternRatioEntity.class);
            verify(clearOne.dao).updateRatio(captured.capture(), eq(false));
            assertEquals(11L, captured.getValue().getId());
            assertEquals(7, captured.getValue().getVersion());
            assertEquals(2L, captured.getValue().getPatternId());
            assertTrue(captured.getValue().getDeleted());
            verify(clearOne.design).saveRowChanges(eq("productPattern"), eq(2L), eq("sizeRatios"),
                    eq(List.of()), eq(List.of()), eq(List.of()), eq(Set.of(11L)));
            verify(clearOne.dao).update(any(ProductPatternEntity.class), any());
            verify(clearOne.manager).commit(clearOne.status);
        }
    }

    /** 即使走最终导入事务，也不能通过文件清除、注入动态值或绕过版本。 */
    @Test
    void guardsImportAtFinalTransactionBoundary() {
        try (var context = mockStatic(RequestUtil.class)) {
            context.when(RequestUtil::getUserPermission).thenReturn(grants("product:pattern:update", "product:pattern:importSizeRatios"));
            for (var invalid : List.of(clear(FIRST), new ProductPatternRatioDTO.Row(FIRST, 6, "0", false, Map.of("x", List.of("y"))))) {
                // 公开导入入口仅传入准备完成的业务值。
                var blocked = new Fixture();
                assertThrows(BusinessException.class, () -> blocked.service.saveImported(2L, 3, 5, List.of(invalid)));
                blocked.rolledBack();
                verifyNoInteractions(blocked.dao);
            }
            // 预检成功后原单已变，新的事务不得使用旧版强行覆盖。
            var stale = new Fixture();
            stale.service.importSource(2L, 3, 5);
            stale.head.setVersion(4);
            assertThrows(BusinessException.class, () -> stale.service.saveImported(2L, 3, 5, change().rows()));
            verify(stale.dao, never()).updateRatio(any(), anyBoolean());
        }
    }

    /** 任意末段失败都使责任事务回滚，包括系数版本、动态授权与主单并发冲突。 */
    @Test
    void rollsBackAllChangesOnLateRowsOrHeadFailure() {
        try (var context = mockStatic(RequestUtil.class)) {
            context.when(RequestUtil::getUserPermission).thenReturn(grants("product:pattern:update", "product:pattern:importSizeRatios"));
            context.when(RequestUtil::getRequestUserId).thenReturn(8L);
            for (var scenario : List.of("last", "dynamic", "head")) {
                // 首行新增成功，再模拟后续失败。
                var f = new Fixture();
                if ("last".equals(scenario)) when(f.dao.updateRatio(any(), eq(false))).thenReturn(0);
                if ("dynamic".equals(scenario)) when(f.design.saveRowChanges(anyString(), anyLong(), anyString(),
                        anyList(), anyList(), anyList(), anySet())).thenThrow(new BusinessException("动态列不可编辑"));
                if ("head".equals(scenario)) when(f.dao.update(any(ProductPatternEntity.class), any())).thenReturn(0);
                // 两行必须共享同一个事务。
                var input = List.of(line(SECOND, "0"), line(FIRST, "2.5"));
                assertThrows(BusinessException.class, () -> f.service.saveImported(2L, 3, 5, input));
                // 模拟 DAO 可以确认实际执行顺序与事务结束方式。
                var order = inOrder(f.dao, f.design, f.manager);
                order.verify(f.dao).ratioRows(2L, true);
                order.verify(f.dao).insertRatio(any());
                order.verify(f.dao).updateRatio(any(), eq(false));
                if (!"last".equals(scenario)) {
                    order.verify(f.design).saveRowChanges(eq("productPattern"), eq(2L), eq("sizeRatios"),
                            anyList(), anyList(), anyList(), eq(Set.of()));
                }
                if ("head".equals(scenario)) order.verify(f.dao).update(any(ProductPatternEntity.class), any());
                order.verify(f.manager).rollback(f.status);
                f.rolledBack();
            }
        }
    }
}
