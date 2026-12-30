package com.diluxue.diplus.boot.module.business.srm;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.srm.review.dao.SrmReviewDao;
import com.diluxue.diplus.boot.module.business.srm.review.domain.entity.SrmReviewEntity;
import com.diluxue.diplus.boot.module.business.srm.review.service.SrmReviewService;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.business.srm.score.dao.SrmScoreApplicationDao;
import com.diluxue.diplus.boot.module.business.srm.score.domain.entity.SrmScoreApplicationEntity;
import com.diluxue.diplus.boot.module.business.srm.score.service.impl.SrmScoreServiceImpl;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 评分申请和评估待办的动态字段来源范围，仅构造查询条件，不连接数据库。
 *
 * @author Codex
 * @since 2026/12/30
 */
class SrmScoreReferencesTest {

    /** 模拟申请表，评分结果和历史表不参与授权。 */
    private final SrmScoreApplicationDao applications = mock(SrmScoreApplicationDao.class);
    /** 模拟评估任务主表，不读取保持记录或审批节点。 */
    private final SrmReviewDao tasks = mock(SrmReviewDao.class);
    /** 控制本次请求的部门及本人范围。 */
    private final DataScopeResolver scopes = mock(DataScopeResolver.class);
    /** 控制供方身份及名称查看权。 */
    private final PartnerArchiveService archives = mock(PartnerArchiveService.class);
    /** 分别控制两个评估中心的办理资格。 */
    private final SrmRuleService rules = mock(SrmRuleService.class);
    /** 只提供申请授权所需依赖，防止引用链路误用计分、保存或展示逻辑。 */
    private final PageRecords.ReferenceSource score = new SrmScoreServiceImpl(null, applications, null, null, null,
            null, null, null, scopes, archives, null, null, null);
    /** 只提供任务授权所需依赖，防止引用链路误发提醒。 */
    private final PageRecords.ReferenceSource review = new SrmReviewService(tasks, null, rules, null,
            null, null, null, null, null, null);

    /** 初始化实体列映射 -> 绑定普通用户，权限按用例设置。 */
    @BeforeEach
    void prepare() {
        // 真实实体映射用于验证 Lambda 条件与投影列。
        for (var type : List.of(SrmScoreApplicationEntity.class, SrmReviewEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                // 缺少元数据时才注册，避免影响共享测试环境。
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "srm-ref"), type);
            }
        }
        // 普通身份只继承显式授予的操作。
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(7L);
        RequestUtil.setRequestUser(actor);
    }

    /** 清除线程身份及应用授权 -> 隔离后续测试。 */
    @AfterEach
    void clear() {
        // 同时移除网关模拟与权限缓存。
        RequestUtil.remove();
    }

    /** 设置显式权限 -> 清空之前缓存的授权结果。 @param keys 当前操作授权 */
    private void grant(String... keys) {
        // 只在当前请求生效。
        var permissions = new UserPermission();
        permissions.setPermissionList(List.of(keys));
        RequestUtil.setPermissionSource(() -> permissions);
    }

    /** 检查登记 -> 模拟无权、错来源、空键及开放应用失权 -> 不查询业务记录。 */
    @Test
    void requiresSourceGrantsEvenWhenNoIds() {
        // 评分扩展和待办扩展的登记不可重叠。
        assertEquals(Set.of(PageModule.srmScore), score.referenceModules());
        assertEquals(Set.of(PageModule.srmReview), review.referenceModules());
        // 缺少操作权时即使只查列头也拒绝。
        grant();
        assertThrows(BusinessException.class, () -> review.referenceIds(PageModule.srmReview, List.of()));
        assertThrows(BusinessException.class, () -> score.referenceIds(PageModule.srmScore, List.of()));
        // 操作权不能替代申请所依赖的供方资料查看权，也不能混用来源。
        grant("srm:review:query", "srm:score:query");
        assertThrows(BusinessException.class, () -> score.referenceIds(PageModule.srmReview, List.of(1L)));
        assertThrows(BusinessException.class, () -> review.referenceIds(PageModule.srmScore, List.of(1L)));
        assertThrows(BusinessException.class, () -> score.referenceIds(PageModule.srmScore, List.of()));
        // 有权查询列头时空集合仍不触发数据范围解析或中心资格加载。
        when(archives.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        assertTrue(review.referenceIds(PageModule.srmReview, List.of()).isEmpty());
        assertTrue(score.referenceIds(PageModule.srmScore, List.of()).isEmpty());
        // 开放应用缺少原供方下游路由，不得绕过现有授权链。
        RequestUtil.setOpenAccount(61L);
        RequestUtil.setOpenRouteVerifier(key -> {
            // 验证沿用原查询要求的供方路由。
            assertEquals("GET /openapi/partner/supplier/page", key);
            throw new BusinessException("测试应用未授权原供方路由");
        });
        assertThrows(BusinessException.class, () -> score.referenceIds(PageModule.srmScore, List.of()));
        verifyNoInteractions(applications, tasks, scopes, rules);
    }

    /** 限制供方身份 -> 复核本人及部门和未结指派 -> 只返回命中的一个申请键。 */
    @Test
    void readsApplicationKeysWithTheNonReplayScope() {
        // 未授权加工厂，部门之外只能补充当前待审批且本人受派的节点。
        grant("srm:score:query", "srm:score:approve");
        when(archives.canReference(PartnerArchiveEnum.SUPPLIER)).thenReturn(true);
        when(scopes.resolve(DataScopeTypeEnum.SRM_SCORE)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 7L, List.of(13L)));
        // 实际返回一条，另一个申请不可见。
        when(applications.selectList(any())).thenAnswer(call -> {
            // 检查最终执行的业务查询，不能用主档或组合标识替代申请键。
            LambdaQueryWrapper<SrmScoreApplicationEntity> query = call.getArgument(0);
            // 最终 SQL 条件必须保留所有原权限分支，同时限定本批申请或任务键。
            String sql = query.getSqlSegment();
            assertEquals("id", query.getSqlSelect());
            assertTrue(sql.contains("a.deleted=0 AND a.archive_type=1"));
            assertTrue(sql.contains("department_id IN") && sql.contains("create_by ="));
            assertTrue(sql.contains("approver_id =") && sql.contains("status =") && !sql.contains("decision_by"));
            assertTrue(sql.contains(" AND id IN"));
            assertTrue(query.getParamNameValuePairs().values().containsAll(List.of(7L, 13L, 21L, 22L, "PENDING")));
            // 使关联组合键与申请键不同，暴露错误的键投影。
            var row = new SrmScoreApplicationEntity();
            row.setId(21L);
            row.setRelationId(91L);
            return List.of(row);
        });
        // 多条请求只查询一次主表。
        assertEquals(List.of(21L), score.referenceIds(PageModule.srmScore, List.of(21L, 22L)));
        verify(applications).selectList(any());
        verifyNoMoreInteractions(applications);
    }

    /** 授予单中心和异常办理 -> 复核任务范围及未结条件 -> 保留真实的任务主键。 */
    @Test
    void readsOnlyTaskKeysWithinReviewScope() {
        // 此人只能处理开发中心或未结异常，普通任务仍可按接收人或维护人查看。
        grant("srm:review:query", "srm:review:exceptions");
        when(rules.canScore("DEV", 7L)).thenReturn(true);
        when(tasks.selectList(any())).thenAnswer(call -> {
            // 只需任务主键，不查询关联名称或进度。
            LambdaQueryWrapper<SrmReviewEntity> query = call.getArgument(0);
            // 最终 SQL 条件必须保留所有原权限分支，同时限定本批申请或任务键。
            String sql = query.getSqlSegment();
            assertEquals("id", query.getSqlSelect());
            assertTrue(sql.contains("a.deleted=0") && sql.contains("owner_id =") && sql.contains("receiver_id ="));
            assertTrue(sql.contains("center IN") && sql.contains("status =") && sql.contains("notice_failed ="));
            assertTrue(sql.contains(" AND id IN"));
            assertTrue(query.getParamNameValuePairs().values().containsAll(List.of(7L, "DEV", "PENDING", 31L, 32L)));
            assertFalse(query.getParamNameValuePairs().containsValue("SUPPLY"));
            // 关联组合与任务使用不同键，不能串取扩展。
            var row = new SrmReviewEntity();
            row.setId(31L);
            row.setRelationId(92L);
            return List.of(row);
        });
        // 一次批查只返回命中的任务键。
        assertEquals(List.of(31L), review.referenceIds(PageModule.srmReview, List.of(31L, 32L)));
        verify(tasks).selectList(any());
        verifyNoMoreInteractions(tasks);
    }

    /** 取消办理、中心和异常权限 -> 申请无普通范围，任务仅限本人 -> 不能回退到任意同号记录。 */
    @Test
    void dropsExtraScopesAfterRevocation() {
        // 授予加工厂查看，不授权供应商，不给评分审批或异常办理操作。
        grant("srm:score:query", "srm:review:query");
        when(archives.canReference(PartnerArchiveEnum.FACTORY)).thenReturn(true);
        when(scopes.resolve(DataScopeTypeEnum.SRM_SCORE)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 7L, List.of()));
        // 没有普通申请范围，不能凭历史审批人查到申请。
        when(applications.selectList(any())).thenAnswer(call -> {
            // 验证申请范围严格收窄为零行。
            LambdaQueryWrapper<SrmScoreApplicationEntity> query = call.getArgument(0);
            // 仅剩档案身份限制和默认拒绝条件。
            String sql = query.getSqlSegment();
            assertTrue(sql.contains("a.archive_type=2") && sql.contains("1=0"));
            assertFalse(sql.contains("approver_id") || sql.contains("decision_by"));
            return List.of();
        });
        // 无中心办理权与异常权时只能由维护或接收关系命中。
        when(tasks.selectList(any())).thenAnswer(call -> {
            // 待办查询沿用接收人和维护人两条常规路径。
            LambdaQueryWrapper<SrmReviewEntity> query = call.getArgument(0);
            // 撤销办理权同时消除额外的任务可见范围。
            String sql = query.getSqlSegment();
            assertTrue(sql.contains("owner_id =") && sql.contains("receiver_id ="));
            assertFalse(sql.contains("center IN") || sql.contains("notice_failed"));
            return List.of();
        });
        // 空的可见行集合绝不降级为传入的候选键。
        assertTrue(score.referenceIds(PageModule.srmScore, List.of(21L)).isEmpty());
        assertTrue(review.referenceIds(PageModule.srmReview, List.of(31L)).isEmpty());
        verify(applications).selectList(any());
        verify(tasks).selectList(any());
    }
}
