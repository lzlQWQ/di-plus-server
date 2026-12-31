package com.diluxue.diplus.boot.module.business.externalrecord.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.externalrecord.dao.ExternalRecordDao;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordUpdateDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.entity.ExternalRecordEntity;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.model.ExternalRecordLine;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import javax.sql.DataSource;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 真实 Spring 提交、回滚与本地更正服务，JDBC 和持久层均为内存替身。 */
class ExternalRecordLocalTest {
    /** 只用于观察事务真实提交或回滚。 */
    private final Connection connection = mock(Connection.class);
    /** 模拟单一来源的已办记录。 */
    private final ExternalRecordEntity row = new ExternalRecordEntity();
    /** 事务模板不连接实际数据库。 */
    private TransactionTemplate transaction;

    /** 构造本地请求和真实的事务同步环境。 */
    @BeforeEach
    void prepare() throws Exception {
        var source = mock(DataSource.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.getAutoCommit()).thenReturn(true);
        transaction = new TransactionTemplate(new DataSourceTransactionManager(source));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        row.setKind("partnerBank");
        row.setId(71L);
        row.setAccountId(41L);
        row.setAppId("application-a");
        row.setExternalId("source-only");
        row.setVersion(8);
        row.setSourceVersion(4L);
        row.setDocNo("document");
        row.setTitle("原资料");
        row.setCompletedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        row.setWithdrawn(false);
        row.setCreateBy(91L);
        row.setDepartmentId(22L);
    }

    /** 不把事务标记和会话留给后续用例。 */
    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
        RequestUtil.remove();
    }

    /** 实际更正服务在无变化、旧版、已撤回和回滚时均不得留下可消费标记。 */
    @Test
    void onlyRealChangesSurvivingCommitPublishOneMarker() throws Exception {
        // 不连接 MySQL，仅初始化 Lambda 条件所需的列信息。
        if (TableInfoHelper.getTableInfo(ExternalRecordEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "local"),
                    ExternalRecordEntity.class);
        }
        var dao = mock(ExternalRecordDao.class);
        when(dao.selectOne(any(), eq(true))).thenReturn(row);
        when(dao.update(any(ExternalRecordEntity.class), any())).thenReturn(1);
        var fields = mock(FieldAccess.class);
        when(fields.merge(any(ExternalRecordUpdateDTO.class), any(ExternalRecordUpdateDTO.class))).thenAnswer(call -> {
            var merged = BeanUtil.copy(call.getArgument(0), ExternalRecordUpdateDTO.class);
            merged.setTitle(call.getArgument(1, ExternalRecordUpdateDTO.class).getTitle());
            return merged;
        });
        var service = new ExternalRecordService(null, fields, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        var input = new ExternalRecordUpdateDTO();
        input.setId(row.getId());
        input.setVersion(row.getVersion());
        input.setTitle(row.getTitle());
        try (var permissions = mockStatic(StpAdminUtil.class)) {
            permissions.when(() -> StpAdminUtil.hasPermission("partner:bank:query")).thenReturn(true);
            transaction.executeWithoutResult(state -> assertEquals("71", service.updateLocal(row.getKind(), input)));
            verify(dao, never()).update(any(ExternalRecordEntity.class), any());
            assertNull(ExternalRecordService.takeLocalEdit());
            input.setTitle("更正后");
            input.setVersion(7);
            assertThrows(BusinessException.class, () -> service.updateLocal(row.getKind(), input));
            input.setVersion(8);
            row.setWithdrawn(true);
            assertThrows(BusinessException.class, () -> service.updateLocal(row.getKind(), input));
            row.setWithdrawn(false);
            assertNull(ExternalRecordService.takeLocalEdit());
            // 回滚发生在实际写入和事务同步注册之后。
            transaction.executeWithoutResult(state -> {
                assertEquals("71", service.updateLocal(row.getKind(), input));
                assertNull(ExternalRecordService.takeLocalEdit());
                state.setRollbackOnly();
            });
            verify(connection).rollback();
            assertNull(ExternalRecordService.takeLocalEdit());
            transaction.executeWithoutResult(state -> {
                service.updateLocal(row.getKind(), input);
                assertNull(ExternalRecordService.takeLocalEdit());
            });
            verify(connection, times(2)).commit();
            assertEquals(new ExternalRecordService.LocalEdit("partnerBank", 71L, 9, "application-a", 41L,
                    Set.of("title")), ExternalRecordService.takeLocalEdit());
            assertNull(ExternalRecordService.takeLocalEdit());
        }
    }

    /** 明细按实际变化列核验，不得以未修改的公开列替代隐藏的数量列。 */
    @Test
    void onlyChangedColumnsSurviveAndNoTransactionProducesNothing() {
        var original = new ExternalRecordLine();
        original.setItemCode("same");
        original.setQuantity("10");
        row.setLines(List.of(original));
        var changed = BeanUtil.copy(original, ExternalRecordLine.class);
        changed.setQuantity("11");
        var patch = new ExternalRecordEntity();
        patch.setLines(List.of(changed));
        ExternalRecordService.onLocalCommit(row, patch);
        assertNull(ExternalRecordService.takeLocalEdit());
        transaction.executeWithoutResult(ignored -> ExternalRecordService.onLocalCommit(row, patch));
        assertEquals(Set.of("quantity"), ExternalRecordService.takeLocalEdit().fields());
    }

    /** 客户价等已办快照按原模块隔离，撤销款号查看不应把已办记录当作真实款号读取或更正。 */
    @Test
    void externalProductSnapshotsKeepAccountAndOwnerScopeWithoutJoiningCurrentItems() {
        if (TableInfoHelper.getTableInfo(ExternalRecordEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "external-product"),
                    ExternalRecordEntity.class);
        }
        var resolver = mock(DataScopeResolver.class);
        var type = DataScopeTypeEnum.PRODUCT_ITEM;
        when(resolver.resolve(type)).thenReturn(new ResolvedDataScope(SELF, 41L, List.of())
                .withProductStage(ResolvedDataScope.ProductStage.NONE));
        var operations = new DataScopeOperations(resolver);
        var modules = ExternalRecordModule.values().stream().filter(module -> module.scope() == type)
                .map(ExternalRecordModule::name).toList();
        assertTrue(modules.containsAll(List.of("productItem", "productBarcode", "productPrice", "productItemRoute", "productCustomerPrice")));
        for (String kind : modules) {
            var query = Wrappers.lambdaQuery(ExternalRecordEntity.class)
                    .eq(ExternalRecordEntity::getKind, kind).eq(ExternalRecordEntity::getAccountId, 41L);
            var change = Wrappers.lambdaUpdate(ExternalRecordEntity.class)
                    .eq(ExternalRecordEntity::getKind, kind).eq(ExternalRecordEntity::getAccountId, 41L);
            operations.query(query, type, ExternalRecordEntity::getDepartmentId, ExternalRecordEntity::getCreateBy);
            operations.update(change, type, ExternalRecordEntity::getDepartmentId, ExternalRecordEntity::getCreateBy);
            for (String sql : List.of(query.getSqlSegment(), change.getSqlSegment())) {
                assertTrue(sql.contains("kind") && sql.contains("account_id") && sql.contains("create_by"), sql);
                assertFalse(sql.contains("design_flag") || sql.contains("1 = 0"), sql);
            }
        }
        assertThrows(BusinessException.class, () -> operations.read(Wrappers.lambdaQuery(ExternalRecordEntity.class),
                type, ExternalRecordEntity::getDepartmentId, ExternalRecordEntity::getCreateBy));
    }

    /** 权限解析后的本人、部门、组合和拒绝范围与已办查询保持一致。 */
    @Test
    void dedicatedAccountDoesNotInheritTheDelegatesOwnRecords() {
        assertTrue(ExternalRecordService.includes(new ResolvedDataScope(ALL, 41L, List.of()), row));
        assertFalse(ExternalRecordService.includes(new ResolvedDataScope(SELF, 41L, List.of()), row));
        assertTrue(ExternalRecordService.includes(new ResolvedDataScope(SELF, 91L, List.of()), row));
        assertTrue(ExternalRecordService.includes(new ResolvedDataScope(DEPARTMENTS, 41L, List.of(22L)), row));
        assertFalse(ExternalRecordService.includes(new ResolvedDataScope(DEPARTMENTS, 41L, List.of(23L)), row));
        assertTrue(ExternalRecordService.includes(new ResolvedDataScope(SELF_OR_DEPARTMENTS, 91L, List.of(23L)), row));
        assertFalse(ExternalRecordService.includes(new ResolvedDataScope(NONE, 41L, List.of()), row));
        assertFalse(ExternalRecordService.includes(null, row));
    }
}
