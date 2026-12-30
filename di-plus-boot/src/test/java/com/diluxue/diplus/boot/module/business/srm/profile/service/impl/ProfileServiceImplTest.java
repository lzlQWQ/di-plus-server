package com.diluxue.diplus.boot.module.business.srm.profile.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.boot.module.business.srm.profile.dao.ProfileChangeDao;
import com.diluxue.diplus.boot.module.business.srm.profile.dao.ProfileEventDao;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileEventEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.business.srm.directory.dao.SrmDirectoryNodeDao;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryNodeEntity;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationVO;
import com.diluxue.diplus.boot.module.business.srm.relation.service.RelationService;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.Action;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.Stage;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.State;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.bo.ProfileSnapshot;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileAddDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileAdmissionDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileChangeEntity;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileVO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileChangeVO;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.entity.PartnerSupplierEntity;
import com.diluxue.diplus.boot.module.business.partner.supplier.service.PartnerSupplierService;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierVO;
import com.diluxue.diplus.boot.module.business.srm.profile.dao.ProfileDao;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileEntity;
import com.diluxue.diplus.boot.module.business.srm.score.service.SrmScoreService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * 档案准入校验、字段授权隔离及真实节点路由。
 * @author DiPlus
 * @since 2026/12/29
 */
@ExtendWith(MockitoExtension.class)
class ProfileServiceImplTest {
    @Mock private SrmRuleService rules;
    @Mock private SrmDirectoryNodeDao directoryNodes;
    @Mock private ProfileDao dao;
    @Mock private ProfileChangeDao changes;
    @Mock private ProfileEventDao events;
    @Mock private DataScopeResolver scopes;
    @Mock private BizNoUtil numbers;
    @Mock private PartnerArchiveService archives;
    @Mock private PartnerSupplierService suppliers;
    @Mock private PageDesignService designs;
    @Mock private SrmScoreService scores;
    @Mock private RelationService relations;
    @Mock private FieldAccess fields;
    @Mock private UserService users;
    @InjectMocks private ProfileServiceImpl service;

    /** 拒绝错模块、缺失身份字段或原档详情权限的请求，空键不得读取任何业务记录。 */
    @Test
    void referenceColumnsEnforceOriginalPermissionsWithoutReadingRows() {
        // 同一账号按步骤补齐查询权、供应商详情权和档案类型字段权。
        var permission = new UserPermission();
        permission.setPermissionList(List.of("srm:profile:query", "partner:supplier:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permission);
        try {
            // 即使来源存在，档案类型或原档详情缺权时也不能显示扩展列。
            assertEquals(Set.of(PageModule.srmProfile, PageModule.srmProfileChange), service.referenceModules());
            when(fields.canView("srmProfile", "archiveType")).thenReturn(true, false, true);
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.srmProfile, List.of()));
            permission.setPermissionList(List.of("srm:profile:query", "partner:supplier:query", "partner:supplier:detail"));
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.srmProfileChange, List.of(1L)));
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.srmReview, List.of(1L)));
            // 即使身份和原档权限已齐全，不能借由档案扩展的命中结果推断受限的准入状态。
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.srmProfile, List.of(41L)));
            verify(fields).canView("srmProfile", "admitted");
            // 空主键只检查权限，不应读取原档、申请行或本人待签列表。
            assertTrue(service.referenceIds(PageModule.srmProfileChange, List.of()).isEmpty());
            verifyNoInteractions(archives, changes, scopes, dao);
        } finally {
            // 清理演练账号的权限来源。
            RequestUtil.remove();
        }
    }

    /** 档案同键校验和申请会签范围分别批量命中，各自只返回来源主键。 */
    @Test
    @SuppressWarnings("unchecked")
    void referencesRestrictIdentityAndPendingVersionsInBatches() {
        // 初始化两个实体的 MP 元数据，检查最终查询而不连接数据库。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "reference-archive"),
                PartnerArchiveEntity.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "reference-change"),
                ProfileChangeEntity.class);
        // 只给供应商原档详情权。加工厂有查询权仍不得入选。
        var permission = new UserPermission();
        permission.setPermissionList(List.of("srm:profile:query", "partner:supplier:query", "partner:supplier:detail",
                "partner:factory:query"));
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(71L);
        when(fields.canView("srmProfile", "archiveType")).thenReturn(true);
        when(fields.canView("srmProfile", "admitted")).thenReturn(true);
        // 核对准入档案必须与身份限定的原档同键，不查询其他资料。
        var archive = new PartnerArchiveEntity();
        archive.setId(41L);
        when(archives.list(any(Wrapper.class))).thenAnswer(call -> {
            // 确认只有有权读取的身份和本次主键参与匹配。
            LambdaQueryWrapper<?> query = call.getArgument(0);
            assertEquals("id", query.getSqlSelect());
            assertTrue(query.getSqlSegment().contains("p.id = partner_archive.id AND p.archive_id = partner_archive.id"));
            assertTrue(query.getSqlSegment().contains("archive_type"));
            assertEquals(Set.of(1, 41L, 42L), Set.copyOf(query.getParamNameValuePairs().values()));
            return List.of(archive);
        });
        // 申请按部门和待签版本收敛。未完成准入时可没有 archiveId，不能把主档键当作申请键。
        var pending = new ProfileChangeEntity();
        pending.setId(81L);
        pending.setVersion(5);
        when(scopes.resolve(DataScopeTypeEnum.SRM_PROFILE)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 71L, List.of(61L)));
        when(changes.pendingCountersigns(71L)).thenReturn(List.of(pending));
        when(changes.selectList(any(Wrapper.class))).thenAnswer(call -> {
            // 真实包装器必须包含办理人、版本、部门和档案身份约束。
            LambdaQueryWrapper<?> query = call.getArgument(0);
            assertEquals("id", query.getSqlSelect());
            var where = query.getSqlSegment();
            assertTrue(where.contains("approver_id") && where.contains("version") && where.contains("department_id")
                    && where.contains("archive_type"));
            assertEquals(Set.of(1, 5, 61L, 71L, 81L, 82L), Set.copyOf(query.getParamNameValuePairs().values()));
            return List.of(pending);
        });
        // 通过真实操作人与字段入口执行两次读取，确认无逐行详情查询。
        RequestUtil.setRequestUser(actor);
        RequestUtil.setPermissionSource(() -> permission);
        try {
            assertEquals(List.of(41L), service.referenceIds(PageModule.srmProfile, List.of(41L, 42L)));
            assertEquals(List.of(81L), service.referenceIds(PageModule.srmProfileChange, List.of(81L, 82L)));
            verify(archives).list(any(Wrapper.class));
            verify(changes).selectList(any(Wrapper.class));
            verify(changes).pendingCountersigns(71L);
            verifyNoInteractions(dao, events, users, designs);
        } finally {
            // 释放演练账号。
            RequestUtil.remove();
        }
    }

    /**
     * 准备有效在审节点 -> 应用代办同一名授权员工 -> 每个决定在改变会签、节点或记录事件前拒绝。
     * @param stage 供应链会签、设计总监或历史财务节点
     * @param decision 节点意见或原申请人的撤回
     */
    @ParameterizedTest
    @CsvSource({"DIRECTOR1, APPROVED", "DIRECTOR1, RETURNED", "DIRECTOR1, REJECTED", "DIRECTOR1, WITHDRAWN",
            "DIRECTOR2, APPROVED", "DIRECTOR2, REJECTED", "FINANCE, APPROVED", "FINANCE, REJECTED"})
    void applicationCannotProcessLocalDecisionsForExternalSupplier(Stage stage, State decision) {
        // 本人有这个节点的操作和字段权限，申请也在可见范围内。
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(7L);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(scopes.resolve(DataScopeTypeEnum.SRM_PROFILE)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of()));
        // 用服务端申请上的档案主键核验来源，不能使用代办人的身份绕过。
        var archive = new PartnerArchiveEntity();
        archive.setExternalMode("PURCHASE");
        when(archives.lock(PartnerArchiveEnum.SUPPLIER, 44L, null)).thenReturn(archive);
        // 构造一张原档已绑定的在途单。旧财务节点仍按准入路径处理。
        var row = new ProfileChangeEntity();
        row.setId(55L);
        row.setArchiveType(PartnerArchiveEnum.SUPPLIER_VALUE);
        row.setArchiveId(44L);
        row.setAction(stage == Stage.FINANCE ? Action.ADMIT : Action.DISABLE);
        row.setStatus(State.PENDING);
        row.setVersion(2);
        row.setStage(stage);
        row.setCreateBy(decision == State.WITHDRAWN ? 7L : 11L);
        row.setProposed(new ProfileSnapshot());
        when(changes.selectOne(any())).thenReturn(row);
        // 旧财务和第二总监由本人办理，第一节点以多人会签名单办理。
        if (stage == Stage.FINANCE) {
            row.setApproverId(7L);
            row.setFinanceId(7L);
        } else if (decision != State.WITHDRAWN) {
            // 会签成员与当前正式配置一致，确保命中的确实是来源保护。
            var route = stage == Stage.DIRECTOR1 ? List.of(7L, 8L, 9L) : List.of(8L, 9L, 7L);
            when(rules.statusDirectors(11L)).thenReturn(route);
            row.getProposed().setSupplyDirectors(route.subList(0, 2));
            row.getProposed().setPendingSupplyDirectors(stage == Stage.DIRECTOR1 ? route.subList(0, 2) : List.of());
            row.setApproverId(stage == Stage.DIRECTOR1 ? null : 7L);
            row.setSecondDirector(route.getLast());
        }
        // 提交合法决定与版本，撤回不附带意见。
        var input = new ProfileUpdateDTO();
        input.setId(row.getId());
        input.setVersion(row.getVersion());
        if (decision != State.WITHDRAWN) {
            input.setDecision(decision);
            input.setOpinion("演示复核");
        }
        // 应用身份独立于代办人，所有入口都要验证。
        RequestUtil.setRequestUser(actor);
        RequestUtil.setOpenAccount(99L);
        try {
            // 每个业务入口都走实际的决定逻辑。
            var error = assertThrows(BusinessException.class, () -> {
                if (decision == State.WITHDRAWN) service.updateWithdrawal(input);
                else if (stage == Stage.FINANCE) service.updateFinance(input);
                else service.updateDecision(input);
            });
            // 不能通过其他失败原因误判为来源保护已生效。
            assertEquals(UserErrorCode.NO_PERMISSION, error.getErrorCode());
            verify(archives).lock(PartnerArchiveEnum.SUPPLIER, 44L, null);
            assertEquals(State.PENDING, row.getStatus());
            assertEquals(stage, row.getStage());
            assertNull(row.getOpinion());
            verifyNoInteractions(events, suppliers, relations, designs);
            // 同一会签人登录管理端后能签署本人节点，第二名会签人继续保留待办。
            if (stage == Stage.DIRECTOR1 && decision == State.APPROVED) {
                // 只模拟本地申请的条件更新及会签事件，不联网、不发送通知。
                RequestUtil.setOpenAccount(null);
                when(changes.update(eq(row), any())).thenReturn(1);
                when(events.insert(any(ProfileEventEntity.class))).thenReturn(1);
                // 保留另一个会签人，不提前进入设计总监节点。
                service.updateDecision(input);
                assertEquals(State.PENDING, row.getStatus());
                assertEquals(Stage.DIRECTOR1, row.getStage());
                assertEquals(List.of(8L), row.getProposed().getPendingSupplyDirectors());
                verify(events).insert(any(ProfileEventEntity.class));
            }
        } finally {
            // 防止后续管理端测试沿用应用身份。
            RequestUtil.remove();
        }
    }

    /** 批量核对在审来源 -> 本地供方开放办理 -> 被同步或旧下发的供方不返回可办理标志。 */
    @Test
    @SuppressWarnings("unchecked")
    void openDecisionsOnlyOfferNativeArchives() {
        // 单边来源键和专用接入状态分别命中两种历史来源。
        var archive = new PartnerArchiveEntity();
        archive.setId(3L);
        var external = new PartnerArchiveEntity();
        external.setId(4L);
        external.setExternalMode("MATERIAL");
        var legacy = new PartnerArchiveEntity();
        legacy.setId(5L);
        legacy.setSourceTenantId("legacy");
        when(archives.list(any(Wrapper.class))).thenReturn(List.of(archive, external, legacy));
        // 仅测试由已授权的本页申请构造的动作集合。
        var rows = List.of(3L, 4L, 5L).stream().map(id -> {
            // 以申请表中的引用定位原档。
            var row = new ProfileChangeEntity();
            row.setArchiveId(id);
            row.setStatus(State.PENDING);
            return row;
        }).toList();
        RequestUtil.setOpenAccount(99L);
        try {
            // 所有记录仅需一次档案查询。
            assertEquals(Set.of(3L), ReflectionTestUtils.invokeMethod(service, "openDecisionArchives", rows));
            verify(archives).list(any(Wrapper.class));
        } finally {
            // 清除应用上下文，避免影响其他用例。
            RequestUtil.remove();
        }
    }

    /** 构造同档或其他档案的组合，模拟分类调整及已解除的历史主项。 */
    private RelationVO category(long archiveId, long categoryId, String path, boolean enabled, boolean primary) {
        var row = new RelationVO();
        row.setArchiveId(archiveId);
        row.setCategoryId(categoryId);
        row.setCategoryPath(path);
        row.setEnabled(enabled);
        row.setPrimaryFlag(primary);
        // 组合版本允许从零开始，已解除的组合仍保留版本。
        row.setVersion(0);
        return row;
    }

    /** 只展示有效同档组合，换主项后重新取数，路径顺序与主键对齐。 */
    @Test
    void detailUsesCurrentRelationsWithoutChangingAdmissionSnapshot() {
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(archives.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var previous = category(44, 2, "B", true, true);
        var first = category(44, 1, "A", true, false);
        var rows = List.of(previous, first, category(44, 3, "C", false, true), category(45, 4, "D", true, true));
        when(relations.queryArchive(44L)).thenReturn(rows);
        RequestUtil.setRequestUser(actor);
        try {
            var snapshot = new ProfileVO();
            snapshot.setArchiveId(44L);
            ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.SUPPLIER, snapshot);
            assertEquals(List.of(1L, 2L), snapshot.getCategoryIds());
            // 版本包含已解除的 C，不包含另一档的 D。
            assertEquals(Map.of(1L, 0, 2L, 0, 3L, 0), snapshot.getCategoryVersions());
            assertEquals(List.of("A", "B"), snapshot.getCategoryPaths());
            assertEquals(2L, snapshot.getPrimaryCategoryId());
            assertEquals("B", snapshot.getPrimaryCategoryPath());
            previous.setPrimaryFlag(false);
            first.setPrimaryFlag(true);
            var detail = new ProfileVO();
            detail.setArchiveId(44L);
            ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.SUPPLIER, detail);
            assertEquals(1L, detail.getPrimaryCategoryId());
            assertEquals("A", detail.getPrimaryCategoryPath());
            assertEquals(2L, snapshot.getPrimaryCategoryId());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 主要分类、组合来源和外部应用各自独立，不因有档案详情权而开放。 */
    @Test
    void currentCategoriesRespectSourceAndPrimaryPermissions() {
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(archives.canReference(PartnerArchiveEnum.FACTORY)).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("srmRelation", "primaryFlag")).thenReturn(false);
        when(relations.queryArchive(44L)).thenReturn(List.of(category(44, 5, "加工厂 / 印花", true, true)));
        RequestUtil.setRequestUser(actor);
        try {
            var detail = new ProfileVO();
            detail.setArchiveId(44L);
            ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.FACTORY, detail);
            assertEquals(List.of(5L), detail.getCategoryIds());
            assertNull(detail.getPrimaryCategoryId());
            assertNull(detail.getPrimaryCategoryPath());
            // 未授权主次标记时不提供全量编辑基线。
            assertNull(detail.getCategoryVersions());
            var hidden = new ProfileVO();
            hidden.setArchiveId(44L);
            RequestUtil.setOpenAccount(8L);
            ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.FACTORY, hidden);
            RequestUtil.setOpenAccount(null);
            when(fields.canView("srmRelation", "enabled")).thenReturn(false);
            ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.FACTORY, hidden);
            assertNull(hidden.getCategoryIds());
            assertNull(hidden.getCategoryPaths());
            verify(relations, times(1)).queryArchive(44L);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 同时拥有原档、组合与分类读取权限的应用可取回完整版本，拒绝的依赖不能泄露路径。 */
    @Test
    void openProfileReturnsVersionsOnlyForGrantedRoutesAndFinalFields() {
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(archives.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var detail = new ProfileVO();
        detail.setArchiveId(44L);
        var active = category(44, 1, "面料", true, true);
        var inactive = category(44, 2, "辅料", false, false);
        inactive.setVersion(3);
        when(relations.queryArchive(44L)).thenReturn(List.of(active, inactive));
        RequestUtil.setRequestUser(actor);
        RequestUtil.setOpenAccount(8L);
        try {
            RequestUtil.setOpenRouteVerifier(key -> {
                assertEquals("GET /openapi/srm/relation/archive/{archiveId}", key);
                throw new BusinessException(UserErrorCode.NO_PERMISSION);
            });
            ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.SUPPLIER, detail);
            verify(relations, never()).queryArchive(44L);
            assertNull(detail.getCategoryVersions());
            RequestUtil.setOpenRouteVerifier(key -> assertEquals("GET /openapi/srm/relation/archive/{archiveId}", key));
            ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.SUPPLIER, detail);
            assertEquals(List.of(1L), detail.getCategoryIds());
            assertEquals(1L, detail.getPrimaryCategoryId());
            assertEquals(Map.of(1L, 0, 2L, 3), detail.getCategoryVersions());
            // 依赖接口只给分类路径，不能把历史分类及主次字段带回原档。
            when(fields.canView("srmRelation", "primaryFlag")).thenReturn(true, false);
            var limited = new ProfileVO();
            limited.setArchiveId(44L);
            ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.SUPPLIER, limited);
            assertEquals(List.of(1L), limited.getCategoryIds());
            assertNull(limited.getPrimaryCategoryId());
            assertNull(limited.getCategoryVersions());
            when(relations.queryArchive(44L)).thenThrow(new BusinessException(UserErrorCode.NO_PERMISSION))
                    .thenThrow(new BusinessException(UserErrorCode.PARAM_ERROR));
            var unavailable = new ProfileVO();
            unavailable.setArchiveId(44L);
            ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.SUPPLIER, unavailable);
            assertNull(unavailable.getCategoryIds());
            assertNull(unavailable.getCategoryVersions());
            assertThrows(BusinessException.class, () ->
                    ReflectionTestUtils.invokeMethod(service, "currentCategories", PartnerArchiveEnum.SUPPLIER, unavailable));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 注册输入和输出 -> 验证创建、变更、审批分离。 */
    @Test
    void registerFields() {
        var access = new FieldAccess(ProfileVO.class, ProfileChangeVO.class, ProfileVO.CreateFields.class,
                ProfileChangeVO.CreateFields.class, ProfileAdmissionDTO.class, ProfileAddDTO.class, ProfileUpdateDTO.class);
        assertTrue(access.definition("srmProfileCreate", "invoiceAbility").editable());
        assertTrue(access.definition("srmProfile", "invoiceAbility").editable());
        assertTrue(access.definition("srmProfileChange", "opinion").editable());
        assertFalse(access.definition("srmProfileChange", "number").editable());
        assertFalse(access.definition("srmProfile", "transitCount").editable());
    }

    /** 旧档保留不改码 -> 新码检查长度、空白和禁用符号。 */
    @Test
    void admissionCode() {
        assertDoesNotThrow(() -> ProfileServiceImpl.validateCode("A".repeat(60)));
        assertDoesNotThrow(() -> ProfileServiceImpl.validateCode(null));
        for (var code : List.of("a".repeat(61), " abc", "a ", "a/b", "a*", "a?", "~a")) {
            assertThrows(BusinessException.class, () -> ProfileServiceImpl.validateCode(code));
        }
    }

    /** 先核角色 -> 原材料类型按原始持久化编码解释。 */
    @Test
    void supplierKinds() {
        assertEquals("FABRIC", ProfileServiceImpl.supply(1, 1));
        assertEquals("TRIM", ProfileServiceImpl.supply(1, 2));
        assertEquals("BOTH", ProfileServiceImpl.supply(1, 3));
        assertEquals("FACTORY", ProfileServiceImpl.supply(2, null));
        assertNull(ProfileServiceImpl.supply(1, 0));
    }

    /** 三态逐一通过 -> 历史默认 0 与未知取值均不得直接落档。 */
    @Test
    void invoiceStates() {
        var data = new ProfileSnapshot();
        data.setSupplyType("BOTH");
        for (var state : List.of("UNKNOWN", "NO", "YES")) {
            data.setInvoiceAbility(state);
            assertDoesNotThrow(() -> ProfileServiceImpl.validateProfile(data));
        }
        data.setInvoiceAbility("0");
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.validateProfile(data));
    }

    /** 百分点边界含零和一百 -> 超出及小数位过长拒绝。 */
    @Test
    void taxes() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var request = new ProfileAdmissionDTO();
            request.setAction(Action.ADMIT);
            request.setArchiveType(1);
            request.setReason("开拓供货分类");
            request.setActualRate(BigDecimal.ZERO);
            request.setInvoiceRate(new BigDecimal("100.0000"));
            assertTrue(factory.getValidator().validate(request).isEmpty());
            request.setActualRate(new BigDecimal("-0.1"));
            request.setInvoiceRate(new BigDecimal("100.1"));
            assertEquals(2, factory.getValidator().validate(request).size());
        }
    }

    /** 网址凭证、协议和空主机 -> 仅有效 HTTP(S) 网站可用。 */
    @Test
    void websiteAndFactoryCraft() {
        var data = new ProfileSnapshot();
        data.setInvoiceAbility("UNKNOWN");
        data.setSupplyType("FACTORY");
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.validateProfile(data));
        data.setProcessCraft("绣花");
        data.setProcessType("外协");
        data.setWebsite("https://example.org/厂商");
        assertDoesNotThrow(() -> ProfileServiceImpl.validateProfile(data));
        for (var url : List.of("javascript:alert(1)", "//example.org", "https:///path", "https://person@example.org")) {
            data.setWebsite(url);
            assertThrows(BusinessException.class, () -> ProfileServiceImpl.validateProfile(data));
        }
    }

    /** 现有加工厂按身份带出类型 -> 无工艺关联时保留补录值，无票清除曾录入的税点。 */
    @Test
    void factoryAdmissionUsesSourceIdentityAndZeroesNoInvoiceRates() {
        // 供货目录子表的 Lambda 列投影需使用真实字段元数据。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "factory-admission"),
                SrmDirectoryNodeEntity.class);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        // 已存在的加工厂档案，尚未准入。
        var original = new ProfileSnapshot();
        original.setAdmitted(false);
        original.setStatus(PartnerArchiveEnum.STATUS_ENABLED);
        original.setSupplyType("FACTORY");
        var row = new ProfileChangeEntity();
        row.setPrevious(original);
        // 模拟切换为无票后仍夹带旧税点且不提交隐藏的供货类型。
        var input = new ProfileAddDTO();
        input.setInvoiceKind("NONE");
        input.setInvoiceRate(BigDecimal.ONE);
        input.setActualRate(BigDecimal.TEN);
        input.setProcessCraft("绣花");
        input.setCategoryIds(List.of(3L));
        input.setPrimaryCategoryId(3L);
        // 只有本分类的关联工艺列表为空，才使用手工补录。
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(dao.categories(List.of(3L))).thenReturn(List.of(new ProfileDao.Category(3L, "加工厂", "加工厂 / 绣花")));
        when(directoryNodes.selectList(any())).thenReturn(List.of());
        RequestUtil.setRequestUser(actor);
        try {
            // 验证归档前资料只采用原身份和规范税点。
            ReflectionTestUtils.invokeMethod(service, "prepareAdmission", PartnerArchiveEnum.FACTORY, row, input);
            assertEquals("FACTORY", row.getProposed().getSupplyType());
            assertEquals("绣花", row.getProposed().getProcessCraft());
            assertEquals(BigDecimal.ZERO, row.getProposed().getInvoiceRate());
            assertEquals(BigDecimal.ZERO, row.getProposed().getActualRate());
        } finally {
            // 清理线程会话。
            RequestUtil.remove();
        }
    }

    /** 对照 04 和 05 -> 无需审批配置，直接归档且没有待办。 */
    @Test
    void admissionAndChangeArchiveWithoutReviewers() {
        // 两种归档都不能依赖是否已设置总监、财务或管理员演练模式。
        for (var action : List.of(Action.ADMIT, Action.CHANGE)) {
            // 仿照提交时初始状态，核实最终状态及不产生待办。
            var row = new ProfileChangeEntity();
            row.setAction(action);
            row.setStatus(State.PENDING);
            ReflectionTestUtils.invokeMethod(service, "route", row, 9L);
            assertEquals(Stage.ARCHIVE, row.getStage());
            assertEquals(State.APPROVED, row.getStatus());
            assertNull(row.getApproverId());
            assertNull(row.getFinanceId());
            assertNull(row.getFirstDirector());
            assertNull(row.getSecondDirector());
        }
        verifyNoInteractions(rules);
    }

    /** 对照 08 -> 正常申请按供应链总监和设计总监分派，重复及自审配置拦截。 */
    @Test
    void statusRequiresIndependentDirectors() {
        // 配置轮流模拟正常、同人和申请人兼任。
        when(rules.statusDirectors(8L)).thenReturn(List.of(1L, 2L), List.of(1L, 1L), List.of(8L, 2L));
        var exit = new ProfileChangeEntity();
        exit.setProposed(new ProfileSnapshot());
        exit.setAction(Action.EXIT);
        ReflectionTestUtils.invokeMethod(service, "route", exit, 8L);
        assertEquals(Stage.DIRECTOR1, exit.getStage());
        assertEquals(1L, exit.getApproverId());
        assertEquals(2L, exit.getSecondDirector());
        assertNull(exit.getFinanceId());
        // 正式申请不会因缺少不同的节点人员而静默跳审。
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "route", exit, 8L));
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "route", exit, 8L));
    }

    /** 开发演练分派本人 -> 复核两个节点、他人及撤权后的办理边界。 */
    @Test
    void trialUsesOnlyApplicantAndRequiresLiveAuthority() {
        // 模拟系统管理员在开发环境登录。
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(8L);
        when(rules.adminTrial()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        try {
            // 两个节点均派给本人，保留原节点顺序。
            var row = new ProfileChangeEntity();
            row.setCreateBy(8L);
            row.setProposed(new ProfileSnapshot());
            row.setAction(Action.DISABLE);
            ReflectionTestUtils.invokeMethod(service, "route", row, 8L);
            assertEquals(8L, row.getApproverId());
            assertEquals(Stage.DIRECTOR1, row.getStage());
            assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 8L));
            // 申请中途撤销演练权限时，第二步不得继续自审。
            row.setStage(Stage.DIRECTOR2);
            assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 8L));
            assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 9L));
            when(rules.adminTrial()).thenReturn(false);
            assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 8L));
        } finally {
            // 清理线程会话，避免影响后续用例。
            RequestUtil.remove();
        }
    }

    /** 同岗两人可并行处理 -> 已签者不可再签 -> 全员通过才派给设计总监。 */
    @Test
    void allSupplyDirectorsMustSignBeforeDesign() {
        // 第三个成员为指定设计总监，其他两人均需在第一节点签署。
        when(rules.statusDirectors(8L)).thenReturn(List.of(1L, 2L, 3L), List.of(1L, 3L));
        var row = new ProfileChangeEntity();
        row.setAction(Action.ENABLE);
        row.setCreateBy(8L);
        row.setProposed(new ProfileSnapshot());
        ReflectionTestUtils.invokeMethod(service, "route", row, 8L);
        assertNull(row.getApproverId());
        assertEquals(List.of(1L, 2L), row.getProposed().getPendingSupplyDirectors());
        assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 2L));
        assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 3L));
        // 第二人先签署后仍停留在第一节点，防止跳签或重复签署。
        ReflectionTestUtils.invokeMethod(service, "signSupply", row, 2L);
        assertEquals(Stage.DIRECTOR1, row.getStage());
        assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 2L));
        assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 1L));
        // 发生岗位变动时不能直接缩短处理名单。
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "checkStatusDirectors", row));
        // 验证原名单全部签完时才能进入指定人的节点。
        ReflectionTestUtils.invokeMethod(service, "signSupply", row, 1L);
        assertEquals(Stage.DIRECTOR2, row.getStage());
        assertEquals(3L, row.getApproverId());
        assertTrue(row.getProposed().getPendingSupplyDirectors().isEmpty());
        assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 3L));
    }

    /** 保留旧分派 -> 财务只能处理自己的在途节点，不能错派给申请人。 */
    @Test
    void legacyFinanceKeepsItsAssignedReviewer() {
        // 历史申请的财务节点仍由原人办理。
        var row = new ProfileChangeEntity();
        row.setCreateBy(8L);
        row.setAction(Action.CHANGE);
        row.setStage(Stage.FINANCE);
        row.setApproverId(3L);
        row.setFinanceId(3L);
        assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 3L));
        // 当前待办人与节点不一致时，即使申请人为管理员也拒绝。
        row.setApproverId(8L);
        assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "assigned", row, 8L));
        verifyNoInteractions(rules);
    }

    /** 类型映射不接受空值或加工厂，缩小范围时不能包含其他主类。 */
    @Test
    void supplierTypeChangeChecksMaterialScope() {
        for (int code : List.of(1, 2, 3)) {
            assertEquals(code, ProfileServiceImpl.supplierType(ProfileServiceImpl.supply(1, code)));
        }
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.supplierType(null));
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.supplierType("FACTORY"));
        assertTrue(ProfileServiceImpl.matchesSupply("BOTH", "面料"));
        assertTrue(ProfileServiceImpl.matchesSupply("BOTH", "辅料"));
        assertFalse(ProfileServiceImpl.matchesSupply("BOTH", "加工厂"));
        assertFalse(ProfileServiceImpl.matchesSupply("FABRIC", "辅料"));
        assertFalse(ProfileServiceImpl.matchesSupply("TRIM", "面料"));
    }

    /** 审核或供应商版本变化时禁止写入，成功只更新对应供应商的类型和扩展版本。 */
    @Test
    void supplierTypeChangeRespectsAuditLockAndSupplierVersion() {
        var row = new ProfileChangeEntity();
        row.setArchiveId(44L);
        row.setExtensionVersion(7);
        row.setPrevious(new ProfileSnapshot());
        row.getPrevious().setSupplyType("FABRIC");
        row.setProposed(new ProfileSnapshot());
        row.getProposed().setSupplyType("BOTH");
        var supplier = new PartnerSupplierEntity();
        supplier.setId(44L);
        supplier.setVersion(6);
        supplier.setSupplierType(1);
        supplier.setCheckState(0);
        when(suppliers.getById(44L)).thenReturn(supplier);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "changeSupplierType", row));
        supplier.setVersion(7);
        supplier.setCheckState(1);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "changeSupplierType", row));
        verifyNoInteractions(archives);
        supplier.setCheckState(0);
        when(suppliers.updateById(any(PartnerSupplierEntity.class))).thenReturn(true);
        ReflectionTestUtils.invokeMethod(service, "changeSupplierType", row);
        var patch = org.mockito.ArgumentCaptor.forClass(PartnerSupplierEntity.class);
        verify(suppliers).updateById(patch.capture());
        assertEquals(44L, patch.getValue().getId());
        assertEquals(7, patch.getValue().getVersion());
        assertEquals(3, patch.getValue().getSupplierType());
        assertNull(patch.getValue().getCheckState());
    }

    /** 详情仅在权限、申请范围、审核与准入状态均可办时允许经资料变更调整类型。 */
    @Test
    void supplierTypeEntrySharesExitAndPendingRulesWithoutReturningReasons() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "supplier-change-entry"),
                ProfileEntity.class);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        var actor = mock(RequestUser.class);
        var permission = new UserPermission();
        permission.setPermissionList(List.of("srm:profile:change", "partner:supplier:detail", "partner:supplier:update"));
        RequestUtil.setRequestUser(actor);
        RequestUtil.setPermissionSource(() -> permission);
        try {
            var detail = new PartnerSupplierVO();
            detail.setId(44L);
            detail.setCheckState(0);
            when(archives.canViewAdmission(PartnerArchiveEnum.SUPPLIER)).thenReturn(false, true);
            service.fillSupplierAdmission(detail);
            assertNull(detail.getAdmitted());
            assertNull(detail.getSupplierTypeChangeAllowed());
            verifyNoInteractions(dao, changes);

            var profile = new ProfileEntity();
            profile.setArchiveId(44L);
            profile.setExited(true);
            when(dao.selectOne(any(), eq(true))).thenReturn(profile);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canEdit(anyString(), anyString())).thenReturn(true);
            when(fields.canEdit("srmProfileChangeCreate", "reason")).thenReturn(false, true);
            service.fillSupplierAdmission(detail);
            assertTrue(detail.getAdmitted());
            assertNull(detail.getSupplierTypeChangeAllowed());
            verifyNoInteractions(scopes, changes);

            when(actor.getDepartmentId()).thenReturn(8L);
            when(scopes.resolve(DataScopeTypeEnum.SRM_PROFILE)).thenReturn(
                    new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 9L, List.of()),
                    new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 9L, List.of()),
                    new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 9L, List.of()));
            service.fillSupplierAdmission(detail);
            assertFalse(detail.getSupplierTypeChangeAllowed());
            profile.setExited(false);
            service.fillSupplierAdmission(detail);
            assertFalse(detail.getSupplierTypeChangeAllowed());
            detail.setCheckState(1);
            service.fillSupplierAdmission(detail);
            assertFalse(detail.getSupplierTypeChangeAllowed());
            verifyNoInteractions(changes);

            detail.setCheckState(0);
            when(changes.exists(any())).thenReturn(true, false);
            service.fillSupplierAdmission(detail);
            assertFalse(detail.getSupplierTypeChangeAllowed());
            service.fillSupplierAdmission(detail);
            assertTrue(detail.getSupplierTypeChangeAllowed());
            verify(changes, times(2)).exists(any());
            permission.setPermissionList(List.of("partner:supplier:detail"));
            service.fillSupplierAdmission(detail);
            assertNull(detail.getSupplierTypeChangeAllowed());
            verifyNoInteractions(suppliers, relations);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 未初始化本地供货组合 -> 从资料页读原档 -> 返回真实的未准入基线且不下发来源禁写提示。 */
    @Test
    void materialSupplierWithoutProfileExposesArchiveBaseline() {
        // 供应商扩展的类型和审核态使用真实 Lambda 字段映射。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "external-supplier-detail"),
                PartnerSupplierEntity.class);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        // 原档由外部系统建档，未提交本地供货分类，不能把建档技术账号当作引入人。
        var archive = new PartnerArchiveEntity();
        archive.setId(44L);
        archive.setArchiveType(PartnerArchiveEnum.SUPPLIER_VALUE);
        archive.setExternalMode("MATERIAL");
        archive.setSourceId("demo-external");
        archive.setCreateBy(21L);
        archive.setVersion(9);
        when(archives.getOne(ArgumentMatchers.<Wrapper<PartnerArchiveEntity>>any())).thenReturn(archive);
        var supplier = new PartnerSupplierEntity();
        supplier.setId(44L);
        supplier.setSupplierType(3);
        when(suppliers.list(ArgumentMatchers.<Wrapper<PartnerSupplierEntity>>any())).thenReturn(List.of(supplier));
        // 没有组合、订单及财务数据权限，仍可核对原档资料。
        var permission = new UserPermission();
        permission.setPermissionList(List.of("srm:profile:query", "srm:profile:change", "partner:supplier:query", "partner:supplier:detail"));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permission);
        try {
            // 界面依据版本零打开主档编辑器，不能伪造准入或提前限制有权操作。
            var result = service.queryDetail(44L, PartnerArchiveEnum.SUPPLIER_VALUE);
            assertEquals(9, result.getArchiveVersion());
            assertEquals(0, result.getVersion());
            assertFalse(result.getAdmitted());
            assertTrue(result.getExternalManaged());
            assertEquals("MATERIAL", result.getExternalMode());
            assertEquals("BOTH", result.getSupplyType());
            assertNull(result.getChangeRestriction());
            assertNull(result.getSupplyTypeRestriction());
            assertNull(result.getIntroducerId());
            verifyNoInteractions(changes, relations);
        } finally {
            // 不保留演练用户上下文。
            RequestUtil.remove();
        }
    }

    /**
     * 限定只改开发说明 -> 提交外部来源的资料变更 -> 验证原档、未知引入人和未授权字段保持原值。
     * @param mode 当前核准范围，暂停后也允许维护历史资料
     */
    @ParameterizedTest
    @ValueSource(strings = {"MATERIAL", "PURCHASE", "DISPLAY", "SUSPENDED", "REVOKED"})
    void localProfileChangePreservesUnknownIntroducerAndSource(String mode) {
        // 使用实际字段合并规则，普通员工没有原档改名、供货类型或开票能力编辑权。
        var access = new FieldAccess(ProfileVO.class, ProfileChangeVO.class, ProfileVO.CreateFields.class,
                ProfileChangeVO.CreateFields.class, ProfileAdmissionDTO.class, ProfileAddDTO.class, ProfileUpdateDTO.class);
        ReflectionTestUtils.setField(service, "fields", access);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        // 演练账号仅可在本人范围建单。
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(7L);
        when(actor.getDepartmentId()).thenReturn(8L);
        when(scopes.resolve(DataScopeTypeEnum.SRM_PROFILE)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of()));
        // 分开授权变更入口和具体字段，用真实授权逻辑过滤夹带输入。
        var permission = new UserPermission();
        permission.setPermissionList(List.of("srm:profile:query", "srm:profile:change", "partner:supplier:query", "partner:supplier:detail"));
        permission.setFieldPermissions(List.of(
                new UserPermission.FieldGrant("srmProfile", "archiveType", true, false),
                new UserPermission.FieldGrant("srmProfile", "development", true, true),
                new UserPermission.FieldGrant("srmProfileChangeCreate", "action", true, true),
                new UserPermission.FieldGrant("srmProfileChangeCreate", "reason", true, true)));
        // 外部核准时仅同步初始组合、维护人和未知开票能力，不补造引入人。
        var archive = new PartnerArchiveEntity();
        archive.setId(44L);
        archive.setArchiveType(PartnerArchiveEnum.SUPPLIER_VALUE);
        archive.setName("外部供方");
        archive.setExternalMode(mode);
        archive.setSourceId("demo-source");
        archive.setVersion(9);
        when(archives.lock(PartnerArchiveEnum.SUPPLIER, 44L, 9)).thenReturn(archive);
        // 主档、供应商扩展、准入记录分别持有版本。
        var supplier = new PartnerSupplierEntity();
        supplier.setSupplierType(1);
        when(suppliers.getById(44L)).thenReturn(supplier);
        when(archives.lockExtensionVersion(PartnerArchiveEnum.SUPPLIER, 44L, null)).thenReturn(6);
        var profile = new ProfileEntity();
        profile.setArchiveId(44L);
        profile.setSupplyType("FABRIC");
        profile.setOwnerId(22L);
        profile.setInvoiceAbility("UNKNOWN");
        profile.setVersion(4);
        when(dao.selectOne(any(), eq(true))).thenReturn(profile);
        when(users.count(any())).thenReturn(1L);
        // 记录归档和事件，不为即时生效的申请创建审批待办。
        when(dao.updateById(any(ProfileEntity.class))).thenReturn(1);
        when(changes.insert(any(ProfileChangeEntity.class))).thenAnswer(call -> {
            // 模拟持久层分配主键，供后续事件绑定。
            call.getArgument(0, ProfileChangeEntity.class).setId(77L);
            return 1;
        });
        when(events.insert(any(ProfileEventEntity.class))).thenReturn(1);
        RequestUtil.setRequestUser(actor);
        RequestUtil.setPermissionSource(() -> permission);
        try {
            // 未授权的夹带字段不会借资料变更写回。
            var input = new ProfileAddDTO();
            input.setArchiveType(PartnerArchiveEnum.SUPPLIER_VALUE);
            input.setArchiveId(44L);
            input.setArchiveVersion(9);
            input.setVersion(4);
            input.setAction(Action.CHANGE);
            input.setReason("补录开发说明");
            input.setDevelopment("本地核对完成");
            input.setInvoiceAbility("YES");
            input.setSupplyType("TRIM");
            input.setName("夹带改名");
            RequestUtil.recordSubmittedProperties(input, Set.of("development", "invoiceAbility", "supplyType", "name"));
            assertEquals(77L, service.createChange(input));
            // 生效资料与历史前后值一致，保留原绑定和原供货类别。
            var saved = ArgumentCaptor.forClass(ProfileEntity.class);
            verify(dao).updateById(saved.capture());
            assertEquals("本地核对完成", saved.getValue().getDevelopment());
            assertEquals("FABRIC", saved.getValue().getSupplyType());
            assertEquals("UNKNOWN", saved.getValue().getInvoiceAbility());
            assertEquals(22L, saved.getValue().getOwnerId());
            assertNull(saved.getValue().getIntroducerId());
            var request = ArgumentCaptor.forClass(ProfileChangeEntity.class);
            verify(changes).insert(request.capture());
            assertEquals(Stage.ARCHIVE, request.getValue().getStage());
            assertEquals("外部供方", request.getValue().getProposed().getName());
            assertEquals(mode, archive.getExternalMode());
            assertEquals("demo-source", archive.getSourceId());
            verifyNoInteractions(rules, scores);
        } finally {
            // 清理人员权限、应用上下文和本次提交属性。
            RequestUtil.remove();
        }
    }

    /** 已知引入人不能清空 -> 未准入档案不能沿用未知引入人 -> 维护人始终必填。 */
    @Test
    void preservingAnUnknownIntroducerDoesNotWeakenRequiredFields() {
        // 已知引入人不能借保留历史空值的规则删除。
        var before = new ProfileSnapshot();
        before.setAdmitted(true);
        before.setIntroducerId(12L);
        var next = new ProfileSnapshot();
        next.setOwnerId(3L);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "validatePeople", next, before, true));
        // 新建及关联准入仍须填写引入人。
        before.setIntroducerId(null);
        before.setAdmitted(false);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "validatePeople", next, before, true));
        // 已准入资料也不能清空维护人。
        before.setAdmitted(true);
        next.setOwnerId(null);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "validatePeople", next, before, true));
        verifyNoInteractions(users);
    }

    /** 外部动态值可由本地授权人员维护 -> 在审和清退锁仍生效 -> 普通应用写入在读取档案值前拒绝。 */
    @Test
    void localDynamicValuesRespectStatusAndOpenRouteIsolation() {
        // 已同步资料及其有效版本。
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        var archive = new PartnerArchiveEntity();
        archive.setExternalMode("MATERIAL");
        when(archives.lock(PartnerArchiveEnum.SUPPLIER, 44L, null)).thenReturn(archive);
        var current = new ProfileEntity();
        current.setVersion(4);
        when(dao.selectOne(any(), eq(true))).thenReturn(current);
        when(changes.exists(any())).thenReturn(false, true);
        // 扩展值属于准入档案，只有实际发生变化才推进版本。
        var input = new ProfileUpdateDTO();
        input.setId(44L);
        input.setArchiveType(PartnerArchiveEnum.SUPPLIER_VALUE);
        input.setVersion(4);
        input.setExtensions(Map.of("demo", List.of("修改")));
        when(designs.save("srmProfile", 44L, input.getExtensions(), false)).thenReturn(true);
        when(dao.updateById(current)).thenReturn(1);
        // 操作员拥有修改权，首次写入允许，之后分别模拟在审、清退和其他应用。
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(fields.canView("srmProfile", "archiveType")).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        try {
            service.update(input);
            assertThrows(BusinessException.class, () -> service.update(input));
            current.setExited(true);
            assertThrows(BusinessException.class, () -> service.update(input));
            // 即使代办用户为管理员，开放应用也不能从普通入口改写来源资料。
            RequestUtil.setOpenAccount(9L);
            assertEquals(UserErrorCode.NO_PERMISSION, assertThrows(BusinessException.class, () -> service.update(input)).getErrorCode());
            verify(designs).save("srmProfile", 44L, input.getExtensions(), false);
            verify(dao).updateById(current);
        } finally {
            // 还原线程上下文。
            RequestUtil.remove();
        }
    }

    /**
     * 原档不具备合作资格 -> 提交或终审时拒绝启用及关联准入 -> 不触发组合和审批副作用。
     * @param mode 不得由本地提升的外部状态
     */
    @ParameterizedTest
    @ValueSource(strings = {"DISPLAY", "SUSPENDED", "REVOKED"})
    void unqualifiedSourcesCannotBeEnabledOrAdmitted(String mode) {
        // 直接检验两种扩大资格的操作，资料修改由独立用例验证。
        var archive = new PartnerArchiveEntity();
        archive.setExternalMode(mode);
        for (var action : List.of(Action.ENABLE, Action.ADMIT)) {
            // 服务端以锁定原档为准，不接收请求中的核准状态。
            var row = new ProfileChangeEntity();
            row.setAction(action);
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "lockedSource",
                    PartnerArchiveEnum.SUPPLIER, row, archive));
        }
        verifyNoInteractions(archives, dao, relations);
    }

    /**
     * 提交启用时简称可用 -> 审批期间被另一个档案占用 -> 终审重新校验并阻止状态与审计写入。
     */
    @Test
    void supplierEnableRevalidatesNamesAtApproval() {
        // 申请人具备启用权，外部供方已获准入但本地处于停用状态。
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        try {
            // 主档与申请共用该受控编号，实际名称由档案服务在锁内核对。
            var archive = new PartnerArchiveEntity();
            archive.setId(44L);
            archive.setExternalMode("MATERIAL");
            archive.setLocalDisabled(PartnerArchiveEnum.FLAG_YES);
            var row = new ProfileChangeEntity();
            row.setArchiveId(archive.getId());
            row.setAction(Action.ENABLE);
            row.setPrevious(new ProfileSnapshot());
            row.getPrevious().setAdmitted(true);
            row.getPrevious().setStatus(PartnerArchiveEnum.STATUS_DISABLED);
            // 第一次提交没有冲突，第二次审批时同名档案已生效。
            doNothing().doThrow(new BusinessException(UserErrorCode.ALREADY_EXIST, "供应商简称已被占用"))
                    .when(archives).validateSupplierEnable(Set.of(archive.getId()));
            ReflectionTestUtils.invokeMethod(service, "prepareStatus", PartnerArchiveEnum.SUPPLIER, row);
            // 拒绝整个审批，不释放本地停用标记，也不写入准入扩展。
            assertEquals(UserErrorCode.ALREADY_EXIST, assertThrows(BusinessException.class,
                    () -> ReflectionTestUtils.invokeMethod(service, "applyStatus", PartnerArchiveEnum.SUPPLIER, row, archive)).getErrorCode());
            verify(archives, times(2)).validateSupplierEnable(Set.of(archive.getId()));
            verify(archives, never()).update(any(PartnerArchiveEntity.class), any());
            verify(archives, never()).publishBatchAuditEvent(any(), anyLong(), any(), anyString(), anyList());
            verifyNoInteractions(dao);
        } finally {
            // 独立测试的管理员权限不传递给下一用例。
            RequestUtil.remove();
        }
    }

    /**
     * 当前状态与已批目标对比 -> 按同一主档版本写入启停和本地限制 -> 不允许覆盖外部核准范围。
     * @param mode 来源核准状态
     * @param action 已批准的本地操作
     * @param status 原始有效状态
     * @param expected 期望的本地停用标识
     */
    @ParameterizedTest
    @CsvSource({"MATERIAL, DISABLE, 1, 1", "PURCHASE, ENABLE, 0, 0", "SUSPENDED, EXIT, 0, 1"})
    void approvedStatusPersistsLocalHoldEvenWhenSourceWasAlreadySuspended(String mode, Action action, int status, int expected) {
        // 终审锁定的是提交时同一档案及版本，原外部状态不可由审批人改写。
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        var archive = new PartnerArchiveEntity();
        archive.setId(44L);
        archive.setStatus(status);
        archive.setExternalMode(mode);
        archive.setLocalDisabled(expected == 1 ? 0 : 1);
        when(archives.lock(PartnerArchiveEnum.SUPPLIER, 44L, 9)).thenReturn(archive);
        // 主档与供货资料同时锁定，模拟无关联变动。
        var profile = new ProfileEntity();
        profile.setVersion(4);
        when(dao.selectOne(any(), eq(true))).thenReturn(profile);
        when(suppliers.getById(44L)).thenReturn(new PartnerSupplierEntity());
        when(archives.update(any(PartnerArchiveEntity.class), any())).thenReturn(true);
        when(dao.updateById(profile)).thenReturn(1);
        // 申请只携带原始状态及目标，不能携带来源资格。
        var row = new ProfileChangeEntity();
        row.setAction(action);
        row.setStage(Stage.DIRECTOR2);
        row.setArchiveId(44L);
        row.setArchiveVersion(9);
        row.setProfileVersion(4);
        row.setPrevious(new ProfileSnapshot());
        row.getPrevious().setRelationCount(0);
        row.getPrevious().setStatus(status);
        row.setProposed(new ProfileSnapshot());
        row.getProposed().setStatus(action == Action.ENABLE ? PartnerArchiveEnum.STATUS_ENABLED : PartnerArchiveEnum.STATUS_DISABLED);
        row.getProposed().setExited(action == Action.EXIT);
        ReflectionTestUtils.invokeMethod(service, "apply", PartnerArchiveEnum.SUPPLIER, row);
        // 外部暂停后本地清退仍须留下停用决定，来源恢复不能自动解除它。
        var patch = ArgumentCaptor.forClass(PartnerArchiveEntity.class);
        verify(archives).update(patch.capture(), any());
        // 恢复启用才会占用简称，停用和清退不应做范围查重。
        verify(archives, times(action == Action.ENABLE ? 1 : 0)).validateSupplierEnable(Set.of(archive.getId()));
        assertEquals(expected, patch.getValue().getLocalDisabled());
        assertEquals(row.getProposed().getStatus(), patch.getValue().getStatus());
        assertEquals(9, patch.getValue().getVersion());
        assertNull(patch.getValue().getExternalMode());
        assertNull(patch.getValue().getSourceId());
        assertEquals(action == Action.EXIT, profile.getExited());
    }

    /** 资料变更调整主次和分类 -> 先拒绝遗漏解除项的版本，再保留完整原路径和新路径。 */
    @Test
    void categoryChangeRequiresFullVersionAndCapturesBothPaths() {
        // 模拟有组合和分类查看权的编辑者及一条有效、一条已解除的组合。
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        when(archives.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(relations.queryArchive(44L)).thenReturn(List.of(category(44, 1, "原分类", true, true),
                category(44, 2, "恢复项", false, false)));
        // 变更后的目录路径由服务器校验并回填。
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        when(dao.categories(List.of(2L))).thenReturn(List.of(new ProfileDao.Category(2L, "面料", "恢复项")));
        RequestUtil.setRequestUser(actor);
        try {
            // 原始资料未包含组合，由服务在核验版本后补齐。
            var before = new ProfileSnapshot();
            before.setArchiveId(44L);
            var next = new ProfileSnapshot();
            next.setSupplyType("FABRIC");
            next.setCategoryIds(List.of(2L));
            next.setPrimaryCategoryId(2L);
            // 忽略解除项的过期请求不能恢复历史。
            assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "prepareCategories",
                    PartnerArchiveEnum.SUPPLIER, before, next, Map.of(1L, 0)));
            // 全量版本一致时前后均保留归档时的主要分类和完整路径。
            ReflectionTestUtils.invokeMethod(service, "prepareCategories", PartnerArchiveEnum.SUPPLIER,
                    before, next, Map.of(1L, 0, 2L, 0));
            assertEquals(List.of(1L), before.getCategoryIds());
            assertEquals("原分类", before.getPrimaryCategoryPath());
            assertEquals(List.of("恢复项"), next.getCategoryPaths());
            assertEquals("恢复项", next.getPrimaryCategoryPath());
        } finally {
            // 清理线程会话。
            RequestUtil.remove();
        }
    }

    /** 伪造审批动作 -> 提交服务在访问原档前拒绝。 */
    @Test
    void rejectMismatchedApplicationAction() {
        var input = new ProfileAddDTO();
        input.setAction(Action.ADMIT);
        assertThrows(BusinessException.class, () -> service.createChange(input));
        assertThrows(BusinessException.class, () -> service.createStatus(input));
    }
    /** 发票能力和票种、税点相矛盾 -> 拦截财务生效，零税率合法。 */
    @Test
    void invoiceConflict() {
        var data = new ProfileSnapshot();
        data.setInvoiceAbility("NO");
        data.setInvoiceKind("NONE");
        data.setInvoiceRate(BigDecimal.ZERO);
        assertDoesNotThrow(() -> ProfileServiceImpl.validateInvoice(data));
        data.setActualRate(BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.validateInvoice(data));
        data.setInvoiceAbility("YES");
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.validateInvoice(data));
    }

    /** T03，三次切换 -> 逐次核实同一主档重算，未修改开票能力时不触发。 */
    @Test
    void regradeOnEveryEffectiveInvoiceTransition() {
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        var archive = new PartnerArchiveEntity();
        archive.setId(44L);
        archive.setArchiveType(1);
        var supplier = new PartnerSupplierEntity();
        supplier.setSupplierType(3);
        var existing = new ProfileEntity();
        existing.setVersion(4);
        when(archives.lock(PartnerArchiveEnum.SUPPLIER, 44L, 9)).thenReturn(archive);
        when(suppliers.getById(44L)).thenReturn(supplier);
        when(dao.selectOne(any(), eq(true))).thenReturn(existing);
        when(dao.impacts(List.of(44L))).thenReturn(List.of(new ProfileDao.Impact(44L, 2)));
        when(dao.updateById(any(ProfileEntity.class))).thenReturn(1);
        when(fields.canView(eq("srmProfile"), anyString())).thenReturn(true);
        when(users.count(any())).thenReturn(1L);
        var row = new ProfileChangeEntity();
        row.setArchiveId(44L);
        row.setProfileVersion(4);
        row.setArchiveVersion(9);
        row.setAction(Action.CHANGE);
        row.setProfileExtensions(new ProfileChangeEntity.ExtensionPatch(Map.of()));
        var before = new ProfileSnapshot();
        before.setRelationCount(2);
        before.setInvoiceAbility("UNKNOWN");
        row.setPrevious(before);
        var next = new ProfileSnapshot();
        next.setOwnerId(1L);
        next.setIntroducerId(1L);
        next.setSupplyType("BOTH");
        row.setProposed(next);
        for (var ability : List.of("YES", "NO", "UNKNOWN", "UNKNOWN")) {
            next.setInvoiceAbility(ability);
            ReflectionTestUtils.invokeMethod(service, "apply", PartnerArchiveEnum.SUPPLIER, row);
            before.setInvoiceAbility(ability);
        }
        verify(scores, times(3)).regradeArchive(44L);
    }

    /** 来源版本过期 -> 禁止产生评分重算副作用。 */
    @Test
    void staleProfileDoesNotOverwriteScores() {
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        var archive = new PartnerArchiveEntity();
        archive.setId(44L);
        when(archives.lock(PartnerArchiveEnum.SUPPLIER, 44L, 9)).thenReturn(archive);
        var existing = new ProfileEntity();
        existing.setVersion(5);
        when(dao.selectOne(any(), eq(true))).thenReturn(existing);
        var row = new ProfileChangeEntity();
        row.setArchiveId(44L);
        row.setProfileVersion(4);
        row.setArchiveVersion(9);
        row.setAction(Action.CHANGE);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "apply", PartnerArchiveEnum.SUPPLIER, row));
        verifyNoInteractions(scores);
    }
    /** 申请必须可由本人回查和撤回，仅授权其他部门或无范围时直接拒绝。 */
    @Test
    void applicantMustBeInScope() {
        var none = new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 8L, List.of());
        var departments = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 8L, List.of(12L));
        var self = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 8L, List.of());
        var mixed = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 8L, List.of(12L));
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.requireApplicant(none, 3L));
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.requireApplicant(departments, 3L));
        assertThrows(BusinessException.class, () -> ProfileServiceImpl.requireApplicant(self, null));
        assertDoesNotThrow(() -> ProfileServiceImpl.requireApplicant(departments, 12L));
        assertDoesNotThrow(() -> ProfileServiceImpl.requireApplicant(self, 3L));
        assertDoesNotThrow(() -> ProfileServiceImpl.requireApplicant(mixed, 3L));
    }
    /** 财审缺失税点查看权 -> 禁止绕过审批页面直接批准。 */
    @Test
    void financeCannotApproveHiddenRate() {
        var row = new ProfileChangeEntity();
        row.setProposed(new ProfileSnapshot());
        row.setStage(Stage.FINANCE);
        row.setAction(Action.CHANGE);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("srmProfile", "actualRate")).thenReturn(false, true);
        assertEquals(Boolean.FALSE, ReflectionTestUtils.invokeMethod(service, "canApprove", row, PartnerArchiveEnum.SUPPLIER));
        assertEquals(Boolean.TRUE, ReflectionTestUtils.invokeMethod(service, "canApprove", row, PartnerArchiveEnum.SUPPLIER));
    }
}
