package com.diluxue.diplus.boot.module.business.srm.selection.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisXMLMapperBuilder;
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
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 选商交集、资格、复核及报表离线回归。
 * @author Codex
 * @since 2026/12/29
 */

public class SrmSelectionServiceImplTest {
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
    }

    /** 组装最小权限目录 -> 不连接数据库和外部服务。 */
    private SrmSelectionServiceImpl service() {
        return new SrmSelectionServiceImpl(null, null, null, null, null,
                new FieldAccess(List.of(), SrmSelectionVO.class, SrmSelectionExcelVO.class));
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
