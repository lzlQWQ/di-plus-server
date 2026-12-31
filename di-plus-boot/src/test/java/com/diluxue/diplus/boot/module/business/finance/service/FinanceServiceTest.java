package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceQueryDTO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.test.util.ReflectionTestUtils;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceEntryDao;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceLineDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import java.io.IOException;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import java.util.HashMap;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceLine;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.Status;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.*;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.Status.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 财务单据授权、状态、金额方向与精度。
 * @author DiPlus
 * @since 2026/12/28
 */
class FinanceServiceTest {
    /** 单独模拟字段权限，确保查看和新增分开。 */
    private final FieldAccess fields = mock(FieldAccess.class);
    /** 金额与权限拒绝用例不得访问数据库。 */
    private final FinanceService service = new FinanceService(null, null, null, null, fields,
            null, null, null, null, null, null, null, null, null);

    /** 测试结束 -> 清理当前线程身份。 */
    @AfterEach
    void clear() {
        // 防止模拟的授权污染其他测试。
        RequestUtil.remove();
    }

    /** 构造单头 -> 设置按应收应付方向区分的有效对象。 */
    private FinanceDocument document(FinanceKind kind) {
        // 小数边界采用单据汇总后舍入才能得出正确值。
        var doc = new FinanceDocument();
        doc.id = 10L;
        doc.date = LocalDate.of(2026, 12, 28);
        doc.currencyId = 4L;
        doc.partnerId = 9L;
        doc.partnerType = kind.payable ? "FACTORY" : "CUSTOMER";
        doc.exchangeRate = new BigDecimal("1.25");
        if (kind.hasAccount()) doc.accountId = 1L;
        return doc;
    }

    /** 原币金额文本 -> 带科目和原因的明细。 */
    private FinanceLine line(String amount) {
        // 不访问真实财务数据。
        var row = new FinanceLine();
        row.subjectId = 1L;
        row.amount = new BigDecimal(amount);
        row.reason = "测试";
        return row;
    }

    /** 应收详情逐行核验一次 -> 草稿排除自身占用 -> 下一请求末行撤权后裁剪整单。 */
    @Test
    void receivableDetailReusesOnlyItsOwnVisibleOrigins() {
        var grants = new UserPermission();
        grants.setPermissionList(List.of(receivablestatement.permission + "query"));
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView(anyString(),anyString())).thenReturn(true);
        when(fields.canView(receivablestatement.resource,"balance")).thenReturn(false);
        var docs = mock(FinanceDocumentDao.class);
        var lines = mock(FinanceLineDao.class);
        var sources = mock(FinanceSources.class);
        var stock = mock(StatementSources.class);
        var scope = mock(DataScopeResolver.class);
        when(scope.read(receivablestatement.scope)).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL,5L,List.of()));
        var finance = new FinanceService(docs,lines,null,sources,fields,new DataScopeOperations(scope),scope,
                mock(PageDesignService.class),null,null,null,null,null,stock);
        // 两张不同销售出库行，草稿占用由当前单据排除。
        var doc = document(receivablestatement);
        doc.kind = receivablestatement.name();
        doc.currencyCode = "CNY";
        doc.status = DRAFT.name();
        doc.totalAmount = new BigDecimal("30.00");
        doc.baseAmount = doc.totalAmount;
        var first = line("10.00");
        var last = line("20.00");
        first.documentId = last.documentId = doc.id;
        first.id = 21L;
        last.id = 22L;
        first.sourceType = last.sourceType = "SALE";
        first.sourceId = 31L;
        last.sourceId = 32L;
        when(docs.selectOne(any())).thenReturn(doc);
        when(lines.selectList(any())).thenReturn(List.of(first,last));
        when(sources.names(eq(receivablestatement),eq("partnerId"),any(),any(),eq(false))).thenReturn(Map.of(9L,"客户"));
        when(sources.names(eq(receivablestatement),eq("currencyId"),any(),any(),eq(false))).thenReturn(Map.of(4L,"人民币"));
        when(stock.resolve("SALE","CUSTOMER",9L,4L,31L,false))
                .thenReturn(new StatementSources.Origin(31L,"SA#1",first.amount,3,9007199254740993123L));
        when(stock.resolve("SALE","CUSTOMER",9L,4L,32L,false))
                .thenReturn(new StatementSources.Origin(32L,"SA#2",last.amount,3,9007199254740993123L)).thenReturn(null);
        var visible = finance.detail(receivablestatement,doc.id);
        var items = (List<?>) visible.get("lines");
        assertEquals("31", ((Map<?,?>) items.getFirst()).get("sourceId"));
        assertEquals("32", ((Map<?,?>) items.getLast()).get("sourceId"));
        assertTrue(items.stream().allMatch(item -> "9007199254740993123".equals(((Map<?,?>) item).get("sourceDocumentId"))));
        assertEquals("SA#1",((Map<?,?>) items.get(0)).get("sourceLabel"));
        assertEquals("20.00",((Map<?,?>) items.get(1)).get("sourceRemaining"));
        verify(lines).selectList(any());
        verify(lines).allocations("SALE",List.of(32L),doc.id);
        verify(stock).resolve("SALE","CUSTOMER",9L,4L,31L,false);
        verify(stock).resolve("SALE","CUSTOMER",9L,4L,32L,false);
        // 撤销第二行来源权限，不允许残存第一行金额、原单号和来源主键。
        var hidden = finance.detail(receivablestatement,doc.id);
        assertFalse(hidden.containsKey("totalAmount"));
        assertFalse(hidden.containsKey("baseAmount"));
        for (var item : (List<?>) hidden.get("lines")) {
            for (var key : List.of("amount","sourceId","sourceDocumentId","sourceLabel","sourceRemaining")) {
                assertFalse(((Map<?,?>) item).containsKey(key));
            }
        }
    }

    /**
     * 验证候选只读键。执行流程：按退货行选单 -> 核对单头、占用及长键精度 ->
     * 切换开放入口、代办和无权账号分别省略或拒绝 -> 提交只读键被原白名单拒绝。
     */
    @Test
    void sourceDocumentIsAdminDisplayOnlyAndNeverReplacesSourceLine() {
        // 按候选入口所需的查询、选单和静态字段组合构造管理端请求。
        var grants = new UserPermission();
        grants.setPermissionList(List.of(receivablestatement.permission + "query", receivablestatement.permission + "source"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 使用真实候选校验和占用计算，原行键与源单键刻意不同。
        var lines = mock(FinanceLineDao.class);
        var sources = mock(FinanceSources.class);
        var stock = mock(StatementSources.class);
        var finance = new FinanceService(null, lines, null, sources, fields, null, null, null, null, null, null, null, null, stock);
        when(sources.names(receivablestatement, "partnerId", "CUSTOMER", List.of(9L), false)).thenReturn(Map.of(9L, "客户"));
        when(sources.names(receivablestatement, "currencyId", null, List.of(4L), false)).thenReturn(Map.of(4L, "人民币"));
        // 退货冲减额、行版本和单头主键同时存在，不能互相推断。
        var origin = new StatementSources.Origin(88L, "RET#2", new BigDecimal("-12.50"), 5, 9007199254740993135L);
        when(stock.options("SALE_RETURN", "CUSTOMER", 9L, 4L, null)).thenReturn(List.of(origin));
        var selected = finance.origins(receivablestatement, "SALE_RETURN", "CUSTOMER", 9L, 4L, null).getFirst();
        assertEquals("88", selected.sourceId());
        assertEquals(5, selected.sourceVersion());
        assertEquals("-12.50", selected.sourceRemaining());
        verify(lines).allocations("SALE_RETURN", List.of(88L), null);
        // 使用实际序列化确认长键按字符串输出，普通单头来源不产生额外键。
        var mapper = new ObjectMapper();
        assertEquals("9007199254740993135", mapper.valueToTree(selected).path("sourceDocumentId").textValue());
        var simple = new StatementSources.Origin(88L, "ST", BigDecimal.TEN, 1);
        assertNull(FinanceService.quote("SUPPLY", simple, BigDecimal.ZERO, true).sourceDocumentId());
        // 开放入口和管理端代办均沿用原有返回，不给应用增加未授权的可读字段。
        RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
        assertFalse(mapper.valueToTree(FinanceService.quote("SALE_RETURN", origin, BigDecimal.ZERO, true)).has("sourceDocumentId"));
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        RequestUtil.setOpenAccount(7L);
        assertNull(FinanceService.quote("SALE_RETURN", origin, BigDecimal.ZERO, true).sourceDocumentId());
        RequestUtil.setOpenAccount(null);
        // 即便具有全部常规写字段授权，也不能通过动态输入伪造单头关系。
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(finance, "patch",
                receivablestatement, new FinanceLine(), Map.of("sourceDocumentId", "42"), true));
        when(fields.canView(receivablestatement.resource, "sourceId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> finance.origins(receivablestatement, "SALE_RETURN", "CUSTOMER", 9L, 4L, null));
        verify(stock).options("SALE_RETURN", "CUSTOMER", 9L, 4L, null);
    }

    /** 合单和拆单都按来源类型、数字行键判重，正负来源同号不合并。 */
    @Test
    void groupUsesCanonicalLineIdsAndConsistentLockOrder() {
        // 混合来源包含同数字行键，出库两行的数字大小和字典序不同。
        var first = source("SALE", "2");
        var second = source("SALE", "10");
        var returned = source("SALE_RETURN", "2");
        assertEquals(List.of(first, second, returned),
                FinanceService.orderedSources(receivablestatement, List.of(returned, second, first)));
        for (var alias : List.of("2", "002", "+2", " 2 ")) {
            assertThrows(BusinessException.class, () -> FinanceService.orderedSources(receivablestatement,
                    List.of(returned, source(" SALE_RETURN ", alias))));
        }
        assertThrows(BusinessException.class, () -> FinanceService.orderedSources(receivablestatement,
                List.of(first, source("COOP", "3"))));
        assertThrows(BusinessException.class, () -> FinanceService.orderedSources(receivablestatement,
                List.of(first, source("SALE", ""))));
    }

    /** 仅组装请求中的来源键，不涉及实际开单。 */
    private static FinanceUpdateDTO.Item source(String type, String id) {
        var input = new FinanceUpdateDTO.Item();
        input.put("sourceType", type);
        input.put("sourceId", id);
        return input;
    }

    /** 退货只允许负数全额使用一次，已被占用或版本变化时拒绝重复记账。 */
    @Test
    void statementRequiresEntireSignedSourceAndCurrentVersion() {
        var origin = new StatementSources.Origin(9L, "SA#1", new BigDecimal("-10.555"), 3);
        var open = FinanceService.quote("SALE_RETURN", origin, BigDecimal.ZERO, true);
        assertEquals("-10.56", open.sourceRemaining());
        var row = line("-10.56");
        row.sourceVersion = 3;
        FinanceService.validateAllocation(receivablestatement, row, open);
        var taken = FinanceService.quote("SALE_RETURN", origin, new BigDecimal("10.56"), true);
        assertThrows(BusinessException.class, () -> FinanceService.validateAllocation(receivablestatement, row, taken));
        row.sourceVersion = 2;
        assertThrows(BusinessException.class, () -> FinanceService.validateAllocation(receivablestatement, row, open));
        row.sourceVersion = 3;
        row.amount = new BigDecimal("-10");
        assertThrows(BusinessException.class, () -> FinanceService.validateAllocation(receivablestatement, row, open));
    }

    /** 预付按原始精度向下保留分，不用四舍五入放宽上限；核对过账和冲销方向。 */
    @Test
    void prepaymentQuotaAndDirection() {
        assertTrue(prepayment.linked() && prepayment.matchSource() && prepayment.hasAccount());
        assertTrue(prepayment.sourceTypes().containsAll(List.of("FABRIC_PURCHASE", "ACCESSORY_PURCHASE", "BUY", "PROCESS", "MATERIAL")));
        assertFalse(prepayment.sourceTypes().contains("SUPPLY"));
        var amount = StatementSources.limit(new BigDecimal("100.99999999"));
        assertEquals(new BigDecimal("100.99"), amount);
        var source = new StatementSources.Origin(8L, "PO-8", amount, 7);
        var offer = FinanceService.quote("MATERIAL", source, new BigDecimal("40.00"), false);
        FinanceService.validateAllocation(prepayment, line("60.99"), offer);
        assertThrows(BusinessException.class, () -> FinanceService.validateAllocation(prepayment, line("61.00"), offer));
        var doc = document(prepayment);
        FinanceService.calculate(prepayment, doc, List.of(line("60.99")));
        assertEquals(new BigDecimal("-60.99"), FinanceService.entry(prepayment, doc, POSTED).amount);
        assertEquals(new BigDecimal("60.99"), FinanceService.entry(prepayment, doc, REVERSED).amount);
        assertThrows(BusinessException.class, () -> FinanceService.calculate(prepayment, doc, List.of(line("-1"))));
    }

    /** 普通收付只扣剩余额，零额和超出一分都拒绝。 */
    @Test
    void receiptsShareTheRemainingCapacityWithMatches() {
        for (var kind : List.of(receipt, payout)) {
            var original = new StatementSources.Origin(9L, "ST", new BigDecimal("100.00"), 2);
            var offer = FinanceService.quote(kind.sourceTypes().getFirst(), original, new BigDecimal("20.01"), false);
            assertEquals("79.99", offer.sourceRemaining());
            FinanceService.validateAllocation(kind, line("30"), offer);
            FinanceService.validateAllocation(kind, line("79.99"), offer);
            for (String invalid : List.of("80", "0", "-0.01")) {
                assertThrows(BusinessException.class, () -> FinanceService.validateAllocation(kind, line(invalid), offer));
            }
            var doc = document(kind);
            doc.kind = kind.sourceTypes().getFirst();
            doc.status = "POSTED";
            doc.totalAmount = original.amount();
            assertEquals(BigDecimal.ZERO, FinanceMatchService.available(doc, Map.of()));
            doc.settled = true;
            assertEquals(new BigDecimal("79.99"), FinanceMatchService.available(doc, Map.of(doc.id, new BigDecimal("20.01"))));
        }
    }

    /** 撤销本单金额或上游记录时，不能借来源可用额或对账总额反推。 */
    @Test
    void sourcePermissionsProtectStatementAmounts() {
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var k = FinanceKind.receivablestatement;
        var claims = mock(FinanceLineDao.class);
        var upstream = mock(StatementSources.class);
        var reader = new FinanceService(null, claims, null, null, fields,
                null, null, null, null, null, null, null, null, upstream);
        var parent = document(k);
        var row = line("10");
        row.sourceType = "SALE";
        row.sourceId = 88L;
        when(claims.selectList(any())).thenReturn(List.of(row));
        assertFalse(reader.statementReadable(k, parent));
        when(upstream.resolve("SALE", "CUSTOMER", 9L, 4L, 88L, false))
                .thenReturn(new StatementSources.Origin(88L, "ST#1", row.amount, 1));
        assertTrue(reader.statementReadable(k, parent));
        assertTrue(reader.authorized(k, "sourceAmount"));
        when(fields.canView(k.resource, "amount")).thenReturn(false);
        assertFalse(reader.authorized(k, "sourceRemaining"));
        assertFalse(reader.authorized(k, "sourceAmount"));
    }

    /** 仅人员关联的预付款不可导出。对象撤权时表头排序和筛选不能保留该单。 */
    @Test
    void exportAndHeaderRespectOriginalScopeAndPartner() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "headers"), FinanceDocument.class);
        var docs = mock(FinanceDocumentDao.class);
        var sources = mock(FinanceSources.class);
        var resolver = mock(DataScopeResolver.class);
        var finance = new FinanceService(docs, null, null, sources, fields, new DataScopeOperations(resolver), resolver,
                mock(PageDesignService.class), null, null, null, null, null, null);
        var grants = new UserPermission();
        grants.setPermissionList(List.of(prepayment.permission + "query", prepayment.permission + "export"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        when(resolver.resolve(prepayment.scope)).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 5L, List.of()));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var doc = document(prepayment);
        when(docs.selectList(any())).thenReturn(List.of(doc));
        when(sources.names(eq(prepayment), eq("currencyId"), any(), any(), eq(false))).thenReturn(Map.of(4L, "人民币"));
        when(docs.selectPage(any(Page.class), any())).thenAnswer(call -> {
            var query = call.getArgument(1, com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper.class);
            var sql = query.getSqlSegment();
            assertTrue(sql.contains("create_by") && sql.contains("NOT IN"), sql);
            assertTrue(query.getParamNameValuePairs().containsValue(doc.id));
            return new Page<FinanceDocument>();
        });
        var input = new FinanceQueryDTO();
        var sort = new PageParam.HeaderSort();
        sort.setField("totalAmount");
        sort.setAsc(true);
        input.setHeaderSort(sort);
        finance.exportRows(prepayment, input, ignored -> fail());
        input.setHeaderSort(null);
        var filter = new PageParam.HeaderFilter();
        filter.setField("baseAmount");
        filter.setValue("100");
        input.setHeaderFilters(List.of(filter));
        finance.exportRows(prepayment, input, ignored -> fail());
        // 仅有扩展阅读范围而原范围查不到该单时，明细动态导出同样拒绝。
        assertThrows(BusinessException.class, () -> finance.workbook(prepayment, doc.id, false));
        verify(resolver, never()).read(prepayment.scope);
        verify(docs, times(2)).selectPage(any(Page.class), any());
    }

    /** 各类单据逐项试算 -> 原币和本币均按原额完整冲回。 */
    @Test
    void directionsAndWholeDocumentRounding() {
        for (var kind : FinanceKind.values()) {
            // 每行 0.02 单独舍入得 0.03，整单应为 0.05。
            var doc = document(kind);
            FinanceService.calculate(kind, doc, List.of(line("0.02"), line("0.02")));
            assertEquals(new BigDecimal("0.05"), doc.baseAmount);
            // 预收款以负方向记账，冲销金额与原值完全相反。
            var post = FinanceService.entry(kind, doc, POSTED);
            var reverse = FinanceService.entry(kind, doc, REVERSED);
            assertEquals(kind.positiveOnly() ? "-0.04" : "0.04", post.amount.toPlainString());
            assertEquals(post.amount.negate(), reverse.amount);
            assertEquals(post.baseAmount.negate(), reverse.baseAmount);
            assertThrows(BusinessException.class, () -> FinanceService.entry(kind, doc, APPROVED));
        }
    }

    /** 负数调账、异常费用与期初 -> 核验预收强制正数、其他单据非零合计。 */
    @Test
    void rejectsInvalidSignsAndZeroTotal() {
        for (var kind : List.of(payableadjust, payableopening, payableexpense, receivableadjust, receivableexpense, receivableopening)) {
            // 负向期初和调账的符号必须保留。
            var doc = document(kind);
            FinanceService.calculate(kind, doc, List.of(line("-1.02")));
            assertEquals(new BigDecimal("-1.28"), doc.baseAmount);
            assertThrows(BusinessException.class, () -> FinanceService.calculate(kind, doc, List.of(line("1"), line("-1"))));
        }
        // 不以负数预收单模拟退款。
        assertThrows(BusinessException.class, () -> FinanceService.calculate(advance, document(advance), List.of(line("-1"))));
    }

    /** 异常费用减款与加款相抵 -> 按负合计过账 -> 原币与本币均反向冲销。 */
    @Test
    void negativeExpenseReducesPayableAndReversesExactly() {
        // 两行共调减 19.98，按整单汇率 1.25 折合本币 24.975，四舍五入为 24.98。
        var doc = document(payableexpense);
        var deduction = line("-20.01");
        var addition = line("0.03");
        var rows = List.of(deduction, addition);
        // 减款即使有另一行已填写原因，也必须说明本行原因。
        deduction.reason = " ";
        assertThrows(BusinessException.class, () -> FinanceService.calculate(payableexpense, doc, rows));
        deduction.reason = "退回重复计费";
        FinanceService.calculate(payableexpense, doc, rows);
        var posted = FinanceService.entry(payableexpense, doc, POSTED);
        assertEquals(new BigDecimal("-19.98"), posted.amount);
        assertEquals(new BigDecimal("-24.98"), posted.baseAmount);
        var reverse = FinanceService.entry(payableexpense, doc, REVERSED);
        assertEquals(new BigDecimal("19.98"), reverse.amount);
        assertEquals(new BigDecimal("24.98"), reverse.baseAmount);
        assertThrows(BusinessException.class, () -> FinanceService.calculate(payableexpense, doc, List.of(line("0"))));
    }

    /** 检查入口对象类型 -> 核对预收账户、调账及异常费用原因。 */
    @Test
    void validatesModuleSpecificFields() {
        // 记录类型即使主键相同也不可交叉。
        assertFalse(FinanceService.validType(advance, "SUPPLIER"));
        assertFalse(FinanceService.validType(payableopening, "CUSTOMER"));
        assertTrue(FinanceService.validType(payableadjust, "SUPPLIER"));
        var doc = document(advance);
        doc.accountId = null;
        assertThrows(BusinessException.class, () -> FinanceService.calculate(advance, doc, List.of(line("1"))));
        // 必填原因不能提交纯空白。
        var row = line("7.33");
        row.reason = " ";
        for (var kind : List.of(payableadjust, receivableadjust, payableexpense, receivableexpense)) {
            assertThrows(BusinessException.class, () -> FinanceService.calculate(kind, document(kind), List.of(row)));
        }
    }

    /** 穷举所有前置状态与流转 -> 验证过账、反审核和冲销不可重放。 */
    @Test
    void transitionMatrixIsClosed() {
        // 每个动作仅对应唯一前态和后态。
        var actions = Map.of("approve", List.of(DRAFT, APPROVED), "unapprove", List.of(APPROVED, DRAFT),
                "post", List.of(APPROVED, POSTED), "reverse", List.of(POSTED, REVERSED), "void", List.of(DRAFT, VOID));
        for (var current : Status.values()) {
            for (var action : advance.transitions()) {
                var path = actions.get(action);
                if (path.getFirst() == current) assertEquals(path.getLast(), FinanceService.next(current.name(), action));
                else assertThrows(BusinessException.class, () -> FinanceService.next(current.name(), action));
            }
        }
        // 未注册动作不得绕过状态转换。
        assertThrows(BusinessException.class, () -> FinanceService.next("POSTED", "delete"));
    }

    /** 测试精度上界 -> 拒绝科学计数法和超限金额 -> 保留外部编号前导零。 */
    @Test
    void enforcesDecimalAndReferenceBoundaries() {
        // 汇率允许六位小数，金额只允许两位。
        assertEquals(new BigDecimal("999999.999999"), FinanceService.parse(BigDecimal.class, "999999.999999", "exchangeRate"));
        for (var value : List.of("0.00001", "1e8", "1000000000000.00")) {
            assertThrows(BusinessException.class, () -> FinanceService.parse(BigDecimal.class, value, "amount"));
        }
        assertEquals("0002", FinanceService.parse(String.class, "0002", "receiptNo"));
    }

    /** 逐项撤销明细、金额和汇率 -> 合计及余额不能用于反推受限值。 */
    @Test
    void derivedFieldsFollowOriginalColumnAccess() {
        // 先授予基础字段。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        assertTrue(service.authorized(advance, "balance"));
        when(fields.canView(advance.resource, "exchangeRate")).thenReturn(false);
        assertFalse(service.authorized(advance, "baseAmount"));
        assertTrue(service.authorized(advance, "totalAmount"));
        // 隐藏原币金额时原币合计和可见余额同时消失。
        when(fields.canView(advance.resource, "amount")).thenReturn(false);
        assertFalse(service.authorized(advance, "totalAmount"));
        assertFalse(service.authorized(advance, "balance"));
        when(fields.canView(advance.resource, "lines")).thenReturn(false);
        assertFalse(service.authorized(advance, "subjectId"));
        assertFalse(service.authorized(receivableadjust, "accountId"));
    }

    /** 只授审核权 -> 直接调用过账和冲销 -> 在查询数据库前拒绝。 */
    @Test
    void dedicatedActionPermissionsAreIndependent() {
        // 普通用户没有预收款过账、冲销权限。
        RequestUtil.setRequestUser(mock(RequestUser.class));
        var grants = new UserPermission();
        grants.setPermissionList(List.of(advance.permission + "query", advance.permission + "approve"));
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView(advance.resource, "status")).thenReturn(true);
        var input = new FinanceUpdateDTO.Transition(1L, 1);
        assertDoesNotThrow(() -> service.require(advance, "approve"));
        for (var action : List.of("post", "reverse", "unapprove", "void")) {
            assertThrows(BusinessException.class, () -> service.transition(advance, action, input));
        }
    }

    /** 撤回金额查看权 -> 修改科目被拒，原科目不变时仍可编辑原因。 */
    @Test
    void changingSubjectNeedsAmountVisibilityButReasonDoesNot() {
        // 仍有整组和科目授权，只撤销明细金额。
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView(payableadjust.resource, "amount")).thenReturn(false);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        var before = line("95.01");
        before.id = 70L;
        var item = new FinanceUpdateDTO.Item();
        item.setId(before.id);
        item.put("subjectId", "2");
        var input = new FinanceUpdateDTO();
        input.setLines(List.of(item));
        assertThrows(BusinessException.class, () -> service.merge(payableadjust, input, List.of(before), false));
        // 相同科目的完整表单不应被误拒，金额保持精确原值。
        item.put("subjectId", "1");
        item.put("reason", "补充说明");
        var kept = service.merge(payableadjust, input, List.of(before), false).getFirst();
        assertEquals("补充说明", kept.reason);
        assertEquals(before.amount, kept.amount);
    }

    /** 旧供应商权限被撤销 -> 提交新的可见加工厂 -> 在转移原金额之前拒绝。 */
    @Test
    void cannotRebindHiddenSupplierToVisibleFactory() {
        // 普通用户仅持有当前单据的编辑授权。
        RequestUtil.setRequestUser(mock(RequestUser.class));
        var grants = new UserPermission();
        grants.setPermissionList(List.of(payableadjust.permission + "query", payableadjust.permission + "update"));
        RequestUtil.setPermissionSource(() -> grants);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        // 初始化离线 Lambda 条件使用的实体列映射。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "finance");
        TableInfoHelper.initTableInfo(assistant, FinanceDocument.class);
        TableInfoHelper.initTableInfo(assistant, FinanceLine.class);
        // 模拟已锁定且版本正确的原单。
        var docs = mock(FinanceDocumentDao.class);
        var lines = mock(FinanceLineDao.class);
        var sources = mock(FinanceSources.class);
        var resolver = mock(DataScopeResolver.class);
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 7L, List.of());
        when(resolver.resolve(payableadjust.scope)).thenReturn(scope);
        var original = document(payableadjust);
        original.status = DRAFT.name();
        original.version = 2;
        original.partnerType = "SUPPLIER";
        when(docs.lock(payableadjust.name(), original.id, scope)).thenReturn(original.id);
        when(docs.selectOne(any())).thenReturn(original);
        when(lines.selectList(any())).thenReturn(List.of(line("33.00")));
        // 即使可访问新对象，也不能跳过旧供应商可见性检查。
        when(sources.names(payableadjust, "partnerId", "FACTORY", List.of(12L), true)).thenReturn(Map.of(12L, "工厂"));
        var finance = new FinanceService(docs, lines, null, sources, fields, new DataScopeOperations(resolver),
                resolver, null, null, null, null, null, null, null);
        var input = new FinanceUpdateDTO();
        input.setId(original.id);
        input.setVersion(original.version);
        input.put("partnerType", "FACTORY");
        input.put("partnerId", "12");
        assertThrows(BusinessException.class, () -> finance.save(payableadjust, input, false));
        verify(sources).names(payableadjust, "partnerId", "SUPPLIER", List.of(9L), false);
        verifyNoMoreInteractions(sources);
    }

    /** 同一事务锁前复核与锁后扣减不能复用第一次看到的占用。 */
    @Test
    void allocationStatementsRefreshEvenOnIdenticalParameters() throws IOException {
        var config = new Configuration();
        for (var entry : Map.of("FinanceDocumentDao", "lock", "FinanceLineDao", "allocations").entrySet()) {
            var path = "mapper/business/finance/" + entry.getKey() + ".xml";
            try (var stream = Resources.getResourceAsStream(path)) {
                new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
            }
            var statement = config.getMappedStatement(entry.getValue());
            assertTrue(statement.isFlushCacheRequired());
            assertFalse(statement.isUseCache());
        }
        var allocation = config.getMappedStatement("allocations");
        var sql = allocation.getBoundSql(Map.of("type","receivablestatement","ids",List.of(1L,2L),"excluding",7L)).getSql();
        var reverse = config.getMappedStatement(FinanceDocumentDao.class.getName() + ".prepaymentReferences");
        for (boolean deleting : List.of(true, false)) {
            var guard = reverse.getBoundSql(Map.of("type", "MATERIAL", "id", 22L, "deleting", deleting)).getSql();
            assertTrue(guard.contains("source_type = ?") && guard.contains("source_id = ?") && guard.contains("FOR SHARE"));
            assertEquals(!deleting, guard.contains("d.status IN"));
        }
        assertTrue(sql.contains("l.document_id != ?"));
        assertTrue(sql.contains("DRAFT") && sql.contains("APPROVED") && sql.contains("POSTED"));
        assertFalse(sql.contains("REVERSED") || sql.contains("VOID"));
        assertTrue(allocation.getBoundSql(Map.of("type","SALE","ids",List.of())).getSql().contains("1 = 0"));
    }

    /** 解析台账流水 SQL -> 核对范围和截止日期绑定 -> 验证缺参时不扩大读取。 */
    @Test
    void ledgerMovementsUseOnlyAuthorizedDocumentsThroughTheCutoff() throws IOException {
        // 仅加载财务流水的 XML，避免为了检查授权边界依赖开发库中的现存单据。
        var config = new Configuration();
        // 与运行时 MyBatis 使用同一个资源路径。
        var path = "mapper/business/finance/FinanceEntryDao.xml";
        try (var stream = Resources.getResourceAsStream(path)) {
            // 解析实际动态 SQL 和参数映射。
            new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
        }
        // 以两张已授权单据和季度末为例，原过账不能随次季冲销而消失。
        var statement = config.getMappedStatement(FinanceEntryDao.class.getName() + ".movements");
        // 截止日仅约束流水时间，期初不能按业务日期预先截断。
        var args = new HashMap<String, Object>();
        // 缺少截止日或没有授权来源单时不应产生全表读取。
        args.put("ids", List.of(1L, 2L));
        assertTrue(statement.getBoundSql(args).getSql().contains("1 = 0"));
        args.put("endDate", LocalDate.of(2026, 9, 30));
        // 两个来源及一个截止日均应作为参数绑定，不能以原始文本拼接。
        var bound = statement.getBoundSql(args);
        assertEquals(3, bound.getParameterMappings().size());
        // 过账与冲销分别取数，不得按当前状态剔除冲销单或按明细行重复累计。
        var sql = bound.getSql().replaceAll("\\s+", " ");
        assertTrue(sql.contains("d.deleted = 0") && sql.contains("e.document_id IN"));
        assertTrue(sql.contains("'POSTED', 'REVERSED'") && sql.contains("e.create_time <= CONCAT(?"));
        assertFalse(sql.contains("d.status") || sql.contains("finance_line") || sql.contains("finance_match"));
        assertFalse(sql.contains("e.create_time >="));
        // 发生额无须结转初始余额，起始日必须和截止日一起绑定到流水查询。
        args.put("startDate", LocalDate.of(2026, 7, 1));
        var activity = statement.getBoundSql(args);
        assertEquals(4, activity.getParameterMappings().size());
        assertTrue(activity.getSql().contains("e.create_time >= ?"));
        // 原单和现金单均按流水时点剔除冲销，核销确认含当秒、撤回不含当秒。
        var links = config.getMappedStatement(FinanceEntryDao.class.getName() + ".links");
        args.put("kind", "payableadjust");
        assertFalse(links.getBoundSql(args).getSql().contains("m.confirmed_time"));
        args.put("openAsOf", LocalDate.of(2026, 9, 30).atTime(23, 59, 59));
        var open = statement.getBoundSql(args).getSql();
        assertTrue(open.contains("e.create_time <= ?") && open.contains("r.create_time <= ?"));
        var historic = links.getBoundSql(args).getSql();
        assertTrue(historic.contains("m.confirmed_time <= ?") && historic.contains("m.withdrawn_time > ?"));
        assertTrue(historic.contains("r.event_type = 'REVERSED'") && historic.contains("r.create_time <= ?"));
        assertFalse(historic.contains("d.status = 'POSTED'"));
        args.remove("openAsOf");
        // 空集合也必须明确拒读。
        args.put("ids", List.of());
        assertTrue(statement.getBoundSql(args).getSql().contains("1 = 0"));
    }

    /** 离线解析真实 XML -> 检查混合、本人及无权范围在锁单与聚合中均有效。 */
    @Test
    void mapperScopesAreBoundBeforeLedgerAggregation() throws IOException {
        // 仅读取映射，不创建数据库连接。
        var config = new Configuration();
        String path = "mapper/business/finance/FinanceDocumentDao.xml";
        try (var stream = Resources.getResourceAsStream(path)) {
            new XMLMapperBuilder(stream, config, path, config.getSqlFragments()).parse();
        }
        // 同一份授权条件应同时传给单据锁及跨模块余额。
        var params = new HashMap<String, Object>();
        params.put("kind", advance.name());
        params.put("id", 10L);
        params.put("items", List.of(document(advance)));
        for (String method : List.of("balances", "lock")) {
            var query = config.getMappedStatement(FinanceDocumentDao.class.getName() + "." + method);
            params.put("dataScope", new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 7L, List.of(8L)));
            String mixed = query.getBoundSql(params).getSql().replaceAll("\\s+", " ");
            assertTrue(mixed.contains("d.deleted = 0 AND d.kind = ?"));
            assertTrue(mixed.contains("AND (d.department_id IN") && mixed.replace(" ", "").contains("ORd.create_by=?)"), mixed);
            params.put("dataScope", new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of()));
            assertTrue(query.getBoundSql(params).getSql().contains("AND d.create_by = ?"));
            params.put("dataScope", new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 7L, List.of()));
            assertTrue(query.getBoundSql(params).getSql().contains("AND 1 = 0"));
        }
    }
}
