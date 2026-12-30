package com.diluxue.diplus.boot.module.business.srm.relation.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryEntity;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileEntity;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationAction;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationStatus;
import com.diluxue.diplus.boot.module.business.srm.relation.dao.RelationChangeDao;
import com.diluxue.diplus.boot.module.business.srm.relation.dao.RelationDao;
import com.diluxue.diplus.boot.module.business.srm.relation.dao.RelationDecisionDao;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.bo.RelationEvent;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationChangeAddDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationChangeUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationChangeEntity;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationDecisionEntity;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationEntity;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.io.Resources;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import java.util.List;
import java.util.Map;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 脱离数据库核对申请边界、组合主次、状态和并发版本。
 * @author Codex
 * @since 2026/12/29
 */
class RelationServiceImplTest {

    /**
     * 解析真实锁定语句 -> 比较管理端与开放应用的来源条件 -> 两种入口均须保留档案状态与核准范围。
     *
     * @throws Exception 组合映射文件无法加载时测试失败
     */
    @Test
    void localProfileLockKeepsQualificationWithoutRequiringSourceKeys() throws Exception {
        // 使用真实映射，确保应用不能借本地放宽的来源条件维护旧下发档案。
        var config = new MybatisConfiguration();
        // 在单测进程中解析实际部署资源，不执行数据库写入。
        String resource = "mapper/business/srm/RelationDao.xml";
        try (var stream = Resources.getResourceAsStream(resource)) {
            // 注册两个入口共享的锁定语句。
            new MybatisXMLMapperBuilder(stream, config, resource, config.getSqlFragments()).parse();
        }
        // 模拟管理端、应用正常维护和应用清理失效申请三类权限上下文。
        var query = config.getMappedStatement(RelationDao.class.getName() + ".lockProfile");
        // 普通维护保持资格要求，负向操作不要求供方重新启用。
        for (var params : List.of(Map.of("archiveId", 8L, "requireActive", true),
                Map.of("archiveId", 8L, "openAccount", 99L, "requireActive", true),
                Map.of("archiveId", 8L, "openAccount", 99L, "requireActive", false))) {
            // 依据入口与操作类型核对最终动态查询以及绑定参数。
            var open = params.containsKey("openAccount");
            var active = Boolean.TRUE.equals(params.get("requireActive"));
            var bound = query.getBoundSql(params);
            var sql = bound.getSql();
            // 档案锁必须覆盖所有入口，状态检查只在维护和批准时启用。
            assertTrue(sql.contains("a.deleted = 0") && sql.contains("FOR UPDATE"));
            assertEquals(active, sql.contains("p.exited = 0"));
            assertEquals(active, sql.contains("a.status = 1"));
            assertEquals(active, sql.contains("a.external_mode IN ('MATERIAL','PURCHASE')"));
            // 普通应用仍可维护无来源本地档案，外部供方必须与已启用应用唯一匹配。
            assertEquals(open, sql.contains("a.source_id IS NULL AND a.source_tenant_id IS NULL"));
            assertEquals(open, sql.contains("a.source_tenant_id = (SELECT CONCAT('openapi:', app.id)"));
            assertEquals(open, sql.contains("app.account_id = ? AND app.enabled = 1"));
            assertEquals(open, bound.getParameterMappings().stream().anyMatch(p -> "openAccount".equals(p.getProperty())));
            assertFalse(sql.contains("LIKE 'openapi:%'"));
        }
        // 页签可操作标识与写入共享同一来源判断，未授予的其他应用不能收到可办理提示。
        var projection = config.getMappedStatement(RelationDao.class.getName() + ".openDecisionArchives")
                .getBoundSql(Map.of("ids", List.of(8L, 9L), "openAccount", 99L)).getSql();
        assertTrue(projection.contains("a.source_tenant_id = (SELECT CONCAT('openapi:', app.id)"));
        assertTrue(projection.contains("app.account_id = ? AND app.enabled = 1"));
        assertFalse(projection.contains("FOR UPDATE"));
    }

    /** 使用同一组合及权限 -> 本地按物料锁定并拒绝旧版本 -> 其他应用即使拥有同一代办人也不能写入 -> 来源应用按物料资格办理。 */
    @Test
    void localSupplierMaintenanceUsesMaterialReferenceAndStillChecksVersion() {
        // 以已核准物料的供应商为来源，原档查询、准入和组合均可见。
        var supplier = new PartnerArchiveEntity();
        supplier.setArchiveType(PartnerArchiveEnum.SUPPLIER_VALUE);
        supplier.setExternalMode("MATERIAL");
        // 供方引用分别检查身份与可见范围。
        var archives = mock(PartnerArchiveService.class);
        when(archives.getById(8L)).thenReturn(supplier);
        when(archives.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        // 可修改的组合使用非零版本，锁定后复核归属与版本。
        var row = relation(11L);
        row.setArchiveId(8L);
        // 仅为管理端和实际来源应用模拟有效的准入，其他应用不能借用本地上下文。
        var profile = new ProfileEntity();
        profile.setArchiveId(8L);
        // 同一归属查询和同档加锁均返回已经保存的组合。
        var dao = mock(RelationDao.class);
        when(dao.selectOne(any())).thenReturn(row);
        when(dao.selectList(any())).thenReturn(List.of(row));
        when(dao.lockProfile(8L, null, true)).thenReturn(profile);
        // 第二个账号是此供方的实际来源，使用同一代办人以排除按员工误判归属。
        when(dao.lockProfile(8L, 101L, true)).thenReturn(profile);
        // 无扩展差异，验证写入前业务权限和版本，不修改组合。
        var design = mock(PageDesignService.class);
        // 只接入本次组合编辑真实经过的依赖。
        var service = new RelationServiceImpl(dao, null, null, archives, null, null, null, null, design, null, null, null, null);
        // 传入服务端记录的正确版本。
        var input = new RelationUpdateDTO();
        input.setId(row.getId());
        input.setVersion(row.getVersion());
        // 授权身份不能消除版本冲突或开放应用隔离。
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        try {
            // 管理端维护组合不需要采购资格。
            RequestUtil.setRequestUser(actor);
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            service.update(input);
            verify(archives).referenceMaterialSupplier(8L);
            verify(archives, never()).referenceName(PartnerArchiveEnum.SUPPLIER, 8L);
            // 同档旧版本不能写入扩展。
            input.setVersion(row.getVersion() - 1);
            assertThrows(BusinessException.class, () -> service.update(input));
            // 已有物料资格不能绕开来源应用归属检查。
            input.setVersion(row.getVersion());
            RequestUtil.setOpenAccount(99L);
            RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
            RequestUtil.setOpenRouteVerifier(route -> assertEquals("GET /openapi/partner/supplier/page", route));
            assertThrows(BusinessException.class, () -> service.update(input));
            verify(dao).lockProfile(8L, 99L, true);
            // 跨应用尝试后，只有首次本地编辑进入了动态字段保存。
            verify(design).save("srmRelation", row.getId(), null, false);
            // 切换到原来源应用，仍在当前代办人权限内允许保存，四次校验均不要求采购资格。
            RequestUtil.setOpenAccount(101L);
            service.update(input);
            verify(archives, times(4)).referenceMaterialSupplier(8L);
            verify(archives, never()).referenceName(PartnerArchiveEnum.SUPPLIER, 8L);
            verify(dao).lockProfile(8L, 101L, true);
            verify(design, times(2)).save("srmRelation", row.getId(), null, false);
        } finally {
            // 避免身份和开放应用上下文泄漏到同线程的其他测试。
            RequestUtil.remove();
        }
    }

    /**
     * 准备本地维护人提交的交接 -> 同一接手人切换应用、意见和接手人字段权限 ->
     * 仅原应用有完整权限时可办理 -> 确认交接更新维护人及版本并发布一次组合变动。
     */
    @Test
    @SuppressWarnings("unchecked")
    void sourceApplicationCanAcceptMaterialTransferOnlyWithDecisionFields() {
        // 仅初始化构造条件更新所需的实体元数据，测试不连接数据库。
        for (var type : List.of(RelationEntity.class, RelationChangeEntity.class)) {
            // 复用同进程中已初始化的映射。
            if (TableInfoHelper.getTableInfo(type) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            }
        }
        // 接手人只代表员工身份，应用身份独立变化。
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(actor.getUserId()).thenReturn(21L);
        // 供方只获物料资格，旧采购引用不能用于校验交接。
        var supplier = new PartnerArchiveEntity();
        supplier.setId(8L);
        supplier.setName("演练物料供方");
        supplier.setArchiveType(PartnerArchiveEnum.SUPPLIER_VALUE);
        supplier.setExternalMode("MATERIAL");
        // 主档名称读取和写前复核命中同一条数据。
        var archives = mock(PartnerArchiveService.class);
        // 泛型条件方法擦除后返回 Object，显式指定同一查询对象。
        LambdaQueryChainWrapper<PartnerArchiveEntity> archiveQuery = mock(LambdaQueryChainWrapper.class, RETURNS_SELF);
        when(archives.lambdaQuery()).thenReturn(archiveQuery);
        when(archiveQuery.in(any(), anyCollection())).thenReturn(archiveQuery);
        when(archiveQuery.list()).thenReturn(List.of(supplier));
        when(archives.getById(8L)).thenReturn(supplier);
        when(archives.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        // 当前组合所属的主档、主分类与原维护人。
        var profile = new ProfileEntity();
        profile.setArchiveId(8L);
        profile.setSupplyType("FABRIC");
        // 交接前仅一条有效主要分类，原维护人为发起人。
        var row = relation(11L);
        row.setArchiveId(8L);
        row.setCategoryId(15L);
        row.setOwnerId(20L);
        row.setPrimaryFlag(true);
        // 从已保存的申请回查真实路径，审批时仍须匹配。
        var category = new SrmDirectoryEntity();
        category.setMainName("面料");
        category.setFirstName("梭织");
        category.setName("全棉");
        // 只有来源账号 101 能命中这一外部供方的操作范围。
        var dao = mock(RelationDao.class);
        when(dao.openDecisionArchives(List.of(8L), 101L)).thenReturn(List.of(8L));
        when(dao.lockProfile(8L, 101L, true)).thenReturn(profile);
        when(dao.selectList(any())).thenReturn(List.of(row));
        when(dao.categories(List.of(15L))).thenReturn(List.of(category));
        when(dao.update(any(RelationEntity.class), any())).thenReturn(1);
        // 申请由原维护人提出，接手人本人确认。
        var pending = new RelationChangeEntity();
        pending.setId(12L);
        pending.setCreateBy(20L);
        pending.setArchiveId(8L);
        pending.setRelationId(row.getId());
        pending.setRelationVersion(row.getVersion());
        pending.setAction(RelationAction.TRANSFER);
        pending.setStatus(RelationStatus.PENDING);
        pending.setCategoryIds(List.of(15L));
        pending.setCategoryPath("面料 / 梭织 / 全棉");
        pending.setTargetOwnerId(21L);
        pending.setApproverId(21L);
        pending.setRoute(List.of(21L));
        pending.setStage(0);
        pending.setVersion(0);
        // 审批前后都读取此申请，节点条件更新成功一次。
        var changes = mock(RelationChangeDao.class);
        when(changes.selectOne(any())).thenReturn(pending);
        when(changes.update(any(RelationChangeEntity.class), any())).thenReturn(1);
        // 决定凭证与组合写入在同一服务调用内生效。
        var decisions = mock(RelationDecisionDao.class);
        when(decisions.insert(any(RelationDecisionEntity.class))).thenReturn(1);
        // 申请记录对两应用的同一接手人都可见。
        var scopes = mock(DataScopeResolver.class);
        when(scopes.resolve(DataScopeTypeEnum.SRM_RELATION_CHANGE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 21L, List.of()));
        // 接手人仍在职，满足交接复核条件。
        var users = mock(UserService.class);
        // 用已启用的人员资料验证原节点未失效。
        var receiver = new UserEntity();
        receiver.setDisabledFlag(false);
        when(users.getById(21L)).thenReturn(receiver);
        // 初始可看申请但不能填写意见。
        var fields = mock(FieldAccess.class);
        when(fields.canView(any(), any())).thenReturn(true);
        // 只截取组合事件，不触发真实评分或评估。
        var events = mock(ApplicationEventPublisher.class);
        // 通过公开查询与接收入口验证相同的应用和员工权限。
        var service = new RelationServiceImpl(dao, changes, decisions, archives, mock(SrmRuleService.class), users,
                scopes, fields, mock(PageDesignService.class), events, null, null, null);
        try {
            // 两个应用均已获查询档案和供货分类的路由。
            RequestUtil.setRequestUser(actor);
            RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
            RequestUtil.setOpenAccount(101L);
            RequestUtil.setOpenRouteVerifier(route -> assertTrue(List.of(
                    "GET /openapi/partner/supplier/page", "GET /openapi/srm/directory/page").contains(route)));
            // 缺少意见修改权或接手人查看权时均不提示可以办理。
            assertFalse(service.queryChange(12L).getCanDecide());
            when(fields.canEdit("srmRelationChange", "opinion")).thenReturn(true);
            when(fields.canView("srmRelationChange", "targetOwnerId")).thenReturn(false);
            assertFalse(service.queryChange(12L).getCanDecide());
            // 获得完整字段权仍不能跨应用。
            when(fields.canView("srmRelationChange", "targetOwnerId")).thenReturn(true);
            RequestUtil.setOpenAccount(99L);
            assertFalse(service.queryChange(12L).getCanDecide());
            // 原应用按物料资格核对准入和当前接手人。
            RequestUtil.setOpenAccount(101L);
            assertTrue(service.queryChange(12L).getCanDecide());
            // 接受已分派的交接，复核档案和组合版本。
            var input = new RelationChangeUpdateDTO();
            input.setId(12L);
            input.setVersion(0);
            input.setDecision(RelationStatus.APPROVED);
            input.setOpinion("同意接手");
            service.decide(input, true);
            // 只核准组合维护，不调用采购引用，仍须校验实际来源。
            verify(archives).referenceMaterialSupplier(8L);
            verify(archives, never()).referenceName(PartnerArchiveEnum.SUPPLIER, 8L);
            verify(dao).lockProfile(8L, 101L, true);
            // 组合只更新一次并向下游传递新的维护人。
            assertEquals(21L, row.getOwnerId());
            assertEquals(5, row.getVersion());
            verify(events).publishEvent(new RelationEvent(11L, 8L, "TRANSFER", "FORMAL", "FORMAL", 21L, 1));
        } finally {
            // 移除专属账号、授权回调和代办人。
            RequestUtil.remove();
        }
    }

    /** 同一代办人审批交接及撤回 -> 当前应用与供方不匹配 -> 不得批准、驳回、退回或撤回。 */
    @Test
    void delegatedActorCannotHandleAnotherApplicationsTransfer() {
        // 已获组合操作和档案查询权的代办人，避免被入口前的其他检查拦截。
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(actor.getUserId()).thenReturn(21L);
        // 同一档案对两个应用均可见，但应用 99 没有该来源档案的维护权。
        var supplier = new PartnerArchiveEntity();
        supplier.setArchiveType(PartnerArchiveEnum.SUPPLIER_VALUE);
        supplier.setExternalMode("PURCHASE");
        var archives = mock(PartnerArchiveService.class);
        when(archives.getById(8L)).thenReturn(supplier);
        when(archives.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        // 审批对象只能取自已授权的申请，申请所属供方不能由处理人自报。
        var pending = new RelationChangeEntity();
        pending.setAction(RelationAction.TRANSFER);
        pending.setArchiveId(8L);
        var changes = mock(RelationChangeDao.class);
        when(changes.selectOne(any())).thenReturn(pending);
        // 可见所有当前部门的申请，来源保护仍需独立生效。
        var scopes = mock(DataScopeResolver.class);
        when(scopes.resolve(DataScopeTypeEnum.SRM_RELATION_CHANGE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 21L, List.of()));
        // 档案锁未匹配当前应用，处理应止于此处。
        var dao = mock(RelationDao.class);
        var service = new RelationServiceImpl(dao, changes, null, archives, null, null, scopes,
                mock(FieldAccess.class), null, null, null, null, null);
        // 四种动作均以同一已保存申请为目标。
        var input = new RelationChangeUpdateDTO();
        input.setId(11L);
        input.setVersion(0);
        try {
            // 身份、授权路由和专属账号由网关提供，代办人不能替换应用账号。
            RequestUtil.setRequestUser(actor);
            RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
            RequestUtil.setOpenAccount(99L);
            RequestUtil.setOpenRouteVerifier(route -> assertEquals("GET /openapi/partner/supplier/page", route));
            // 撤回仍只需校验归属，后续三个交接决定都必须独立校验。
            assertThrows(BusinessException.class, () -> service.withdraw(input));
            input.setOpinion("测试");
            for (var decision : List.of(RelationStatus.APPROVED, RelationStatus.REJECTED, RelationStatus.RETURNED)) {
                // 切换节点动作，防止拒绝和退回绕开批准时的校验。
                input.setDecision(decision);
                assertThrows(BusinessException.class, () -> service.decide(input, true));
            }
            // 仅批准要求来源可用，其余动作也必须按同一应用锁定原档。
            verify(dao).lockProfile(8L, 99L, true);
            verify(dao, times(3)).lockProfile(8L, 99L, false);
            verify(changes, times(4)).selectOne(any());
        } finally {
            // 隔离当前应用会话，避免影响其他授权测试。
            RequestUtil.remove();
        }
    }

    /** 构造同一档案两条关联 -> 无主项和多主项必须在发布前拒绝。 */
    @Test
    void requiresExactlyOneActivePrimary() {
        // 解除记录不能充当替代项。
        var first = relation(11L);
        var second = relation(12L);
        var rows = List.of(first, second);
        assertThrows(BusinessException.class, () -> RelationServiceImpl.primary(rows));
        first.setPrimaryFlag(true);
        assertSame(first, RelationServiceImpl.primary(rows));
        second.setPrimaryFlag(true);
        assertThrows(BusinessException.class, () -> RelationServiceImpl.primary(rows));
        first.setEnabled(false);
        assertSame(second, RelationServiceImpl.primary(rows));
        second.setEnabled(false);
        assertThrows(BusinessException.class, () -> RelationServiceImpl.primary(rows));
    }

    /** 同档查找 -> 过期版本和跨档伪造主键必须同时拦截。 */
    @Test
    void checksRelationAndVersionAsOneKey() {
        var row = relation(11L);
        var rows = List.of(row);
        assertSame(row, RelationServiceImpl.member(rows, 11L, 4));
        assertThrows(BusinessException.class, () -> RelationServiceImpl.member(rows, 12L, 4));
        assertThrows(BusinessException.class, () -> RelationServiceImpl.member(rows, 11L, 3));
    }

    /** 05 资料归档 -> 分类调整无额外审批，原在途申请仍按已固化的负责人办理。 */
    @Test
    void categoryChangesArchiveDirectlyButPreservePending() {
        var rules = mock(SrmRuleService.class);
        var service = service(rules, null);
        when(rules.manager(1L)).thenReturn(2L);
        var change = new RelationChangeEntity();
        change.setCreateBy(1L);
        for (var action : List.of(RelationAction.ADD, RelationAction.PRIMARY, RelationAction.REMOVE, RelationAction.RESTORE)) {
            change.setAction(action);
            assertTrue(service.route(change).isEmpty());
        }
        change.setRoute(List.of(2L));
        assertEquals(List.of(2L), service.route(change));
    }

    /** 05 归档核对全量快照 -> 零版本允许，已解除行缺失、版本冲突或组合主键冒充分类主键均拒绝。 */
    @Test
    void validatesAllCategoryVersionsIncludingRemoved() {
        var first = relation(11L);
        first.setCategoryId(1L);
        first.setVersion(0);
        var removed = relation(12L);
        removed.setCategoryId(2L);
        removed.setEnabled(false);
        var rows = List.of(first, removed);
        RelationServiceImpl.checkVersions(rows, Map.of(1L, 0, 2L, 4));
        assertThrows(BusinessException.class, () -> RelationServiceImpl.checkVersions(rows, Map.of(1L, 0)));
        assertThrows(BusinessException.class, () -> RelationServiceImpl.checkVersions(rows, Map.of(1L, 0, 2L, 3)));
        assertThrows(BusinessException.class, () -> RelationServiceImpl.checkVersions(rows, Map.of(11L, 0, 12L, 4)));
    }

    /** 10 所有状态走人员矩阵 -> 两名指定人走本人，历史双总监设置不再追加节点，在途三节点不能跳过。 */
    @Test
    void allStatesRequireMatrixAndPreserveHistoricalChain() {
        var rules = mock(SrmRuleService.class);
        var service = service(rules, null);
        when(rules.manager(1L)).thenReturn(2L);
        when(rules.directors(1L)).thenReturn(List.of(3L, 4L));
        when(rules.relationApprover(1L)).thenReturn(2L);
        when(rules.enabled("RELATION_DUAL")).thenReturn(true);
        var change = new RelationChangeEntity();
        change.setCreateBy(1L);
        change.setAction(RelationAction.STATE);
        change.setPreviousOwnerId(8L);
        assertThrows(BusinessException.class, () -> service.route(change));
        change.setPreviousOwnerId(1L);
        for (var target : CooperationState.values()) {
            change.setTargetState(target);
            assertEquals(List.of(2L), service.route(change));
        }
        when(rules.relationApprover(1L)).thenReturn(1L);
        assertEquals(List.of(1L), service.route(change));
        change.setRoute(List.of(2L, 3L, 4L));
        assertEquals(change.getRoute(), service.route(change));
    }

    /** 12 新任本人确认 -> 开发演练只改本人新单的处理人，普通旧单和他人申请不受影响。 */
    @Test
    void trialKeepsRealTransferTargetWithoutTakingOthersApplications() {
        var rules = mock(SrmRuleService.class);
        var users = mock(UserService.class);
        var service = service(rules, users);
        var target = new UserEntity();
        target.setDisabledFlag(false);
        when(users.getById(9L)).thenReturn(target);
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(1L);
        RequestUtil.setRequestUser(actor);
        try {
            var change = new RelationChangeEntity();
            change.setCreateBy(1L);
            change.setAction(RelationAction.TRANSFER);
            change.setTargetOwnerId(9L);
            assertEquals(List.of(9L), service.route(change));
            when(rules.adminTrial()).thenReturn(true);
            assertEquals(List.of(1L), service.route(change));
            assertEquals(9L, change.getTargetOwnerId());
            change.setRoute(List.of(9L));
            assertEquals(List.of(9L), service.route(change));
            change.setCreateBy(3L);
            change.setRoute(null);
            assertEquals(List.of(9L), service.route(change));
            change.setAction(RelationAction.STATE);
            change.setPreviousOwnerId(3L);
            when(rules.relationApprover(3L)).thenReturn(2L);
            assertEquals(List.of(2L), service.route(change));
            change.setCreateBy(1L);
            assertEquals(List.of(1L), service.route(change));
            change.setRoute(List.of(1L));
            when(rules.adminTrial()).thenReturn(false);
            when(rules.relationApprover(1L)).thenReturn(2L);
            assertEquals(List.of(2L), service.route(change));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 注入路由所需的组织和用户查询 -> 不接触数据库或外部通知。 */
    private RelationServiceImpl service(SrmRuleService rules, UserService users) {
        return new RelationServiceImpl(null, null, null, null, rules, users, null, null, null, null, null, null, null);
    }

    /** 单一组合淘汰后恢复 -> 新起次只生成一次，其他分类不变。 */
    @Test
    void reentryStartsOnlyOneNewRound() {
        var first = relation(11L);
        var other = relation(12L);
        RelationServiceImpl.transition(first, CooperationState.ELIMINATED);
        assertEquals(CooperationState.FORMAL, other.getCooperationState());
        assertEquals(1, first.getFormalRound());
        RelationServiceImpl.transition(first, CooperationState.FORMAL);
        assertEquals(2, first.getFormalRound());
        assertEquals(first.getStateTime(), first.getFormalTime());
        assertEquals(1, other.getFormalRound());
        assertThrows(BusinessException.class, () -> RelationServiceImpl.transition(first, CooperationState.FORMAL));
    }

    /** 状态变更申请切主 -> 只能指向本组合，与其他切主申请互斥，不影响独立状态变更。 */
    @Test
    void promotionMustNameCurrentRelationAndCannotRaceAnotherPrimaryChange() {
        var input = new RelationChangeAddDTO();
        input.setAction(RelationAction.STATE);
        input.setRelationId(18L);
        input.setVersion(0);
        input.setTargetState(CooperationState.FORMAL);
        input.setReplacementId(19L);
        assertThrows(BusinessException.class, () -> RelationServiceImpl.validateShape(input));
        input.setReplacementId(18L);
        RelationServiceImpl.validateShape(input);
        var pending = new RelationChangeEntity();
        pending.setRelationId(19L);
        pending.setAction(RelationAction.PRIMARY);
        assertTrue(RelationServiceImpl.conflicts(pending, input));
        pending.setAction(RelationAction.STATE);
        assertFalse(RelationServiceImpl.conflicts(pending, input));
        pending.setReplacementId(19L);
        assertTrue(RelationServiceImpl.conflicts(pending, input));
    }

    /** 正常动作带上交接字段 -> 拒绝多动作夹带。 */
    @Test
    void rejectsMixedActionsAndPendingReplacement() {
        var input = new RelationChangeAddDTO();
        input.setAction(RelationAction.STATE);
        input.setRelationId(18L);
        input.setVersion(4);
        input.setTargetState(CooperationState.LIMITED);
        RelationServiceImpl.validateShape(input);
        input.setTargetOwnerId(99L);
        assertThrows(BusinessException.class, () -> RelationServiceImpl.validateShape(input));
        input.setTargetOwnerId(null);
        var pending = new RelationChangeEntity();
        pending.setAction(RelationAction.REMOVE);
        pending.setRelationId(11L);
        pending.setReplacementId(18L);
        assertTrue(RelationServiceImpl.conflicts(pending, input));
        input.setRelationId(19L);
        assertFalse(RelationServiceImpl.conflicts(pending, input));
    }

    /** 分别核对供应商、加工厂准入范围 -> 全部类型仅指原料。 */
    @Test
    void scopesFactoryAndMaterialsSeparately() {
        assertTrue(RelationServiceImpl.matches("BOTH", "面料"));
        assertTrue(RelationServiceImpl.matches("BOTH", "辅料"));
        assertFalse(RelationServiceImpl.matches("BOTH", "加工厂"));
        assertFalse(RelationServiceImpl.matches("FABRIC", "辅料"));
        assertFalse(RelationServiceImpl.matches("FACTORY", "面料"));
        assertTrue(RelationServiceImpl.matches("FACTORY", "加工厂"));
    }

    /** 初始化有效组合 -> 统一使用已变更过的非零版本。 */
    private RelationEntity relation(Long id) {
        var row = new RelationEntity();
        row.setId(id);
        row.setEnabled(true);
        row.setPrimaryFlag(false);
        row.setVersion(4);
        row.setCooperationState(CooperationState.FORMAL);
        row.setFormalRound(1);
        return row;
    }
}
