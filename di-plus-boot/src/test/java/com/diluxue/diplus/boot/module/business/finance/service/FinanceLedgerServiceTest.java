package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.finance.controller.admin.FinanceLedgerController;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceEntryDao;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceLineDao;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceLedgerQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceLedgerQueryDTO.View;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceEntry;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceLine;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceLedgerExcelVO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceLedgerVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.payableadjust;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceLedgerService.summarize;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 财务报表回归。使用伪造主单和带方向流水，验证跨期、冲销、动态来源及字段撤权。
 * @author DiPlus
 * @since 2026/12/29
 */
class FinanceLedgerServiceTest {
    /** 独立模拟报表权限，避免查询真实用户。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 只返回受控查询命中的财务原单。 */
    private final FinanceDocumentDao documents = mock(FinanceDocumentDao.class);
    /** 流水与科目行完全分离。 */
    private final FinanceEntryDao entries = mock(FinanceEntryDao.class);
    /** 原单的字段和上游校验。 */
    private final FinanceService finance = mock(FinanceService.class);
    /** 往来单位和币种的实时可见档案。 */
    private final FinanceSources sources = mock(FinanceSources.class);
    /** 分别控制部门、本人范围。 */
    private final DataScopeResolver scopes = mock(DataScopeResolver.class);
    /** 动态字段出自原单。 */
    private final PageDesignService design = mock(PageDesignService.class);
    /** 直接运行正式计算逻辑，仅对数据源设桩。 */
    private final ReportNotes notes = mock(ReportNotes.class);
    private final FinanceLedgerService ledger = new FinanceLedgerService(documents, entries, finance, sources,
            fields, new DataScopeOperations(scopes), design, notes, mock(ProductItemDao.class));

    /** 执行完毕 -> 清除线程登录态。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 准备标准的四季度查询 -> 将页长设为一笔，方便验证跨页滚动。 */
    private static FinanceLedgerQueryDTO query(View view) {
        // 边界选在 10 月 1 日，便于比较上季度最后一日。
        var query = new FinanceLedgerQueryDTO();
        query.setView(view);
        query.setStartDate(LocalDate.of(2026, 10, 1));
        query.setEndDate(LocalDate.of(2026, 12, 31));
        query.setPageNum(1L);
        query.setPageSize(1L);
        return query;
    }

    /** 设置同一个账户下的原始带符号流水，保留原币和本币精度。 */
    private static FinanceLedgerVO event(String id, String date, String amount) {
        // 同秒流水按数值主键排序，不按字符串的字典序。
        var row = new FinanceLedgerVO();
        row.setId(id);
        row.setEntryTime(LocalDate.parse(date).atStartOfDay());
        row.setNet(new BigDecimal(amount));
        row.setBaseNet(row.getNet().multiply(new BigDecimal("1.03")));
        row.setKind(payableadjust.name());
        return row;
    }

    /** 混季实际原币和本币在冲销时按原季节精确还原，未留存行不得改为当前档案值。 */
    @Test
    void seasonSplitPreservesReversalAndRounding() {
        var doc = new FinanceDocument();
        doc.exchangeRate = new BigDecimal("1.005");
        var lines = List.of(new FinanceEntryDao.Season(1L, "SALE", 7L, "春", BigDecimal.ONE),
                new FinanceEntryDao.Season(1L, "SALE", 8L, "夏", BigDecimal.ONE),
                new FinanceEntryDao.Season(1L, "SALE", null, null, new BigDecimal("0.10")));
        var posted = event("9", "2026-09-30", "2.10");
        posted.setBaseNet(new BigDecimal("2.11"));
        var reverse = event("10", "2026-10-01", "-2.10");
        reverse.setBaseNet(posted.getBaseNet().negate());
        reverse.setEventType("REVERSED");
        var first = FinanceLedgerService.split(posted, doc, lines);
        var second = FinanceLedgerService.split(reverse, doc, lines);
        assertEquals(List.of("春", "夏", "未留存季节"), first.stream().map(FinanceLedgerVO::getSeason).toList());
        assertEquals(new BigDecimal("2.11"), first.stream().map(FinanceLedgerVO::getBaseNet).reduce(BigDecimal.ZERO,BigDecimal::add));
        for (int i = 0; i < first.size(); i++) {
            var total = summarize(query(View.SEASON), new ArrayList<>(List.of(first.get(i),second.get(i)))).getFirst();
            assertEquals(first.get(i).getSeason(), total.getSeason());
            assertEquals(0, total.getClosing().signum());
            assertEquals(0, total.getBaseClosing().signum());
        }
        assertEquals("未留存季节", FinanceLedgerService.split(posted, doc, null).getFirst().getSeason());
    }

    /** 正向加费转到目标时扩大应付，可与预收预付负方向区分。 */
    @Test
    void signedContributions() {
        var source = new FinanceDocument();
        source.kind = FinanceKind.payableexpense.name();
        source.totalAmount = BigDecimal.TEN;
        var target = new FinanceDocument();
        target.kind = payableadjust.name();
        assertEquals(BigDecimal.ONE.negate(), FinanceLedgerService.contribution(payableadjust, target, source, BigDecimal.ONE));
        assertEquals(BigDecimal.ONE, FinanceLedgerService.contribution(FinanceKind.payableexpense, source, target, BigDecimal.ONE));
        source.totalAmount = BigDecimal.TEN.negate();
        assertEquals(BigDecimal.ONE, FinanceLedgerService.contribution(payableadjust, target, source, BigDecimal.ONE));
        assertEquals(BigDecimal.ONE.negate(), FinanceLedgerService.contribution(FinanceKind.payableexpense, source, target, BigDecimal.ONE));
        assertEquals(BigDecimal.ONE.negate(), FinanceLedgerService.contribution(FinanceKind.advance, source, target, BigDecimal.ONE));
    }

    /** 分组按单号定位，未发生新记账的历史单仍有期初，零余额可独立隐藏。 */
    @Test
    void documentRollsOpening() {
        var row = event("11","2026-09-30","100");
        row.setDocumentId(5L);
        row.setNumber("DEMO-F11");
        var rows = new ArrayList<>(List.of(row));
        var q = query(View.DOCUMENT);
        var result = summarize(q, rows).getFirst();
        assertEquals(5L, result.getDocumentId());
        assertEquals("DEMO-F11", result.getNumber());
        assertEquals(0, result.getEntries());
        assertEquals("100", result.getClosing().toPlainString());
        rows.add(event("12","2026-10-01","-100"));
        q.setZeroHidden(true);
        assertTrue(summarize(q, rows).isEmpty());
    }

    /** 按逆序提供过账和冲销 -> 期初包含前一季，冲销只在当期减少一次。 */
    @Test
    void reversalAndPreviousQuarter() {
        // 期初 120，本期减少 120，增加 210，余额 210。
        var rows = new ArrayList<>(List.of(event("10", "2026-10-02", "210.00"), event("9", "2026-10-01", "-120.00"),
                event("7", "2026-09-30", "120.00")));
        var balance = summarize(query(View.BALANCE), rows).getFirst();
        assertEquals("120", balance.getOpening().toPlainString());
        assertEquals("210", balance.getIncrease().toPlainString());
        assertEquals("120", balance.getDecrease().toPlainString());
        assertEquals("90", balance.getNet().toPlainString());
        assertEquals("210", balance.getClosing().toPlainString());
        assertEquals("216.3", balance.getBaseClosing().toPlainString());
        assertEquals(2, balance.getEntries());
        assertNull(balance.getDocumentId());
        // 发生额按类型展示，不附上片面的余额。
        var movement = summarize(query(View.ACTIVITY), rows).getFirst();
        assertNull(movement.getClosing());
        assertNull(movement.getOpening());
        assertEquals(payableadjust.name(), movement.getKind());
    }

    /** 季中查询 -> 跨空季度 -> 次年部分期间，按自然季度结转。 */
    @Test
    void quarterCarriesNoMovementAndSpansYears() {
        // 只选第三季度最后一天和次年第一季度前两天。
        var q = query(View.QUARTER);
        q.setStartDate(LocalDate.of(2026, 9, 30));
        q.setEndDate(LocalDate.of(2027, 1, 2));
        var rows = new ArrayList<>(List.of(event("6", "2026-09-30", "87.12"), event("7", "2027-01-02", "-87.12")));
        var quarters = summarize(q, rows);
        assertEquals(List.of("2026-Q3", "2026-Q4", "2027-Q1"), quarters.stream().map(FinanceLedgerVO::getQuarter).toList());
        assertEquals(0, quarters.get(1).getEntries());
        assertEquals(quarters.get(0).getClosing(), quarters.get(2).getOpening());
        assertEquals(0, quarters.getLast().getClosing().signum());
        assertEquals(3, quarters.stream().map(FinanceLedgerVO::getId).distinct().count());
        // 隐藏零余额不改变上季结存。
        q.setZeroHidden(true);
        assertEquals(2, summarize(q, rows).size());
    }

    /** 按同秒数值主键滚动余额，缺少本币权时禁止部分合计。 */
    @Test
    void sameSecondAndHiddenBase() {
        // 第一笔不可读取本币，第二笔不能显示不完整的期初或期末。
        var prior = event("9", "2026-10-01", "-80");
        prior.setBaseNet(null);
        var rows = new ArrayList<>(List.of(event("10", "2026-10-01", "20"), prior));
        var account = summarize(query(View.BALANCE), rows).getFirst();
        assertNull(account.getBaseIncrease());
        assertNull(account.getBaseClosing());
        var detail = summarize(query(View.DETAIL), rows);
        assertEquals("9", detail.getFirst().getId());
        assertEquals("-80", detail.getLast().getOpening().toPlainString());
        assertEquals("-60", detail.getLast().getClosing().toPlainString());
        assertNull(detail.getLast().getBaseOpening());
        assertNull(detail.getLast().getBaseClosing());
    }

    /** 期初有流水且本期无事件时仅列示余额，不生成虚假明细。 */
    @Test
    void noNewActivity() {
        // 期初只允许出现在余额及季度表。
        var rows = new ArrayList<>(List.of(event("2", "2026-09-15", "9.0")));
        assertTrue(summarize(query(View.DETAIL), rows).isEmpty());
        assertTrue(summarize(query(View.ACTIVITY), rows).isEmpty());
        assertEquals("9", summarize(query(View.BALANCE), rows).getFirst().getClosing().toPlainString());
    }

    /** 构造普通账号 -> 限制仅一类财务单的原始本人范围。 */
    private void setup() {
        // 初始化独立单测的 MP Lambda 字段元数据。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "ledger"), FinanceDocument.class);
        var permission = new UserPermission();
        permission.setPermissionList(List.of("finance:ledger:query", "finance:ledger:export", payableadjust.permission + "query",
                payableadjust.permission + "export"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permission);
        // 不调用人员额外查看权限。
        when(scopes.resolve(payableadjust.scope)).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 5L, List.of()));
        when(fields.canView(eq("financeLedger"), anyString())).thenReturn(true);
        when(finance.authorized(eq(payableadjust), anyString())).thenReturn(true);
    }

    /** 无权来源、日期反向、跨类型动态筛选及隐藏维度均在读取前拒绝。 */
    @Test
    void rejectUnsafeConditions() {
        setup();
        // 指定无权单据不允许试探记录数。
        var q = query(View.DETAIL);
        q.setKind(FinanceKind.receipt);
        assertThrows(BusinessException.class, () -> ledger.queryPage(q));
        q.setKind(null);
        q.setExtensionFilter("{}");
        assertThrows(BusinessException.class, () -> ledger.export(q));
        // 超出日期、无权的零余额过滤均拒绝。
        q.setExtensionFilter(null);
        q.setSourceSort("ext_7");
        q.setSourceAsc(true);
        assertThrows(BusinessException.class, () -> ledger.queryPage(q));
        q.setKind(payableadjust);
        q.setView(View.QUARTER);
        assertThrows(BusinessException.class, () -> ledger.export(q));
        q.setView(View.DETAIL);
        q.setSourceAsc(null);
        assertThrows(BusinessException.class, () -> ledger.export(q));
        q.setSourceSort(null);
        q.setEndDate(q.getStartDate().minusDays(1));
        assertThrows(BusinessException.class, () -> ledger.queryPage(q));
        when(fields.canView("financeLedger", "closing")).thenReturn(false);
        var balance = query(View.BALANCE);
        balance.setZeroHidden(true);
        assertThrows(BusinessException.class, () -> ledger.queryPage(balance));
        // 所有拒绝都在数据库查询之前完成。
        verifyNoInteractions(documents, entries);
    }

    /** 未结构成既不能因付款失权少扣，也不能按未授权付款结果透露未结差额。 */
    @Test
    void currentOpenRechecksPayoutAndExport() {
        setup();
        var q = query(View.OPEN);
        q.setKind(payableadjust);
        assertThrows(BusinessException.class, () -> ledger.queryPage(q));
        var permission = new UserPermission();
        var granted = new ArrayList<>(List.of("finance:ledger:query", "finance:ledger:export", payableadjust.permission + "query",
                payableadjust.permission + "export", payableadjust.permission + "matchQuery"));
        permission.setPermissionList(granted);
        RequestUtil.setPermissionSource(() -> permission);
        when(fields.canView(eq(payableadjust.resource), anyString())).thenReturn(true);
        var doc = new FinanceDocument();
        doc.id = 1L;
        doc.partnerType = "FACTORY";
        doc.partnerId = 10L;
        doc.currencyCode = "CNY";
        doc.currencyId = 9L;
        doc.number = "DEMO-OPEN";
        doc.kind = payableadjust.name();
        doc.totalAmount = BigDecimal.TEN;
        var payout = new FinanceDocument();
        payout.id = 2L;
        payout.kind = "payout";
        payout.partnerId = doc.partnerId;
        payout.partnerType = doc.partnerType;
        payout.currencyId = doc.currencyId;
        payout.currencyCode = doc.currencyCode;
        var posted = new FinanceEntry();
        posted.id = 3L;
        posted.amount = BigDecimal.TEN;
        posted.eventType = "POSTED";
        posted.setCreateTime(q.getStartDate().atStartOfDay());
        posted.documentId = doc.id;
        when(documents.selectPage(any(Page.class), any())).thenAnswer(call -> new Page<FinanceDocument>().setRecords(List.of(doc)));
        when(entries.movements(List.of(doc.id), q.getEndDate(), q.getStartDate(), null)).thenReturn(List.of(posted));
        when(sources.names(any(), eq("partnerId"), any(), any(), eq(false))).thenReturn(Map.of(doc.partnerId,"测试工厂"));
        when(sources.names(any(), eq("currencyId"), any(), any(), eq(false))).thenReturn(Map.of(doc.currencyId,"人民币"));
        when(finance.ledgerReadable(payableadjust, List.of(doc))).thenReturn(Set.of(doc.id));
        assertEquals(BigDecimal.TEN, ledger.queryPage(q).getList().getFirst().getUnsettledAmount());
        when(entries.links(List.of(doc.id), doc.kind, null)).thenReturn(List.of(new FinanceEntryDao.Link(doc.id, payout.id, payout.kind, BigDecimal.ONE)));
        assertTrue(ledger.queryPage(q).getList().isEmpty());
        granted.add(FinanceKind.payout.permission + "query");
        when(scopes.resolve(FinanceKind.payout.scope)).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 5L, List.of()));
        when(finance.authorized(eq(FinanceKind.payout),anyString())).thenReturn(true);
        when(documents.selectList(any())).thenReturn(List.of(payout));
        when(finance.ledgerReadable(FinanceKind.payout,List.of(payout))).thenReturn(Set.of(payout.id));
        assertEquals(new BigDecimal("9"), ledger.queryPage(q).getList().getFirst().getUnsettledAmount());
        assertThrows(BusinessException.class, () -> ledger.export(q));
        granted.add(FinanceKind.payout.permission + "export");
        assertEquals("9", ledger.export(q).rows().getFirst().getUnsettledAmount());
        // 同一原单在历史时点只扣当时有效额，导出保持相同口径。测试日期固定为过去，避免依赖系统日期。
        q.setStartDate(LocalDate.of(2020, 10, 1));
        q.setEndDate(LocalDate.of(2020, 10, 31));
        var cutoff = q.getEndDate().atTime(10, 30, 0);
        q.setOpenAsOf(cutoff);
        posted.setCreateTime(q.getStartDate().atStartOfDay());
        when(entries.movements(List.of(doc.id), q.getEndDate(), q.getStartDate(), cutoff)).thenReturn(List.of(posted));
        when(entries.links(List.of(doc.id), doc.kind, cutoff))
                .thenReturn(List.of(new FinanceEntryDao.Link(doc.id, payout.id, payout.kind, new BigDecimal("2.50"))));
        assertEquals(new BigDecimal("7.5"), ledger.queryPage(q).getList().getFirst().getUnsettledAmount());
        assertEquals("7.5", ledger.export(q).rows().getFirst().getUnsettledAmount());
        // 证据不完整时拒绝展示部分金额。另一侧失权后整笔隐藏，不能通过错误信息探测历史关系。
        when(entries.links(List.of(doc.id), doc.kind, cutoff))
                .thenReturn(List.of(new FinanceEntryDao.Link(doc.id, payout.id, payout.kind, null)));
        assertThrows(BusinessException.class, () -> ledger.queryPage(q));
        assertThrows(BusinessException.class, () -> ledger.export(q));
        payout.partnerId = 11L;
        assertTrue(ledger.queryPage(q).getList().isEmpty());
    }

    /** 核算时点不允许改变其他报表的余额或绕过记账日期。 */
    @Test
    void restrictsOpenCutoffToTheSelectedViewAndRange() {
        setup();
        var q = query(View.BALANCE);
        q.setOpenAsOf(q.getStartDate().atStartOfDay());
        assertThrows(BusinessException.class, () -> ledger.queryPage(q));
        q.setView(View.OPEN);
        q.setOpenAsOf(q.getStartDate().atStartOfDay().minusSeconds(1));
        assertThrows(BusinessException.class, () -> ledger.queryPage(q));
        q.setOpenAsOf(LocalDate.of(9999, 12, 31).atStartOfDay());
        assertThrows(BusinessException.class, () -> ledger.queryPage(q));
        verifyNoInteractions(entries);
    }

    /** 登记报表和导出模型 -> 检查来源撤权、跨页余额以及授权表头。 */
    @Test
    void respectsScopeSourceAndExport() {
        setup();
        // 已过账的调账单，一笔过账与一笔反向冲销。
        var doc = new FinanceDocument();
        doc.id = 88L;
        doc.partnerType = "FACTORY";
        doc.partnerId = 1L;
        doc.currencyCode = "CNY";
        doc.currencyId = 3L;
        doc.number = "DEMO-LEDGER";
        when(documents.selectPage(any(Page.class), any())).thenAnswer(call -> {
            // 不得改为读出全部单据后再做权限过滤。
            var wrapper = call.getArgument(1, LambdaQueryWrapper.class);
            assertTrue(wrapper.getSqlSegment().contains("create_by"));
            return new Page<FinanceDocument>().setRecords(List.of(doc));
        });
        // 对象与币种都必须在授权范围内。
        when(sources.names(eq(payableadjust), eq("partnerId"), any(), any(), eq(false))).thenReturn(Map.of(1L, "测试工厂"));
        when(sources.names(eq(payableadjust), eq("currencyId"), any(), any(), eq(false))).thenReturn(Map.of(3L, "人民币"));
        when(finance.ledgerReadable(payableadjust, List.of(doc))).thenReturn(Set.of(doc.id));
        var posted = new FinanceEntry();
        posted.id = 3L;
        posted.amount = BigDecimal.TEN;
        posted.eventType = "POSTED";
        posted.setCreateTime(LocalDate.of(2026, 10, 1).atStartOfDay());
        posted.documentId = doc.id;
        var reverse = new FinanceEntry();
        reverse.id = 4L;
        reverse.amount = BigDecimal.TEN.negate();
        reverse.eventType = "REVERSED";
        reverse.setCreateTime(posted.getCreateTime());
        reverse.documentId = doc.id;
        when(entries.movements(eq(List.of(doc.id)), any(), any(), isNull())).thenReturn(List.of(posted, reverse));
        // 页面倒序展示，第一行冲销的前余额含跨页的原过账。
        var q = query(View.DETAIL);
        var result = ledger.queryPage(q);
        assertEquals(2L, result.getTotal());
        assertEquals(BigDecimal.TEN, result.getList().getFirst().getOpening());
        assertEquals(2, ledger.export(q).rows().size());
        // 确认导出映射注册，中文表头过滤在余额计算之后执行。
        var catalog = new FieldAccess(FinanceLedgerVO.class, FinanceLedgerExcelVO.class);
        try (var ignored = catalog.activate()) {
            assertTrue(catalog.isRegistered(FinanceLedgerExcelVO.class));
            var filter = new PageParam.HeaderFilter();
            filter.setField("eventType");
            filter.setValue("冲销");
            q.setHeaderFilters(List.of(filter));
            // 只允许查询当前单据。
            q.setKind(payableadjust);
            var user = mock(RequestUser.class);
            when(user.getAdministratorFlag()).thenReturn(true);
            RequestUtil.setRequestUser(user);
            var filtered = ledger.queryPage(q);
            assertEquals(1L, filtered.getTotal());
            assertEquals(BigDecimal.TEN, filtered.getList().getFirst().getOpening());
            // 同一原单过账、冲销复用单头字段，重排不能改变既有记账顺序算出的余额。
            q.setHeaderFilters(null);
            q.setSourceSort("ext_7");
            q.setSourceAsc(false);
            var field = new PageDesignService.Field("ext_7", "渠道", PageDesignService.Kind.TEXT, null, null,
                    true, true, true, false, true);
            var column = new PageDesignService.Visible(field, false, false, List.of());
            when(design.schema(payableadjust.resource)).thenReturn(new PageDesignService.Schema(1, List.of(column), List.of(), null));
            doAnswer(call -> {
                List<FinanceDocument> heads = call.getArgument(1);
                assertEquals(List.of(doc.id), heads.stream().map(FinanceDocument::getId).toList());
                heads.getFirst().extensions = Map.of("ext_7", List.of("门店"));
                return null;
            }).when(design).fill(eq(payableadjust.resource), anyList());
            var first = ledger.queryPage(q).getList().getFirst();
            assertEquals(BigDecimal.TEN, first.getOpening());
            assertEquals(List.of("门店"), first.getExtensions().get("ext_7"));
            assertEquals(List.of("门店", "门店"), ledger.export(q).dynamic().getFirst().values());
        }
        // 关联来源撤权后不返回记录、动态键或导出文件。
        when(finance.ledgerReadable(payableadjust, List.of(doc))).thenReturn(Set.of());
        q.setHeaderFilters(null);
        assertEquals(0L, ledger.queryPage(q).getTotal());
        assertThrows(BusinessException.class, () -> ledger.export(q));
        verify(scopes, never()).read(payableadjust.scope);
    }

    /** 仅授权部分固定列 -> 按同一视图分别导出两份工作簿 -> 回读核对追加列不改变授权和列序。 */
    @Test
    void dynamicColumnsRespectSelectedLedgerColumns() throws Exception {
        // 季度有字段权但不属于明细，财务单号有样本值但没有字段权。
        var grants = new UserPermission();
        grants.setFieldPermissions(List.of(
                new UserPermission.FieldGrant("financeLedger", "quarter", true, false),
                new UserPermission.FieldGrant("financeLedger", "partnerName", true, false),
                new UserPermission.FieldGrant("financeLedger", "net", true, false)));
        RequestUtil.setPermissionSource(() -> grants);
        // 用实际导出模型模拟来源授权后固定列的选择和顺序。
        var row = new FinanceLedgerExcelVO();
        row.setPartnerName("测试工厂");
        row.setNumber("不可见单号");
        row.setNet("12.25");
        var selected = List.of("net", "number", "partnerName");
        // 两次导出仅相差一列来源动态值。
        var query = query(View.DETAIL);
        var service = mock(FinanceLedgerService.class);
        when(service.export(query)).thenReturn(
                new FinanceLedgerService.Sheet(List.of(row), selected, List.of()),
                new FinanceLedgerService.Sheet(List.of(row), selected, List.of(new DynamicColumn("渠道", List.of("门店")))));
        var controller = new FinanceLedgerController(service);
        // 使用真实字段目录和导出工具，防止追加列绕过选列和授权。
        try (var ignored = new FieldAccess(FinanceLedgerVO.class, FinanceLedgerExcelVO.class).activate()) {
            for (int count : List.of(2, 3)) {
                // 回读实际响应中的表头和首行，检查固定列没有多出季度或单号。
                var response = new MockHttpServletResponse();
                controller.exportExcel(query, response);
                try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
                    var sheet = workbook.getSheetAt(0);
                    assertEquals(count, sheet.getRow(0).getPhysicalNumberOfCells());
                    assertEquals("发生净额", sheet.getRow(0).getCell(0).getStringCellValue());
                    assertEquals("往来单位", sheet.getRow(0).getCell(1).getStringCellValue());
                    assertEquals("12.25", sheet.getRow(1).getCell(0).getStringCellValue());
                    assertEquals("测试工厂", sheet.getRow(1).getCell(1).getStringCellValue());
                    if (count == 3) {
                        assertEquals("渠道", sheet.getRow(0).getCell(2).getStringCellValue());
                        assertEquals("门店", sheet.getRow(1).getCell(2).getStringCellValue());
                    }
                }
            }
        }
    }

    /** 付款分批占用同一调账单 -> 合并子表和来源查询 -> 拒绝对象串单、已撤销和失权目标。 */
    @Test
    void verifyPayoutTargetsOncePerBatch() {
        setup();
        // 仅使用真实的来源校验路径，不创建凭证或实际收付款。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "lines"), FinanceLine.class);
        var lines = mock(FinanceLineDao.class);
        var service = new FinanceService(documents, lines, entries, sources, fields,
                new DataScopeOperations(scopes), scopes, design, null, null, null, null, null, null);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 三张付款单中最后一张是不同类型的同号对象。
        var target = doc(1L, payableadjust);
        var first = doc(2L, FinanceKind.payout);
        var second = doc(3L, FinanceKind.payout);
        var third = doc(4L, FinanceKind.payout);
        third.partnerType = "SUPPLIER";
        var batch = List.of(first, second, third);
        var rows = batch.stream().map(doc -> {
            var row = new FinanceLine();
            row.documentId = doc.id;
            row.sourceId = target.id;
            row.sourceType = target.kind;
            return row;
        }).toList();
        when(lines.selectList(any())).thenReturn(rows);
        when(documents.selectList(any())).thenReturn(List.of(target));
        when(sources.names(payableadjust, "currencyId", null, List.of(9L), false)).thenReturn(Map.of(9L, "人民币"));
        assertEquals(Set.of(2L, 3L), service.ledgerReadable(FinanceKind.payout, batch));
        verify(lines).selectList(any());
        verify(documents).selectList(any());
        // 目标冲销后，只有已冲销的付款单仍有资格作历史追溯。
        target.status = first.status = FinanceKind.Status.REVERSED.name();
        assertEquals(Set.of(2L), service.ledgerReadable(FinanceKind.payout, batch));
        // 即使是历史记录也必须复核来源币种权限。
        when(sources.names(payableadjust, "currencyId", null, List.of(9L), false)).thenReturn(Map.of());
        assertTrue(service.ledgerReadable(FinanceKind.payout, batch).isEmpty());
    }

    /** 构造同一工厂、同一币种的已过账原单。 */
    private static FinanceDocument doc(Long id, FinanceKind kind) {
        // 只构造用于复核的历史维度。
        var doc = new FinanceDocument();
        doc.id = id;
        doc.kind = kind.name();
        doc.status = FinanceKind.Status.POSTED.name();
        doc.totalAmount = BigDecimal.TEN;
        doc.partnerType = "FACTORY";
        doc.partnerId = 1L;
        doc.currencyCode = "CNY";
        doc.currencyId = 9L;
        return doc;
    }

    /** 仅校验最终命中与参与余额的来源导出权，不能受同批其他账户的影响。 */
    @Test
    void exportChecksContributingAccounts() {
        setup();
        // 应付调账有导出权，但同一次查询的应付期初没有导出权。
        var other = FinanceKind.payableopening;
        var grants = new UserPermission();
        grants.setPermissionList(List.of("finance:ledger:query", "finance:ledger:export",
                payableadjust.permission + "query", payableadjust.permission + "export", other.permission + "query"));
        RequestUtil.setPermissionSource(() -> grants);
        when(scopes.resolve(other.scope)).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 5L, List.of()));
        when(finance.authorized(eq(other), anyString())).thenReturn(true);
        var adjustment = doc(101L, payableadjust);
        var opening = doc(102L, other);
        opening.partnerId = 2L;
        when(documents.selectPage(any(Page.class), any())).thenAnswer(call -> {
            // 每类原单单独查范围。
            var wrapper = call.getArgument(1, LambdaQueryWrapper.class);
            wrapper.getSqlSegment();
            var doc = wrapper.getParamNameValuePairs().containsValue(other.name()) ? opening : adjustment;
            return new Page<FinanceDocument>().setRecords(List.of(doc));
        });
        when(sources.names(any(), eq("partnerId"), any(), any(), eq(false))).thenReturn(Map.of(1L, "甲", 2L, "乙"));
        when(sources.names(any(), eq("currencyId"), any(), any(), eq(false))).thenReturn(Map.of(9L, "人民币"));
        when(finance.ledgerReadable(payableadjust, List.of(adjustment))).thenReturn(Set.of(adjustment.id));
        when(finance.ledgerReadable(other, List.of(opening))).thenReturn(Set.of(opening.id));
        when(entries.movements(any(), any(), any(), isNull())).thenAnswer(call -> {
            // 第二账户在开始日之前已冲销完毕，隐藏零余额后不再计入。
            var id = call.<List<Long>>getArgument(0).getFirst();
            var event = new FinanceEntry();
            event.id = id;
            event.documentId = id;
            event.eventType = "POSTED";
            event.amount = BigDecimal.TEN;
            event.setCreateTime(LocalDate.of(2026, 9, 20).atStartOfDay());
            if (id.equals(adjustment.id)) return List.of(event);
            var reverse = new FinanceEntry();
            reverse.id = 103L;
            reverse.documentId = id;
            reverse.eventType = "REVERSED";
            reverse.amount = BigDecimal.TEN.negate();
            reverse.setCreateTime(LocalDate.of(2026, 9, 29).atStartOfDay());
            return List.of(event, reverse);
        });
        var q = query(View.BALANCE);
        assertThrows(BusinessException.class, () -> ledger.export(q));
        q.setZeroHidden(true);
        assertEquals(1, ledger.export(q).rows().size());
        // 若同一账户的期初也由该类型贡献则必须拒绝，不能按动作或净额排除。
        opening.partnerId = adjustment.partnerId;
        assertThrows(BusinessException.class, () -> ledger.export(q));
    }
}
