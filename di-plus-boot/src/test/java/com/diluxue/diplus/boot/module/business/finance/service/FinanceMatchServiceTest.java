package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceMatchDao;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceMatch;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;

import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.*;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceKind.MatchStatus.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 双边金额、独立授权、占用及释放验证，所有持久化操作均为内存模拟。
 * @author DiPlus
 * @since 2026/12/28
 */
class FinanceMatchServiceTest {
    private final FinanceService finance = mock(FinanceService.class);
    private final FinanceSources sources = mock(FinanceSources.class);
    private final FinanceDocumentDao docs = mock(FinanceDocumentDao.class);
    private final FinanceMatchDao rows = mock(FinanceMatchDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final FinanceMatchService service = new FinanceMatchService(finance, sources, docs, rows, fields, new DataScopeOperations(resolver));
    private final FinanceDocument src = doc(advance, 11L, "100.20");
    private final FinanceDocument dest = doc(receivableopening, 22L, "90.00");

    /** 构造已过账且同一往来对象的单据。 */
    private static FinanceDocument doc(FinanceKind k, Long id, String amount) {
        var row = new FinanceDocument();
        row.id = id;
        row.kind = k.name();
        row.status = Status.POSTED.name();
        row.version = 1;
        row.partnerType = k.payable ? "SUPPLIER" : "CUSTOMER";
        row.partnerId = 15L;
        row.currencyCode = "CNY";
        row.currencyId = 3L;
        row.totalAmount = new BigDecimal(amount);
        return row;
    }

    /** 设置双侧单据和姓名、币种、金额等授权，不模拟管理员。 */
    @BeforeEach
    void setup() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "finance-match");
        TableInfoHelper.initTableInfo(assistant, FinanceDocument.class);
        TableInfoHelper.initTableInfo(assistant, FinanceMatch.class);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        var grants = new UserPermission();
        grants.setPermissionList(List.of(advance.permission + "query", advance.permission + "matchQuery",
                receivableopening.permission + "query", receivableopening.permission + "matchQuery"));
        RequestUtil.setPermissionSource(() -> grants);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 5L, List.of()));
        when(finance.authorized(any(), anyString())).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(finance.read(advance, src.id, true, false)).thenReturn(src);
        when(finance.read(receivableopening, dest.id, true, false)).thenReturn(dest);
        when(sources.names(any(), eq("partnerId"), anyString(), any(), eq(false))).thenReturn(Map.of(15L, "客户"));
        when(sources.names(any(), eq("currencyId"), isNull(), any(), eq(false))).thenReturn(Map.of(3L, "人民币"));
        when(docs.exists(any())).thenReturn(true);
    }

    /** 还原线程身份。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 关系仅限正确类型、对象身份、币种编码；允许跨币种期间。 */
    @Test
    void sameIdentityAndCurrencyCode() {
        assertEquals(List.of(payableopening, payableadjust, FinanceKind.payablestatement), payableexpense.counterparts());
        assertEquals(List.of(receivableopening, receivableadjust, FinanceKind.receivableexpense, FinanceKind.receivablestatement), advance.counterparts());
        dest.currencyId = 33L;
        assertTrue(FinanceMatchService.sameAccount(src, dest));
        dest.currencyCode = "USD";
        assertFalse(FinanceMatchService.sameAccount(src, dest));
        dest.currencyCode = "CNY";
        dest.partnerId++;
        assertFalse(FinanceMatchService.sameAccount(src, dest));
        dest.partnerId--;
        dest.partnerType = "FACTORY";
        assertFalse(FinanceMatchService.sameAccount(src, dest));
    }

    /** 调账正负、终态和双向占用条件。 */
    @Test
    void directionAndRelease() {
        assertEquals(BigDecimal.ZERO, FinanceMatchService.available(doc(receivableadjust, 1L, "-1.00"), Map.of()));
        assertEquals(new BigDecimal("1.23"), FinanceMatchService.available(doc(payableadjust, 1L, "-5.00"), Map.of(1L,new BigDecimal("3.77"))));
        dest.status = Status.REVERSED.name();
        assertEquals(BigDecimal.ZERO, FinanceMatchService.available(dest, Map.of()));
        for (var k : FinanceKind.values()) {
            var q = FinanceMatchService.active(k, List.of(3L));
            assertTrue(q.getSqlSegment().contains(k.matchSource() ? "source_id" : "target_id"));
            assertTrue(q.getParamNameValuePairs().values().containsAll(List.of("DRAFT", "CONFIRMED", 3L)));
            assertFalse(q.getParamNameValuePairs().values().contains("VOID"));
            assertFalse(q.getParamNameValuePairs().values().contains("WITHDRAWN"));
        }
    }

    /** 只授予此次核销和可见目标，和应收路径完全分开。 */
    private void payableAccess(FinanceKind kind) {
        src.kind = kind.name();
        src.partnerType = "SUPPLIER";
        dest.kind = payableopening.name();
        dest.partnerType = "SUPPLIER";
        var grants = new UserPermission();
        grants.setPermissionList(List.of(kind.permission + "query", kind.permission + "matchQuery",
                payableopening.permission + "query", payableopening.permission + "matchQuery"));
        RequestUtil.setPermissionSource(() -> grants);
        when(finance.read(kind, src.id, true, false)).thenReturn(src);
        when(finance.read(payableopening, dest.id, true, false)).thenReturn(dest);
        when(finance.statementReadable(kind, src)).thenReturn(true);
        when(rows.insert(any(FinanceMatch.class))).thenAnswer(call -> {
            call.getArgument(0, FinanceMatch.class).id = 772L;
            return 1;
        });
    }

    /** 预付款只能抵正数，同一目标的普通付款草稿与抵扣同时占用。来源撤权立即失效。 */
    @Test
    void prepaymentObeysBothPermissionsAndRemaining() {
        payableAccess(prepayment);
        when(finance.cashOccupied(payableopening, List.of(dest.id))).thenReturn(Map.of(dest.id, new BigDecimal("40.00")));
        assertThrows(BusinessException.class, () -> service.save(prepayment, input("50.01"), true));
        assertEquals("772", service.save(prepayment, input("50.00"), true));
        dest.totalAmount = dest.totalAmount.negate();
        assertThrows(BusinessException.class, () -> service.save(prepayment, input("1.00"), true));
        dest.totalAmount = dest.totalAmount.negate();
        when(finance.statementReadable(prepayment, src)).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.save(prepayment, input("1.00"), true));
        verify(rows, times(1)).insert(any(FinanceMatch.class));
    }

    /** 正向费用先扣直接付款。草稿只占发起方，确认才增加目标可付金额。 */
    @Test
    void positiveFeeSharesDirectAndTransferredAmounts() {
        payableAccess(payableexpense);
        when(finance.cashOccupied(payableexpense, List.of(src.id))).thenReturn(Map.of(src.id, new BigDecimal("10.00")));
        assertThrows(BusinessException.class, () -> service.save(payableexpense, input("90.21"), true));
        assertEquals("772", service.save(payableexpense, input("90.20"), true));
        var transfer = new FinanceMatch();
        transfer.amount = new BigDecimal("90.20");
        transfer.status = DRAFT.name();
        assertEquals(BigDecimal.ZERO, FinanceMatchService.targetClaim(true, transfer));
        transfer.status = CONFIRMED.name();
        assertEquals(transfer.amount.negate(), FinanceMatchService.targetClaim(true, transfer));
        assertEquals(transfer.amount, FinanceMatchService.targetClaim(false, transfer));
    }

    /** 已确认的加费已被支付或抵扣时，撤回会使目标超额，必须先退回下游。 */
    @Test
    void cannotWithdrawUsedSurcharge() {
        payableAccess(payableexpense);
        var transfer = new FinanceMatch();
        transfer.id = 773L;
        transfer.version = 1;
        transfer.status = CONFIRMED.name();
        transfer.amount = new BigDecimal("10.00");
        transfer.sourceId = src.id;
        transfer.targetId = dest.id;
        when(rows.selectById(transfer.id)).thenReturn(transfer);
        when(finance.cashOccupied(payableopening, List.of(dest.id))).thenReturn(Map.of(dest.id, new BigDecimal("90.01")));
        var input = new FinanceUpdateDTO.Transition(transfer.id, transfer.version);
        assertThrows(BusinessException.class, () -> service.transition(payableexpense, "withdraw", input));
        verify(rows, never()).update(any(FinanceMatch.class), any());
    }

    /** 核销确认和撤回在同一行保存两个时间，不以最后一次更新时间覆盖确认时间。 */
    @Test
    void stampsConfirmationAndWithdrawalOnce() {
        var row = new FinanceMatch();
        row.id = 773L;
        row.version = 1;
        row.status = DRAFT.name();
        row.amount = new BigDecimal("10.00");
        row.sourceId = src.id;
        row.targetId = dest.id;
        when(rows.selectById(row.id)).thenReturn(row);
        when(rows.update(eq(row), any())).thenReturn(1);
        var input = new FinanceUpdateDTO.Transition(row.id, row.version);
        service.transition(advance, "confirm", input);
        var confirmed = row.confirmedTime;
        assertNotNull(confirmed);
        assertNull(row.withdrawnTime);
        service.transition(advance, "withdraw", input);
        assertEquals(confirmed, row.confirmedTime);
        assertFalse(row.withdrawnTime.isBefore(confirmed));
        assertThrows(BusinessException.class, () -> service.transition(advance, "confirm", input));
        verify(rows, times(2)).update(eq(row), any());
    }

    /** 所有允许和不允许的流转边逐一检查。 */
    @Test
    void transitionsAreTerminal() {
        var allowed = Map.of("DRAFT:confirm", CONFIRMED, "CONFIRMED:withdraw", WITHDRAWN, "DRAFT:void", VOID);
        for (var status : MatchStatus.values()) {
            for (String action : List.of("confirm", "withdraw", "void", "reverse")) {
                var target = allowed.get(status + ":" + action);
                if (target == null) assertThrows(BusinessException.class, () -> FinanceMatchService.nextMatch(status.name(), action));
                else assertEquals(target, FinanceMatchService.nextMatch(status.name(), action));
            }
        }
    }

    /** 新增用原版本草稿。 */
    private FinanceUpdateDTO.Match input(String amount) {
        return new FinanceUpdateDTO.Match(null, null, src.id, 1, dest.id, 1, new BigDecimal(amount), null);
    }

    /** 目标过量、来源过量或过期版本均不进入任何保存。 */
    @Test
    void bothSidesMustHaveQuota() {
        var current = new FinanceMatch();
        current.sourceId = src.id;
        current.targetId = dest.id;
        current.amount = new BigDecimal("60.00");
        when(rows.selectList(any())).thenReturn(List.of(current));
        assertThrows(BusinessException.class, () -> service.save(advance, input("30.01"), true));
        assertThrows(BusinessException.class, () -> service.save(advance, input("40.21"), true));
        dest.version++;
        assertThrows(BusinessException.class, () -> service.save(advance, input("1.00"), true));
        verify(finance, never()).persist(any(), any(), any());
        verify(rows, never()).insert(any(FinanceMatch.class));
    }

    /** 刚好用尽额度，写双方版本与摘要且无其他状态动作。 */
    @Test
    void reserveTouchesBothDocuments() {
        when(rows.insert(any(FinanceMatch.class))).thenAnswer(call -> {
            var row = call.getArgument(0, FinanceMatch.class);
            assertEquals("DRAFT", row.status);
            assertEquals(new BigDecimal("90.00"), row.amount);
            row.id = 553L;
            return 1;
        });
        assertEquals("553", service.save(advance, input("90.00"), true));
        verify(finance).require(advance, "matchAdd");
        verify(finance).persist(advance, src, "POSTED");
        verify(finance).persist(receivableopening, dest, "POSTED");
        verify(finance, times(2)).record(any(), anyString(), eq("POSTED"));
        verify(finance, never()).transition(any(), any(), any());
    }

    /** 经双边授权的核销单据，即使可查看，仍须另外持有对方导出权才能写入工作表。 */
    @Test
    void exportRechecksBothSides() {
        src.number = "YS-10";
        dest.number = "QC-10";
        var row = new FinanceMatch();
        row.id = 99L;
        row.sourceId = src.id;
        row.targetId = dest.id;
        row.amount = new BigDecimal("20.00");
        row.status = CONFIRMED.name();
        row.remark = "不可导出";
        when(rows.selectList(any())).thenReturn(List.of(row));
        when(finance.read(advance, src.id, false, false)).thenReturn(src);
        when(docs.selectList(any())).thenReturn(List.of(dest));
        when(fields.canView(receivableopening.resource, "matchRemark")).thenReturn(false);
        assertTrue(service.export(advance, src.id).rows().isEmpty());
        verify(finance).require(advance, "export");
        // 对方拥有导出权，但备注不可见，禁止在表头或单元格中出现敏感内容。
        var grants = new UserPermission();
        grants.setPermissionList(List.of(advance.permission + "query", advance.permission + "matchQuery", advance.permission + "export",
                receivableopening.permission + "query", receivableopening.permission + "matchQuery", receivableopening.permission + "export"));
        RequestUtil.setPermissionSource(() -> grants);
        var sheet = service.export(advance, src.id);
        assertEquals(1, sheet.rows().size());
        var cells = sheet.rows().getFirst();
        assertFalse(cells.containsKey("核销备注"));
        assertEquals("确认", cells.get("核销状态"));
        assertEquals("80.20", cells.get("来源可用额"));
        assertEquals("70.00", cells.get("目标可用额"));
        assertEquals("QC-10", cells.get("目标单号"));
    }

    /** 任意一方撤回时间授权，来源和目标两侧均不得回显对应时间。 */
    @Test
    void timestampsUseIntersectionInBothDirections() {
        var row = new FinanceMatch();
        row.id = 41L;
        row.sourceId = src.id;
        row.targetId = dest.id;
        row.status = CONFIRMED.name();
        row.amount = BigDecimal.TEN;
        row.setCreateTime(LocalDateTime.of(2026, 12, 28, 8, 0));
        row.setUpdateTime(row.getCreateTime().plusMinutes(20));
        when(rows.selectList(any())).thenReturn(List.of(row));
        when(finance.read(advance, src.id, false, true)).thenReturn(src);
        when(finance.read(receivableopening, dest.id, false, true)).thenReturn(dest);
        when(resolver.read(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 5L, List.of()));
        when(docs.selectList(any())).thenReturn(List.of(dest)).thenReturn(List.of(src)).thenReturn(List.of(dest));
        when(finance.authorized(receivableopening, "createTime")).thenReturn(false);
        var first = service.page(advance, src.id).list().getFirst();
        assertNull(first.createTime());
        assertEquals(row.getUpdateTime(), first.updateTime());
        when(finance.authorized(advance, "updateTime")).thenReturn(false);
        var second = service.page(receivableopening, dest.id).list().getFirst();
        assertNull(second.createTime());
        assertNull(second.updateTime());
        when(finance.authorized(receivableopening, "createTime")).thenReturn(true);
        var last = service.page(advance, src.id).list().getFirst();
        assertEquals(row.getCreateTime(), last.createTime());
        assertNull(last.updateTime());
    }

    /** 日志权限不替代核销授权，单据操作仍照常可见，关联操作和时间不从主单历史返回。 */
    @Test
    void documentHistoryDoesNotExposeMatchStatus() {
        var logs = mock(DataChangeLogDao.class);
        var original = new FinanceService(docs, null, null, sources, fields, new DataScopeOperations(resolver), resolver,
                null, null, null, logs, rows, null, null);
        when(resolver.read(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 5L, List.of()));
        var grants = new UserPermission();
        grants.setPermissionList(List.of(advance.permission + "query", "support:dataChangeLog:query"));
        RequestUtil.setPermissionSource(() -> grants);
        when(docs.selectOne(any())).thenReturn(src);
        var events = List.of("过账", "新增核销·", "修改核销·", "确认核销·", "撤回核销·", "作废核销·");
        var history = events.stream().map(op -> {
            var entry = new DataChangeLogVO();
            entry.setOperation(op + advance.title);
            return entry;
        }).toList();
        when(logs.queryByTarget(any(), any())).thenReturn(history);
        var result = original.history(advance, src.id);
        assertEquals(1, result.size());
        assertEquals("过账" + advance.title, result.getFirst().operation());
        // 恢复查询但移除状态查看权，同样不能由普通变更记录反推核销动作。
        grants.setPermissionList(List.of(advance.permission + "query", advance.permission + "matchQuery", "support:dataChangeLog:query"));
        when(fields.canView(advance.resource, "matchStatus")).thenReturn(false);
        assertEquals(result, original.history(advance, src.id));
    }

    /** 关联目标金额或来源新增授权撤回后立即拒绝。 */
    @Test
    void missingFieldOnEitherSide() {
        when(fields.canView(receivableopening.resource, "matchAmount")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.save(advance, input("1.00"), true));
        when(fields.canView(receivableopening.resource, "matchAmount")).thenReturn(true);
        when(fields.canEdit(advance.resource + "Create", "matchTargetId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.save(advance, input("1.00"), true));
        verifyNoInteractions(rows);
    }
}
