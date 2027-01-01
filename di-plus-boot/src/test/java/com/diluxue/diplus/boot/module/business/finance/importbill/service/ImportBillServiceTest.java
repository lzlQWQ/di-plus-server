package com.diluxue.diplus.boot.module.business.finance.importbill.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.basic.trade.dao.BasicTradeDao;
import com.diluxue.diplus.boot.module.business.basic.trade.service.BasicTradeService;
import com.diluxue.diplus.boot.module.business.finance.importbill.dao.ImportBillDao;
import com.diluxue.diplus.boot.module.business.finance.importbill.domain.dto.ImportBillQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.importbill.domain.dto.ImportBillUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.importbill.domain.entity.ImportBillEntity;
import com.diluxue.diplus.boot.module.business.finance.tradefee.dao.TradeFeeDao;
import com.diluxue.diplus.boot.module.business.finance.tradefee.service.TradeFeeService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.diluxue.diplus.boot.module.business.finance.importbill.service.ImportBillService.*;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyKind.Inbound;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 进口主单的授权、并发、精度和逆向保障。所有来源均为合成数据。 */
@SuppressWarnings("unchecked")
class ImportBillServiceTest {
    private final ImportBillDao dao = mock(ImportBillDao.class);
    private final SupplyDao supply = mock(SupplyDao.class);
    private final SupplyService lots = mock(SupplyService.class);
    private final BasicTradeService ports = mock(BasicTradeService.class);
    private final TradeFeeDao fees = mock(TradeFeeDao.class);
    private final TradeFeeService target = mock(TradeFeeService.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final DataScopeOperations scopes = new DataScopeOperations(resolver);
    private final PageDesignService design = mock(PageDesignService.class);
    private final UserPermission grants = new UserPermission();
    private final ResolvedDataScope scope = new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 8L, List.of(41L));
    private ImportBillService service;

    /** 有限部门范围的普通经办人。 */
    @BeforeEach
    void setup() {
        for (var type : List.of(ImportBillEntity.class, SupplyRecord.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getSimpleName()), type);
            }
        }
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        grants.setPermissionList(List.of("finance:importbill:query", "finance:importbill:source", "finance:importbill:approve",
                "finance:importbill:unapprove", "finance:importbill:charge", "finance:importbill:void",
                "finance:tradefee:query", "finance:tradefee:add", "finance:tradefee:source", "basic:trade:query",
                Inbound.permission + "query", Inbound.permission + "inventory"));
        when(resolver.resolve(DataScopeTypeEnum.FINANCE_IMPORT_BILL)).thenReturn(scope);
        when(resolver.read(DataScopeTypeEnum.FINANCE_IMPORT_BILL)).thenReturn(scope);
        when(resolver.resolve(Inbound.scope)).thenReturn(scope);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(lots.canReadLots()).thenReturn(true);
        service = new ImportBillService(dao, supply, provider(lots), mock(BasicTradeDao.class), provider(ports), fees,
                provider(target), scopes, resolver, design, fields, null, null, null);
    }

    private static <T> ObjectProvider<T> provider(T value) {
        ObjectProvider<T> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(value);
        return provider;
    }

    @AfterEach
    void resetRequest() {
        RequestUtil.remove();
    }

    private static SupplyRecord source(long id) {
        var result = new SupplyRecord();
        result.id = id;
        result.version = 1;
        result.number = "IN" + id;
        result.batch = "BAT" + id;
        result.quantity = new BigDecimal("2.5000000001");
        return result;
    }

    private static ImportBillUpdateDTO.Packing box(String code, String volume) {
        return new ImportBillUpdateDTO.Packing(code, "BL", 2, new BigDecimal(volume), BigDecimal.TEN, BigDecimal.ONE);
    }

    private static ImportBillEntity.Line line(long id, ImportBillUpdateDTO.Packing... boxes) {
        return freeze(new ImportBillUpdateDTO.Line(id, 1, "HS", "样布", "米", new BigDecimal("1.250001"),
                "USD", new BigDecimal("2.00"), List.of(boxes)), source(id));
    }

    private static ImportBillEntity bill(ImportBillEntity.Line... rows) {
        var d = new ImportBillEntity();
        d.id = 19L;
        d.number = "IB19";
        d.version = 3;
        d.voyage = "VOYAGE";
        d.billDate = LocalDate.of(2026, 12, 31);
        d.departurePortId = 21L;
        d.arrivalPortId = 22L;
        d.status = "已审核";
        d.lines = List.of(rows);
        return d;
    }

    private static ImportBillUpdateDTO.Charge charge() {
        return new ImportBillUpdateDTO.Charge(19L, 3, 99L, new BigDecimal("13.05"), Map.of("ext_note", List.of("值")));
    }

    /** 保持原有主单可见，另行检查明细和来源范围。 */
    @Test
    void visibleDraftUsesOriginalScopeButReadDoesNotExposeMissingSources() {
        var d = bill(line(91L, box("C1", "0.000001")));
        when(dao.selectOne(any())).thenReturn(d);
        when(supply.selectList(any())).thenReturn(List.of(source(91L)));
        when(lots.postedInboundIds(anyList(), eq(false))).thenReturn(Set.of(91L));
        var result = service.detail(19L);
        assertEquals("IB19", result.number);
        assertEquals("IN91", result.lines.getFirst().sourceNumber);
        assertEquals(new BigDecimal("2.50"), result.lines.getFirst().declareAmount);
        assertEquals(new BigDecimal("0.000001"), result.lines.getFirst().packing.getFirst().volume);
        when(fields.canView(LINE, "declarePrice")).thenReturn(false);
        when(fields.canView(PACK, "grossWeight")).thenReturn(false);
        result = service.detail(19L);
        assertNull(result.lines.getFirst().declarePrice);
        assertNull(result.lines.getFirst().declareAmount);
        assertNull(result.lines.getFirst().packing.getFirst().grossWeight);
        assertEquals("C1", result.lines.getFirst().packing.getFirst().containerNo);
        when(lots.postedInboundIds(anyList(), eq(false))).thenReturn(Set.of());
        assertNull(service.detail(19L).lines);
        when(fields.canView(R, "lines")).thenReturn(false);
        assertEquals("IB19", service.detail(19L).number);
        verify(supply, times(3)).selectList(any());
    }

    @Test
    void noButtonOrOpenRequestCannotUseDetailsOrSources() {
        grants.setPermissionList(List.of("finance:importbill:source"));
        assertThrows(BusinessException.class, () -> service.sources("", 1));
        grants.setPermissionList(List.of("finance:importbill:query"));
        assertThrows(BusinessException.class, () -> service.sources("", 1));
        assertThrows(BusinessException.class, () -> service.charge(charge()));
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.financeTradeFee, List.of(19L)));
        assertTrue(service.referenceIds(PageModule.financeImportBill, List.of()).isEmpty());
        RequestUtil.setOpenAccount(9L);
        assertThrows(BusinessException.class, () -> service.detail(19L));
        assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.financeImportBill, List.of()));
        verifyNoInteractions(dao, supply, fees, target);
    }

    @Test
    void referencesOnlyReadIdsInAuthorizedDepartment() {
        when(dao.selectList(any())).thenAnswer(call -> {
            LambdaQueryWrapper<ImportBillEntity> q = call.getArgument(0);
            assertEquals("id", q.getSqlSelect());
            assertTrue(q.getSqlSegment().contains("department_id IN"));
            assertTrue(q.getParamNameValuePairs().values().containsAll(List.of(41L, 19L, 23L)));
            return List.of(bill(line(91L)));
        });
        assertEquals(Set.of(PageModule.financeImportBill), service.referenceModules());
        assertEquals(List.of(19L), service.referenceIds(PageModule.financeImportBill, List.of(19L, 23L)));
        when(fields.canView(R, "voyage")).thenReturn(false);
        var query = new ImportBillQueryDTO();
        query.setVoyage("x");
        assertThrows(BusinessException.class, () -> service.page(query));
        verify(dao).selectList(any());
        verifyNoInteractions(design);
    }

    @Test
    void editRightsCannotOverwriteHiddenValuesOrMasqueradeAsCreate() {
        var d = bill(line(91L));
        when(fields.canEdit(R + "Create", "remark")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.patch(d, Map.of("remark", "x"), true));
        service.patch(d, Map.of("remark", "允许修改"), false);
        assertEquals("允许修改", d.remark);
        assertEquals("VOYAGE", d.voyage);
        assertThrows(BusinessException.class, () -> service.patch(d, Map.of("status", "草稿"), false));
        assertThrows(BusinessException.class, () -> service.patch(d, Map.of("departmentId", "1"), false));
        assertThrows(BusinessException.class, () -> service.patch(d, Map.of("etd", "2026-02-29"), false));
        assertThrows(BusinessException.class, () -> service.patch(d, Map.of("etd", "2026-12-02", "eta", "2026-12-01"), false));
        when(fields.canEdit(PACK + "Create", "blNo")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.requireLines(true));
        service.requireLines(false);
        when(fields.canView(LINE, "declarePrice")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.requireLines(false));
    }

    @Test
    void targetCommandUsesSourceVersionsAndVolumesFromEveryBox() {
        var one = line(91L, box("A", "1.000001"), box("B", "0.200001"));
        var body = chargeInput(bill(one), charge());
        assertEquals(Map.of("kind", "进口费用", "feeId", "99", "feeAmount", "13.05", "sourceId", "91"), body.getValues());
        assertEquals(1, body.getSourceVersion());
        assertNull(body.getAllocations());
        var group = chargeInput(bill(one, line(92L, box("A", "2.50"))), charge());
        assertNull(group.getSourceVersion());
        assertFalse(group.getValues().containsKey("sourceId"));
        assertEquals("VOYAGE", group.getValues().get("voyage"));
        assertEquals(charge().extensions(), group.getExtensions());
        assertEquals(2, group.getAllocations().size());
        assertEquals(91L, group.getAllocations().getFirst().sourceId());
        assertEquals(new BigDecimal("1.200002"), group.getAllocations().getFirst().volume());
        assertEquals(new BigDecimal("2.50"), group.getAllocations().getLast().volume());
        assertThrows(BusinessException.class, () -> chargeInput(bill(one, line(92L)), charge()));
        assertThrows(BusinessException.class, () -> chargeInput(bill(one, one), charge()));
        assertThrows(BusinessException.class, () -> chargeInput(bill(one, line(92L, box("A", "999999999999"),
                box("B", "1"))), charge()));
    }

    @Test
    void repeatedContainerAndImpossibleNetWeightAreRefusedAndDecimalsRemainExact() throws Exception {
        assertThrows(BusinessException.class, () -> line(91L, box("ABC", "1"), box(" abc ", "2")));
        var invalid = new ImportBillUpdateDTO.Packing("C", null, 1, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.TEN);
        assertThrows(BusinessException.class, () -> line(91L, invalid));
        var line = line(91L, box("C", "1.000001"));
        var field = ImportBillEntity.class.getField("lines");
        var handler = new JacksonTypeHandler(field.getType(), field);
        var json = handler.toJson(List.of(line));
        assertTrue(json.contains("\"2.5000000001\""));
        assertEquals(List.of(line), handler.parse(json));
        var current = source(91L);
        current.version = 3;
        assertTrue(matches(line, current));
        current.quantity = new BigDecimal("2.5000000002");
        assertFalse(matches(line, current));
        current = source(91L);
        current.version = 0;
        assertFalse(matches(line, current));
    }

    @Test
    void claimMustCoverAllBatchesBeforeOrAfterReplacement() {
        var old = bill(line(91L), line(92L));
        var d = bill(line(93L));
        d.status = "草稿";
        when(dao.release(19L)).thenReturn(1, 2, 2, 2);
        when(dao.reserve(19L, List.of(93L))).thenReturn(0).thenThrow(new DuplicateKeyException("collision"));
        assertThrows(BusinessException.class, () -> service.syncClaims(d, old));
        verify(dao, never()).reserve(anyLong(), anyList());
        assertThrows(BusinessException.class, () -> service.syncClaims(d, old));
        assertThrows(BusinessException.class, () -> service.syncClaims(d, old));
        d.status = "已作废";
        service.syncClaims(d, old);
        verify(dao, times(2)).reserve(19L, List.of(93L));
    }

    @Test
    void staleVersionsHiddenBatchAndAnyRemainingFeeBlockReverseAndRepeatTransfers() {
        var d = bill(line(92L, box("A", "1.5")), line(91L, box("B", "1")));
        when(dao.selectOne(any())).thenReturn(d);
        var review = new ImportBillUpdateDTO.Review(19L, 3);
        assertThrows(BusinessException.class, () -> service.review(new ImportBillUpdateDTO.Review(19L, 2), "unapprove"));
        assertThrows(BusinessException.class, () -> service.review(review, "void"));
        verifyNoInteractions(supply);
        when(supply.selectList(any())).thenReturn(List.of(source(92L), source(91L)));
        when(lots.postedInboundIds(anyList(), eq(true))).thenReturn(Set.of(92L), Set.of(92L, 91L));
        assertThrows(BusinessException.class, () -> service.review(review, "unapprove"));
        verify(dao, never()).claims(anyLong());
        when(dao.claims(19L)).thenReturn(List.of(91L), List.of(91L, 92L));
        assertThrows(BusinessException.class, () -> service.review(review, "unapprove"));
        verify(dao, never()).activeFee(anyLong());
        when(dao.activeFee(19L)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.review(review, "unapprove"));
        assertThrows(BusinessException.class, () -> service.charge(charge()));
        verify(dao, times(2)).activeFee(19L);
        verifyNoInteractions(target);
        verify(dao, never()).release(anyLong());
        assertEquals("已审核", d.status);
    }

    @Test
    void upstreamReversalIsBlockedByImportClaimEvenWithoutAnyDirectFee() {
        var bridge = mock(TradeFeeDao.class, CALLS_REAL_METHODS);
        doReturn(true).when(bridge).hasImportClaim(92L);
        assertTrue(bridge.occupied("进口费用", 92L));
        verify(bridge).hasImportClaim(92L);
        verify(bridge, never()).hasInvoiceClaim(anyLong());
    }
}
