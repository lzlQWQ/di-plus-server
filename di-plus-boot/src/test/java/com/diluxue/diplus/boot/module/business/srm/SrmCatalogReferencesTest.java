package com.diluxue.diplus.boot.module.business.srm;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.srm.directory.dao.SrmDirectoryDao;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryEntity;
import com.diluxue.diplus.boot.module.business.srm.directory.service.impl.SrmDirectoryServiceImpl;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationStatus;
import com.diluxue.diplus.boot.module.business.srm.relation.dao.RelationChangeDao;
import com.diluxue.diplus.boot.module.business.srm.relation.dao.RelationDao;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationChangeEntity;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationEntity;
import com.diluxue.diplus.boot.module.business.srm.relation.service.impl.RelationServiceImpl;
import com.diluxue.diplus.boot.module.business.srm.rules.dao.SrmRuleDao;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.entity.SrmRuleEntity;
import com.diluxue.diplus.boot.module.business.srm.rules.service.impl.SrmRuleServiceImpl;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 供货分类、规则版本、供货组合和变更申请按主键批量授权，覆盖空列表、身份、待办及数据范围。
 * @author Codex
 * @since 2026/12/30
 */
class SrmCatalogReferencesTest {

    /** 初始化仅有查询权的普通员工及本地映射，不访问数据库。 */
    @BeforeEach
    void setUp() {
        // 映射用于检查发送给持久层的真实列名及条件。
        for (var type : List.of(SrmDirectoryEntity.class, SrmRuleEntity.class, RelationEntity.class, RelationChangeEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            }
        }
        // 普通账号不能因为管理员标记跳过任一来源的权限判断。
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(21L);
        RequestUtil.setRequestUser(actor);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        var grants = mock(UserPermission.class);
        when(grants.getPermissionList()).thenReturn(List.of("srm:directory:query", "srm:rules:query", "srm:relation:query"));
        RequestUtil.setPermissionSource(() -> grants);
    }

    /** 每例结束清理权限及应用上下文。 */
    @AfterEach
    void tearDown() {
        RequestUtil.remove();
    }

    /** 两项主键必须都在同一条查询内，并且不读取业务内容。 */
    private void assertKeys(LambdaQueryWrapper<?> wrapper) {
        // 先构造真实条件，再核对 MyBatis-Plus 绑定的参数值。
        assertEquals("id", wrapper.getSqlSelect());
        assertTrue(wrapper.getSqlSegment().contains("id IN"));
        assertTrue(wrapper.getParamNameValuePairs().values().containsAll(List.of(7L, 8L)));
    }

    /** 供货分类与评分规则各只取真实主档，错源、缺权、空集合均不触发额外查询。 */
    @Test
    void sharedCatalogsUseOnlyTheirOwnPrimaryKeys() {
        // 分别注入目录与规则版本映射，不配置公司设置、评分项和映射子行依赖。
        var categories = mock(SrmDirectoryDao.class);
        var rules = mock(SrmRuleDao.class);
        var directory = new SrmDirectoryServiceImpl(null, null, null, null, null, null, null);
        var versions = new SrmRuleServiceImpl(null, null, null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(directory, "baseMapper", categories);
        ReflectionTestUtils.setField(versions, "baseMapper", rules);
        // 无主键只返回元数据，列表与规则即使存在相同编号也不互相替代。
        assertEquals(Set.of(PageModule.srmDirectory), directory.referenceModules());
        assertEquals(Set.of(PageModule.srmRules), versions.referenceModules());
        assertTrue(directory.referenceIds(PageModule.srmDirectory, List.of()).isEmpty());
        assertTrue(versions.referenceIds(PageModule.srmRules, List.of()).isEmpty());
        assertThrows(BusinessException.class, () -> directory.referenceIds(PageModule.srmRules, List.of(7L)));
        verifyNoInteractions(categories, rules);
        // 每个数据源只返回自己表中存在的记录。
        when(categories.selectList(any())).thenAnswer(call -> {
            assertKeys(call.getArgument(0));
            var category = new SrmDirectoryEntity();
            category.setId(7L);
            return List.of(category);
        });
        when(rules.selectList(any())).thenAnswer(call -> {
            assertKeys(call.getArgument(0));
            var rule = new SrmRuleEntity();
            rule.setId(8L);
            return List.of(rule);
        });
        assertEquals(List.of(7L), directory.referenceIds(PageModule.srmDirectory, List.of(7L, 8L)));
        assertEquals(List.of(8L), versions.referenceIds(PageModule.srmRules, List.of(7L, 8L)));
        // 同一请求重新核验权限，撤权后不可再读取。
        RequestUtil.setPermissionSource(null);
        assertThrows(BusinessException.class, () -> directory.referenceIds(PageModule.srmDirectory, List.of(7L)));
        assertThrows(BusinessException.class, () -> versions.referenceIds(PageModule.srmRules, List.of(8L)));
        verify(categories).selectList(any());
        verify(rules).selectList(any());
    }

    /** 缺供方权不发查询 -> 仅供应商身份 -> 原组合与单据范围在同一批查询中生效。 */
    @Test
    void relationAndChangeKeepDistinctIdentitiesAndPendingAssignments() {
        // 组合可读不等价于具备任何一种往来单位身份。
        var archives = mock(PartnerArchiveService.class);
        var relations = mock(RelationDao.class);
        var changes = mock(RelationChangeDao.class);
        var scopes = mock(DataScopeResolver.class);
        var service = new RelationServiceImpl(relations, changes, null, archives, null, null, scopes,
                null, null, null, null, null, null);
        assertEquals(Set.of(PageModule.srmRelation, PageModule.srmRelationChange), service.referenceModules());
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.srmRelation, List.of()));
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.srmRelationChange, List.of(7L)));
        // 开放入口缺少供方来源路由也不能访问，管理端空列表仍然不查主表。
        when(archives.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.srmRelation, List.of(8L)));
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        assertTrue(service.referenceIds(PageModule.srmRelationChange, List.of()).isEmpty());
        verifyNoInteractions(relations, changes, scopes);
        // 组合按供应商身份过滤，不能包含已删除或仅加工厂账号可读的档案。
        when(relations.selectList(any())).thenAnswer(call -> {
            LambdaQueryWrapper<?> query = call.getArgument(0);
            assertKeys(query);
            var sql = query.getSqlSegment();
            assertTrue(sql.contains("a.deleted=0") && sql.contains("a.id=partner_srm_relation.archive_id"));
            assertTrue(sql.contains("a.archive_type = ") && query.getParamNameValuePairs().containsValue(PartnerArchiveEnum.SUPPLIER_VALUE));
            var relation = new RelationEntity();
            relation.setId(7L);
            return List.of(relation);
        });
        // 申请使用真实部门范围与当前受派的待办并集，再限定同一供方来源。
        when(scopes.resolve(DataScopeTypeEnum.SRM_RELATION_CHANGE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 21L, List.of(31L)));
        when(changes.selectList(any())).thenAnswer(call -> {
            LambdaQueryWrapper<?> query = call.getArgument(0);
            assertKeys(query);
            var sql = query.getSqlSegment();
            assertTrue(sql.contains("a.deleted=0") && sql.contains("a.id=partner_srm_relation_change.archive_id"));
            assertTrue(sql.contains("a.archive_type=") && sql.contains("approver_id =") && sql.contains("status ="));
            assertTrue(sql.contains("OR department_id IN"));
            assertTrue(query.getParamNameValuePairs().values().containsAll(List.of(
                    PartnerArchiveEnum.SUPPLIER_VALUE, 21L, RelationStatus.PENDING, 31L)));
            var change = new RelationChangeEntity();
            change.setId(8L);
            return List.of(change);
        });
        assertEquals(List.of(7L), service.referenceIds(PageModule.srmRelation, List.of(7L, 8L)));
        assertEquals(List.of(8L), service.referenceIds(PageModule.srmRelationChange, List.of(7L, 8L)));
        verify(relations).selectList(any());
        verify(changes).selectList(any());
        verify(scopes).resolve(DataScopeTypeEnum.SRM_RELATION_CHANGE);
    }
}
