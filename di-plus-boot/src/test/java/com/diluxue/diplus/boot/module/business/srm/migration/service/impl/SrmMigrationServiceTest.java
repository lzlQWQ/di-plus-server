package com.diluxue.diplus.boot.module.business.srm.migration.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationSource;
import com.diluxue.diplus.boot.module.business.srm.migration.dao.SrmMigrationDao;
import com.diluxue.diplus.boot.module.business.srm.migration.dao.SrmMigrationLineDao;
import com.diluxue.diplus.boot.module.business.srm.score.service.SrmScoreService;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmSwitchEnum;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.springframework.test.util.ReflectionTestUtils;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationObject;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationResult;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationState;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.bo.SrmMigrationSourceBO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationAddDTO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationLineAddDTO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.dto.SrmMigrationUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.entity.SrmMigrationEntity;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.entity.SrmMigrationLineEntity;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.vo.SrmMigrationLineVO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.vo.SrmMigrationSourceVO;
import com.diluxue.diplus.boot.module.business.srm.migration.domain.vo.SrmMigrationVO;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationEntity;
import com.diluxue.diplus.boot.module.business.srm.score.constant.SrmScoreIndex;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 迁移预检的授权、重复来源、放行与只读对账约束。
 * @author Codex
 * @since 2026/12/29
 */
class SrmMigrationServiceTest {
    /** 仅有对账权时拒绝 -> 验证空集与跨模块访问 -> 复核本人批次与独立对账授权的交集。 */
    @Test
    @SuppressWarnings("unchecked")
    void referencesRequireMigrationScopeAndIndependentReconciliationPermission() {
        // 通过实际实体映射核验批次范围，不访问真实数据库。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "migration-references");
        TableInfoHelper.initTableInfo(assistant, SrmMigrationEntity.class);
        // 限定当前模拟经办人只能读取本人创建的批次。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.SRM_MIGRATION))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of()));
        // 只注入批次 DAO，引用不得访问明细和原始迁移内容。
        var mapper = mock(SrmMigrationDao.class);
        var service = new SrmMigrationServiceImpl(null, null, new DataScopeOperations(resolver), resolver, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(service, "baseMapper", mapper);
        ReflectionTestUtils.setField(service, "entityClass", SrmMigrationEntity.class);
        // 仅注册迁移批次资源。
        assertEquals(Set.of(PageModule.srmMigration), service.referenceModules());
        // 模拟普通用户及本次请求的有效授权。
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(7L);
        RequestUtil.setRequestUser(actor);
        try {
            // 缺少查询权时，即使有对账权限也拒绝读取列定义。
            var rights = new UserPermission();
            rights.setPermissionList(List.of("srm:migration:reconcile"));
            RequestUtil.setPermissionSource(() -> rights);
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.srmMigration, List.of()));
            // 授权后，仅检查空集合与错误来源不应发起全表查询。
            rights.setPermissionList(List.of("srm:migration:query"));
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.srmBid, List.of(31L)));
            assertTrue(service.referenceIds(PageModule.srmMigration, List.of()).isEmpty());
            verifyNoInteractions(mapper, resolver);
            // 两种授权都只返回真实批次主键，不回填缺失的候选。
            var batch = new SrmMigrationEntity();
            batch.setId(31L);
            when(mapper.selectList(any())).thenReturn(List.of(batch));
            assertEquals(List.of(31L), service.referenceIds(PageModule.srmMigration, List.of(31L, 32L)));
            // 追加独立对账权后仍须受本人范围约束。
            rights.setPermissionList(List.of("srm:migration:query", "srm:migration:reconcile"));
            assertEquals(List.of(31L), service.referenceIds(PageModule.srmMigration, List.of(31L, 32L)));
            // 一次授权一次查询，核验两批候选均绑定完整主键和本人条件。
            var queries = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
            verify(mapper, times(2)).selectList(queries.capture());
            for (var query : queries.getAllValues()) {
                // 数据库只读取主键，不能先加载全部批次再过滤。
                assertEquals("id", query.getSqlSelect());
                assertTrue(query.getSqlSegment().contains("id IN"));
                assertTrue(query.getSqlSegment().contains("create_by"));
                assertTrue(query.getParamNameValuePairs().values().containsAll(List.of(31L, 32L, 7L)));
            }
            // 未授权时排除对账批次，有权后可在本人的迁移范围内查询。
            var restricted = queries.getAllValues().getFirst();
            assertTrue(restricted.getSqlSegment().contains("object_type <>"));
            assertTrue(restricted.getParamNameValuePairs().containsValue(MigrationObject.RECONCILE));
            assertFalse(queries.getValue().getSqlSegment().contains("object_type"));
        } finally {
            // 清理本次模拟身份和权限。
            RequestUtil.remove();
        }
    }


    /** 缺少失败行查看权时拒绝筛选 -> 授权查询在数据库分页前过滤。 */
    @Test
    void failedBatchFilterRequiresItsOwnField() {
        // 默认不授予行数查看权，分页总数也不可探测。
        var fields = mock(FieldAccess.class);
        var service = new SrmMigrationServiceImpl(null, fields, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null);
        var query = new SrmMigrationQueryDTO();
        query.setFailedOnly(true);
        assertThrows(BusinessException.class, () -> service.queryPage(query));
        // 使用真实表元数据确认仅显式开启时追加大于零的条件。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "migration-incidents");
        TableInfoHelper.initTableInfo(assistant, SrmMigrationEntity.class);
        assertTrue(query.toWrapper().getSqlSegment().contains("fail_count >"));
        query.setFailedOnly(false);
        assertFalse(query.toWrapper().getSqlSegment().contains("fail_count >"));
    }

    /** 开关默认关闭 -> 三个执行入口拒绝、历史可读 -> 重新启用后继续执行版本验证。 */
    @Test
    void reconciliationSwitchGuardsOnlyExecutionAndKeepsHistory() {
        // 模拟当前公司有权的执行人，不建立数据库或外部连接。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "migration-switch");
        TableInfoHelper.initTableInfo(assistant, SrmMigrationEntity.class);
        var mapper = mock(SrmMigrationDao.class);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.SRM_MIGRATION))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of()));
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(actor.getDepartmentId()).thenReturn(8L);
        var fields = mock(FieldAccess.class);
        when(fields.canView(any(), any())).thenReturn(true);
        var rules = mock(SrmRuleService.class);
        var lines = mock(SrmMigrationLineDao.class);
        var service = new SrmMigrationServiceImpl(lines, fields, new DataScopeOperations(resolver), resolver,
                mock(PageDesignService.class), new JsonUtil(new LegacyJsonConfig().legacyJsonMapper()),
                null, null, null, null, null, null, null, null, null, null, null, rules);
        ReflectionTestUtils.setField(service, "baseMapper", mapper);
        ReflectionTestUtils.setField(service, "entityClass", SrmMigrationEntity.class);
        // 对账类型来自新建请求或数据库中的历史批次。
        var input = new SrmMigrationAddDTO();
        input.setSourceSystem(MigrationSource.YIZHI);
        input.setObjectType(MigrationObject.RECONCILE);
        input.setBatchNo("YZ-01");
        input.setLines(List.of(new SrmMigrationLineAddDTO()));
        var prior = new SrmMigrationEntity();
        prior.setId(19L);
        prior.setState(MigrationState.CHECKED);
        prior.setVersion(1);
        prior.setObjectType(MigrationObject.RECONCILE);
        var action = new SrmMigrationUpdateDTO();
        action.setId(19L);
        action.setVersion(0);
        RequestUtil.setRequestUser(actor);
        try {
            // 新单尚未出现时，不应提前创建任何主表或明细。
            assertTrue(assertThrows(BusinessException.class, () -> service.createPrecheck(input))
                    .getMessage().contains("未启用对账任务"));
            when(mapper.selectOne(any())).thenReturn(prior);
            assertTrue(assertThrows(BusinessException.class, () -> service.createRecheck(action))
                    .getMessage().contains("未启用对账任务"));
            assertTrue(assertThrows(BusinessException.class, () -> service.createConfirmation(action))
                    .getMessage().contains("未启用对账任务"));
            verifyNoInteractions(lines);
            // 同一条记录可读，开关恢复后回到原本的版本冲突检查。
            assertEquals(19L, service.queryDetail(19L).getId());
            when(rules.enabled(SrmSwitchEnum.RECONCILIATION.getValue())).thenReturn(true);
            assertTrue(assertThrows(BusinessException.class, () -> service.createRecheck(action))
                    .getMessage().contains("版本已变化"));
            verify(mapper, never()).insert(any(SrmMigrationEntity.class));
        } finally {
            // 避免污染其他权限测试。
            RequestUtil.remove();
        }
    }

    /** 同一批次重放 -> 检查重复确认没有评分副作用，同号不同原值必须被拒。 */
    @Test
    void replaysOnlyIdenticalBatchWithoutEffects() {
        // 使用真实的 MP 查询范围和本地批次对象，隔离外部数据库。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "migration");
        TableInfoHelper.initTableInfo(assistant, SrmMigrationEntity.class);
        var mapper = mock(SrmMigrationDao.class);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.SRM_MIGRATION))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of()));
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        var score = mock(SrmScoreService.class);
        var lines = mock(SrmMigrationLineDao.class);
        var fields = mock(FieldAccess.class);
        when(fields.canView(any(), any())).thenReturn(true);
        var service = new SrmMigrationServiceImpl(lines, fields, new DataScopeOperations(resolver), resolver,
                mock(PageDesignService.class), new JsonUtil(new LegacyJsonConfig().legacyJsonMapper()),
                null, null, null, null, null, null, null, null, score, null, null, null);
        ReflectionTestUtils.setField(service, "baseMapper", mapper);
        // 模拟 Mapper 无运行时代理元数据，显式提供真实实体。
        ReflectionTestUtils.setField(service, "entityClass", SrmMigrationEntity.class);
        // 预置已确认批次与原始请求摘要。
        var request = new SrmMigrationAddDTO();
        request.setBatchNo("W-001");
        request.setObjectType(MigrationObject.SCORE);
        request.setSourceSystem(MigrationSource.WEAVER);
        var line = new SrmMigrationLineAddDTO();
        line.setSourceId("001");
        request.setLines(List.of(line));
        var batch = new SrmMigrationEntity();
        batch.setId(9L);
        batch.setState(MigrationState.IMPORTED);
        batch.setObjectType(MigrationObject.SCORE);
        batch.setRequestDigest(ReflectionTestUtils.invokeMethod(service, "digest", request));
        when(mapper.selectOne(any())).thenReturn(batch);
        var confirmation = new SrmMigrationUpdateDTO();
        confirmation.setId(9L);
        confirmation.setVersion(0);
        RequestUtil.setRequestUser(actor);
        try {
            // 两种重放均复用原结果，变更源内容后不能共用同一批次。
            assertEquals(9L, service.createPrecheck(request).getId());
            assertEquals(MigrationState.IMPORTED, service.createConfirmation(confirmation).getState());
            line.setSourceId("002");
            assertThrows(BusinessException.class, () -> service.createPrecheck(request));
            // 原批次未命中 -> 本人部门不在授权内或无范围时，不得创建新批次。
            when(mapper.selectOne(any())).thenReturn(null);
            when(actor.getDepartmentId()).thenReturn(8L);
            when(resolver.resolve(DataScopeTypeEnum.SRM_MIGRATION))
                    .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 7L, List.of(9L)));
            assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                    () -> service.createPrecheck(request)).getErrorCode());
            // 无数据范围也必须在来源预检前拒绝。
            when(resolver.resolve(DataScopeTypeEnum.SRM_MIGRATION))
                    .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 7L, List.of()));
            assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class,
                    () -> service.createPrecheck(request)).getErrorCode());
            // 恢复已导入原批次，继续单独验证开放身份限制。
            when(resolver.resolve(DataScopeTypeEnum.SRM_MIGRATION))
                    .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of()));
            when(mapper.selectOne(any())).thenReturn(batch);
            // 开放身份即使具有管理员标志也不能走免审确认。
            RequestUtil.setOpenAccount(1L);
            assertThrows(BusinessException.class, () -> service.createConfirmation(confirmation));
            verifyNoInteractions(score);
            verify(mapper, never()).insert(any(SrmMigrationEntity.class));
        } finally {
            // 清理请求级身份，防止后续测试继承。
            RequestUtil.remove();
        }
    }

    /** 注册真实输入输出 -> 确认新增、处置与只读列互不越界。 */
    @Test
    void registersInputAndOutputSeparately() {
        // 使用正式注册的所有迁移类型，漏字段或重复声明应在构造时报错。
        var fields = new FieldAccess(SrmMigrationVO.class, SrmMigrationVO.Creation.class,
                SrmMigrationSourceVO.class, SrmMigrationLineVO.class, SrmMigrationAddDTO.class,
                SrmMigrationLineAddDTO.class, SrmMigrationUpdateDTO.class);
        assertTrue(fields.definition("srmMigrationCreate", "scores").editable());
        assertFalse(fields.definition("srmMigration", "scores").editable());
        assertTrue(fields.definition("srmMigration", "reason").editable());
        assertFalse(fields.definition("srmMigration", "failCount").editable());
    }

    /** 旧开票零值无凭证 -> 不降级，补凭证后分别确认正反状态。 */
    @Test
    void doesNotInterpretUnprovenZeroAsNoInvoice() {
        assertEquals(ProfileEnum.Ability.UNKNOWN, SrmMigrationServiceImpl.invoice("0", null));
        assertEquals(ProfileEnum.Ability.NO, SrmMigrationServiceImpl.invoice("0", "F-1"));
        assertEquals(ProfileEnum.Ability.YES, SrmMigrationServiceImpl.invoice("1", "F-2"));
    }

    /** 核实首尾空白和旧长码 -> 禁止新码截断或替换。 */
    @Test
    void keepsHistoricalCodeIntact() {
        assertTrue(SrmMigrationServiceImpl.validCode("0".repeat(60)));
        assertFalse(SrmMigrationServiceImpl.validCode("0".repeat(61)));
        for (var invalid : List.of(" A", "A ", "A/", "A*", "A?", "A~")) {
            assertFalse(SrmMigrationServiceImpl.validCode(invalid));
        }
    }

    /** 完整十项合法 -> 测试空项、负值、超限和多位小数。 */
    @Test
    void requiresOriginalTenScores() {
        // 全零是合法原值，不应当作缺失项。
        var original = new HashMap<String, BigDecimal>();
        for (var index : SrmScoreIndex.values()) original.put(index.name(), BigDecimal.ZERO);
        original.put("zl", BigDecimal.TEN);
        assertTrue(SrmMigrationServiceImpl.validScores(original));
        for (var invalid : List.of("-0.1", "10.1", "6.25")) {
            original.put("zl", new BigDecimal(invalid));
            assertFalse(SrmMigrationServiceImpl.validScores(original));
        }
        original.remove("zl");
        assertFalse(SrmMigrationServiceImpl.validScores(original));
    }

    /** 构造旧系统原值 -> 只指定当前测试所需归属字段。 */
    private SrmMigrationLineEntity line(Long category, boolean primary) {
        // 两个分类共用同一家供应商。
        var source = new SrmMigrationSourceBO();
        source.setArchiveId(7L);
        source.setCategoryId(category);
        source.setPrimaryFlag(primary);
        var row = new SrmMigrationLineEntity();
        row.setSource(source);
        row.setResult(MigrationResult.READY);
        return row;
    }

    /** 双分类独立 -> 同档无主要、双主要或重复关系均阻止放行。 */
    @Test
    void insistsOnExactlyOnePrimaryAndDistinctCategories() {
        // 同档一主一次可以进入确认。
        var good = List.of(line(9L, true), line(10L, false));
        SrmMigrationServiceImpl.checkGroups(MigrationObject.RELATION, good);
        assertTrue(good.stream().allMatch(row -> row.getResult() == MigrationResult.READY));
        // 每个失败组须整体阻止直接确认。
        for (var bad : List.of(List.of(line(9L, false)), List.of(line(9L, true), line(10L, true)),
                List.of(line(9L, true), line(9L, false)))) {
            SrmMigrationServiceImpl.checkGroups(MigrationObject.RELATION, bad);
            assertTrue(bad.stream().allMatch(row -> row.getResult() == MigrationResult.FAILED));
        }
    }

    /** 同档有两个有效分类 -> 只提交主要分类仍必须阻断。 */
    @Test
    void checksAllActiveCategoriesOnTheSamePartner() {
        // 目标档案 7 的真实分类为 9 和 10。
        var expected = List.of(9L, 10L).stream().map(id -> {
            var target = new RelationEntity();
            target.setArchiveId(7L);
            target.setCategoryId(id);
            return target;
        }).toList();
        var partial = line(9L, true);
        SrmMigrationServiceImpl.verifyCoverage(List.of(partial), expected);
        assertEquals(MigrationResult.FAILED, partial.getResult());
        var complete = List.of(line(9L, true), line(10L, false));
        SrmMigrationServiceImpl.verifyCoverage(complete, expected);
        assertTrue(complete.stream().allMatch(row -> row.getResult() == MigrationResult.READY));
    }

    /** 比对来源时间 -> 校验同批重复、过期、不可读、截止与缺项。 */
    @Test
    void identifiesSourceErrorsBeforeMapping() {
        // 明确固定测试截止点。
        var batch = new SrmMigrationEntity();
        batch.setCutoffTime(LocalDateTime.of(2026, 12, 29, 9, 0));
        var current = line(9L, true);
        current.setSourceId("001");
        current.setSourceTime(batch.getCutoffTime());
        var once = Map.of("001", 1L);
        assertNull(SrmMigrationServiceImpl.sourceError(current, batch, once, null));
        assertTrue(SrmMigrationServiceImpl.sourceError(current, batch, Map.of("001", 2L), null).contains("重复"));
        var prior = line(9L, true);
        prior.setSourceTime(batch.getCutoffTime().plusSeconds(1));
        assertTrue(SrmMigrationServiceImpl.sourceError(current, batch, once, prior).contains("旧版本"));
        current.setSourceTime(prior.getSourceTime());
        assertTrue(SrmMigrationServiceImpl.sourceError(current, batch, once, null).contains("截止"));
        current.setSourceId(null);
        assertTrue(SrmMigrationServiceImpl.sourceError(current, batch, once, null).contains("缺少"));
        current.getSource().setUnreadable(true);
        assertTrue(SrmMigrationServiceImpl.sourceError(current, batch, once, null).contains("不可读"));
    }

    /** 预检就绪不算成功 -> 失败不得确认 -> 明确跳过后数量守恒。 */
    @Test
    void accountsForEveryLineOnlyOnce() {
        var batch = new SrmMigrationEntity();
        batch.setState(MigrationState.CHECKED);
        var records = List.of(line(9L, true), line(10L, false));
        records.get(1).setResult(MigrationResult.FAILED);
        SrmMigrationServiceImpl.summarize(batch, records);
        assertEquals(0, batch.getSuccessCount());
        assertEquals(1, batch.getFailCount());
        batch.setState(MigrationState.IMPORTED);
        assertThrows(BusinessException.class, () -> SrmMigrationServiceImpl.summarize(batch, records));
        records.get(0).setResult(MigrationResult.SUCCESS);
        records.get(1).setResult(MigrationResult.SKIPPED);
        SrmMigrationServiceImpl.summarize(batch, records);
        assertEquals(batch.getTotalCount(), batch.getSuccessCount() + batch.getSkipCount() + batch.getFailCount());
    }

    /** 旧系统只有整档状态 -> 标记组合不可表达，普通组合保持独立。 */
    @Test
    void neverProjectsCategoryStopToEntirePartner() {
        assertTrue(SrmMigrationServiceImpl.cannotRepresent(CooperationState.PAUSED, true));
        assertTrue(SrmMigrationServiceImpl.cannotRepresent(CooperationState.ELIMINATED, true));
        assertFalse(SrmMigrationServiceImpl.cannotRepresent(CooperationState.FORMAL, true));
        assertFalse(SrmMigrationServiceImpl.cannotRepresent(CooperationState.PAUSED, false));
    }
}
