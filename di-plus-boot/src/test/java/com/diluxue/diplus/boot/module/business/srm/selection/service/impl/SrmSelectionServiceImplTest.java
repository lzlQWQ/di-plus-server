package com.diluxue.diplus.boot.module.business.srm.selection.service.impl;

import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.business.srm.selection.dao.SrmSelectionEditionDao;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.entity.SrmSelectionEditionEntity;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.srm.selection.dao.SrmSelectionDao;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.dto.SrmCandidateQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.dto.SrmSelectionQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.entity.SrmSelectionEntity;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmCandidateVO.Line;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmSelectionVO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmSelectionExcelVO;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.springframework.test.util.ReflectionTestUtils;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

/**
 * 选商交集、资格、复核及报表离线回归。
 * @author Codex
 * @since 2026/12/29
 */

public class SrmSelectionServiceImplTest {
    /** 选商开关关闭时，外部授权仍是采购的前提。草稿建立后撤回也不可提交、审核。 */
    @Test
    void supplierExternalModeGuardsPurchasesEvenWithoutLocalSelection() {
        var rules = mock(SrmRuleService.class);
        var dao = mock(SrmSelectionDao.class);
        var service = new SrmSelectionServiceImpl(rules, null, null, null, null, null, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        var order = new TradeOrderEntity();
        order.setPartyId(100L);
        when(rules.enabled("PURCHASE")).thenReturn(false);
        when(dao.lockExternalMode(100L)).thenReturn("PURCHASE");
        service.purchase(order, List.of(), "DRAFT", null, null);
        for (String mode : List.of("MATERIAL", "SUSPENDED", "DISPLAY", "REVOKED")) {
            when(dao.lockExternalMode(100L)).thenReturn(mode);
            for (String event : List.of("DRAFT", "SUBMIT", "EFFECTIVE")) {
                assertThrows(BusinessException.class, () -> service.purchase(order, List.of(), event, null, null));
            }
        }
    }

    /** 两类、三家交集以及一类暂停后退回拆单，不影响另一类单独选择。 */
    @Test
    void intersectionRechecksEachCategory() {
        // 只给最小只读权限目录，验证评分备注和链接不会同时开放。
        var service = service();
        var mesh = option(1, 10, "A", "FORMAL");
        var knit = option(3, 20, "S", "FORMAL");
        var meshB = option(2, 10, "A", "FORMAL");
        var knitB = option(2, 20, "B", "LIMITED");
        var query = new SrmCandidateQueryDTO();
        var demands = List.of(mesh, knit);
        var result = service.intersection(query, demands, List.of(mesh, meshB, knitB, knit), true);
        assertEquals(1, result.getCandidates().size());
        var choice = result.getCandidates().get(0);
        assertEquals(2L, choice.getArchiveId());
        assertEquals("B", choice.getGrade());
        assertTrue(choice.isLimited());
        assertFalse(choice.isWarning());
        assertNull(choice.getWebsite());
        assertNull(choice.getLines().get(0).getExplanation());
        // 暂停的针织绒布已被 SQL 排除，全单不再可选。
        var blocked = service.intersection(query, demands, List.of(mesh, meshB, knit), true);
        assertTrue(blocked.getCandidates().isEmpty());
        assertEquals(2, blocked.getConflicts().size());
        var single = service.intersection(query, List.of(mesh), List.of(meshB), true);
        assertEquals(choice.getLines().get(0).getStamp(), single.getCandidates().get(0).getStamp());
    }

    /** 保留同类多行 -> 弱等级排序 -> 逆序时仍保持限制组最后。 */
    @Test
    void restrictedAlwaysLastAndRepeatedItemsStaySeparate() {
        var query = new SrmCandidateQueryDTO();
        var first = option(2, 10, "B", "FORMAL");
        var second = option(3, 10, "UNRATED", "FORMAL");
        var restricted = option(1, 10, "S", "LIMITED");
        var result = service().intersection(query, List.of(first, first), List.of(restricted, second, first), true);
        assertEquals(List.of("B", "UNRATED", "S"), result.getCandidates().stream().map(v -> v.getGrade()).toList());
        assertEquals(2, result.getCandidates().get(0).getLines().get(1).getLineNo());
        assertTrue(result.getCandidates().get(1).isWarning());
        query.setDesc(true);
        query.setSort("code");
        var reversed = service().intersection(query, List.of(first), List.of(restricted, first, second), false);
        assertTrue(reversed.getCandidates().get(2).isLimited());
        assertFalse(reversed.isStrict());
    }

    /** 严格与提示模式分开 -> 任一模式均复核版本和限制理由。 */
    @Test
    void staleAndRestrictedSelectionsFailClosed() {
        var formal = option(1, 10, "C", "FORMAL");
        assertThrows(BusinessException.class, () -> SrmSelectionServiceImpl.confirm(formal, false, null, null, true));
        SrmSelectionServiceImpl.confirm(formal, false, null, null, false);
        SrmSelectionServiceImpl.confirm(formal, true, null, null, true);
        assertThrows(BusinessException.class, () -> SrmSelectionServiceImpl.confirm(formal, true, null, "OLD", true));
        var restricted = option(1, 10, "A", "LIMITED");
        assertThrows(BusinessException.class, () -> SrmSelectionServiceImpl.confirm(restricted, true, " ", null, false));
        SrmSelectionServiceImpl.confirm(restricted, false, "仅此厂满足交期", null, true);
    }

    /** 价格仅尾零变化不冲突 -> 实际价格或版本变化必须重新确认。 */
    @Test
    void draftCannotAuthorizeChangedPriceOrGrade() {
        var previous = new SrmSelectionEntity();
        previous.setArchiveId(1L);
        previous.setCategoryId(10L);
        previous.setPrice(new BigDecimal("3.20"));
        previous.setGrade("B");
        previous.setState("FORMAL");
        var current = new SrmSelectionEntity();
        var option = option(1, 10, "B", "FORMAL");
        current.setPrice(new BigDecimal("3.2"));
        assertTrue(SrmSelectionServiceImpl.unchanged(previous, current, option));
        current.setPrice(BigDecimal.TEN);
        assertFalse(SrmSelectionServiceImpl.unchanged(previous, current, option));
        current.setPrice(previous.getPrice());
        option.setGrade("A");
        assertFalse(SrmSelectionServiceImpl.unchanged(previous, current, option));
    }

    /** 评审样本逐组与总计分别求商，空周期单独展示。 */
    @Test
    void weightedRatioUsesCounts() {
        assertEquals("50%", SrmSelectionServiceImpl.ratio(1, 2));
        assertEquals("0%", SrmSelectionServiceImpl.ratio(0, 8));
        assertEquals("10%", SrmSelectionServiceImpl.ratio(1, 10));
        assertEquals("无可选记录", SrmSelectionServiceImpl.ratio(0, 0));
    }

    /** 真实加载 Mapper -> 构造历史与分布参数，核验撤审重提和来源范围，完全离线。 */
    @Test
    void reportSqlNeverRebuildsHistoryFromCurrentScores() throws Exception {
        var configuration = new MybatisConfiguration();
        String path = "mapper/business/srm/SrmSelectionDao.xml";
        try (var stream = Resources.getResourceAsStream(path)) {
            new MybatisXMLMapperBuilder(stream, configuration, path, configuration.getSqlFragments()).parse();
        }
        // 物料可选和采购可选不是同一授权，历史报表仍按事实读取。
        var eligibility = configuration.getMappedStatement(SrmSelectionDao.class.getName() + ".eligible");
        for (boolean material : List.of(true, false)) {
            var sql = eligibility.getBoundSql(Map.of("types", List.of(1), "material", material)).getSql();
            assertTrue(sql.contains("a.external_mode='PURCHASE'"));
            assertEquals(material, sql.contains("a.external_mode='MATERIAL'"));
        }
        var report = configuration.getMappedStatement(SrmSelectionDao.class.getName() + ".report");
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 55L, List.of(11L, 12L));
        var q = new SrmSelectionQueryDTO();
        var params = Map.of("q", q, "scopes", Arrays.asList(scope, null, null), "types", List.of(1));
        q.setScene("PURCHASE");
        q.setReport("RATIO");
        q.setGroupBy("TOTAL");
        var historical = report.getBoundSql(params).getSql();
        assertTrue(historical.contains("source_department_id IN"));
        assertTrue(historical.contains("source_creator_id ="));
        assertTrue(historical.contains("'REVERSE'"));
        assertTrue(historical.contains("o.source_version < e.source_version"));
        assertFalse(historical.contains("partner_srm_score"));
        assertFalse(historical.contains("GROUP BY"));
        q.setReport("DISTRIBUTION");
        var distribution = report.getBoundSql(params).getSql();
        assertTrue(distribution.contains("COUNT(DISTINCT archive_id)"));
        assertTrue(distribution.contains("partner_srm_score"));
        assertFalse(distribution.contains("partner_srm_selection"));

        // 固定分布后，当前评分和等级变化不能改变封存时的分类及家数。
        q.setEditionId(88L);
        var sealed = report.getBoundSql(params).getSql();
        assertTrue(sealed.contains("JSON_TABLE(d.basis"));
        assertTrue(sealed.contains("p.main_name"));
        assertFalse(sealed.contains("partner_srm_score"));
        // 下钻使用同版供方，不混入当前组合。
        q.setReport("PARTNERS");
        assertTrue(report.getBoundSql(params).getSql().contains("d.report='DISTRIBUTION'"));
        // 采购撤审不重算封存版，人员和采购权限仍按今日范围收窄。
        q.setReport("RATIO");
        var ratioSql = report.getBoundSql(params).getSql();
        assertTrue(ratioSql.contains("source_department_id IN"));
        assertTrue(ratioSql.contains("source_creator_id ="));
        assertTrue(ratioSql.contains("SELECT f.fact_id"));
        assertFalse(ratioSql.contains("'REVERSE'"));
        // 同一分类更名后必须精确定位分组，不能只按当前主键或模糊名称过滤。
        q.setCategoryName("原梭织分类");
        assertTrue(report.getBoundSql(params).getSql().contains("x.category_name="));
        q.setCategoryName(null);
        // 比例封存保留所有分母，不能只保留未选优质或汇总行。
        q.setEditionId(null);
        var capture = configuration.getMappedStatement(SrmSelectionDao.class.getName() + ".editionRows")
                .getBoundSql(params).getSql();
        assertTrue(capture.contains("'REVERSE'"));
        assertFalse(capture.contains("e.grade NOT IN"));
        assertFalse(capture.contains("AS total_count"));
    }

    /** 移除当前请求身份 -> 避免影响同一线程后续测试。 */
    @AfterEach
    void clearSession() {
        // 测试中的管理员、应用及会话复核回调均随请求丢弃。
        RequestUtil.remove();
    }

    /** 普通用户无权访问 -> 管理员按截止时间权限探测 -> 未开通返回关闭。 */
    @Test
    void bidReminderChecksDeadlineAndDoesNotExposeOtherSettings() {
        // 此处只模拟读取，未启用和无授权应有不同结果。
        var rules = mock(SrmRuleService.class);
        var fields = mock(FieldAccess.class);
        var service = new SrmSelectionServiceImpl(rules, null, null, null, null, fields, null);
        assertThrows(BusinessException.class, () -> service.enabled("BID_REMINDER"));
        // 管理员仍须核验截止字段。
        admin();
        assertThrows(BusinessException.class, () -> service.enabled("BID_REMINDER"));
        when(fields.canView("srmBid", "deadline")).thenReturn(true);
        assertFalse(service.enabled("BID_REMINDER"));
        when(rules.enabled("BID_REMINDER")).thenReturn(true);
        assertTrue(service.enabled("BID_REMINDER"));
        assertThrows(BusinessException.class, () -> service.enabled("BID_DRAFT"));
    }

    /** 按完整组合封存 -> 不接受旧版本再封存 -> 撤权后不能复用原始标识读取。 */
    @Test
    void sealGuardsEmptyResultsOwnershipAndRevokedFields() {
        // 设置身份、真实 MP 元数据和授权来源。
        admin();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "edition"), SrmSelectionEditionEntity.class);
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var archives = mock(PartnerArchiveService.class);
        when(archives.canReference(any())).thenReturn(true);
        var facts = mock(SrmSelectionDao.class);
        var editions = mock(SrmSelectionEditionDao.class);
        var service = new SrmSelectionServiceImpl(null, archives, null, null, null, fields, editions);
        ReflectionTestUtils.setField(service, "baseMapper", facts);
        // 先验证空集不会生成版本。
        var query = new SrmSelectionQueryDTO();
        query.setReport("DISTRIBUTION");
        query.setPageNum(2L);
        query.setPageSize(10L);
        assertThrows(BusinessException.class, () -> service.seal(query));
        verifyNoInteractions(editions);
        // 封存取全部结果，浏览器传入的页码不能影响统计版本。
        var basis = new SrmSelectionEditionEntity.Basis();
        basis.setId(800L);
        when(facts.editionRows(any(), any(), any(), any())).thenReturn(List.of(basis));
        when(editions.insert(any(SrmSelectionEditionEntity.class))).thenAnswer(call -> {
            // 模拟 MP 插入时生成主键。
            SrmSelectionEditionEntity entity = call.getArgument(0);
            assertEquals(List.of(basis), entity.getBasis());
            assertEquals(0L, entity.getOpenAccount());
            entity.setId(888L);
            return 1;
        });
        assertEquals(888L, service.seal(query));
        query.setEditionId(888L);
        assertThrows(BusinessException.class, () -> service.seal(query));
        // 版本缺失或不属于当前人时查询失败，并且不读业务明细。
        assertThrows(BusinessException.class, () -> service.queryPage(query));
        // 同一版本撤销时间字段权后不能再读取。
        when(fields.canView("srmSelection", "occurTime")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.queryPage(query));
        verify(facts, never()).report(any(), any(), any(), any());
    }

    /** 创建有效登录身份 -> 用于隔离验证普通字段权限与版本范围。 */
    private void admin() {
        // 模拟本次请求已登录，未绑定任何开放账号。
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        when(user.getUserId()).thenReturn(3001L);
        RequestUtil.setRequestUser(user);
    }

    /** 组装最小权限目录 -> 不连接数据库和外部服务。 */
    private SrmSelectionServiceImpl service() {
        return new SrmSelectionServiceImpl(null, null, null, null, null,
                new FieldAccess(List.of(), SrmSelectionVO.class, SrmSelectionExcelVO.class), null);
    }

    /** 仅在测试内建立已通过身份和供货资格校验的组合。 */
    private Line option(long supplier, long category, String grade, String state) {
        var line = new Line();
        line.setLineNo(1);
        line.setArchiveId(supplier);
        line.setCode("PS" + supplier);
        line.setName("测试供方" + supplier);
        line.setCategoryId(category);
        line.setGrade(grade);
        line.setState(state);
        line.setExplanation("仅有权查看");
        line.setWebsite("https://example.invalid");
        return line;
    }
}
