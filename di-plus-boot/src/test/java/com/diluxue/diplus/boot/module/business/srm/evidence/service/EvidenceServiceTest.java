package com.diluxue.diplus.boot.module.business.srm.evidence.service;

import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceLedgerQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceLedgerVO;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceLedgerService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseProgressVO;
import com.diluxue.diplus.boot.module.business.progress.domain.vo.PurchaseTraceVO;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.vo.SrmDirectoryVO;
import com.diluxue.diplus.boot.module.business.srm.directory.service.SrmDirectoryService;
import com.diluxue.diplus.boot.module.business.srm.evidence.domain.dto.query.EvidenceQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.evidence.domain.vo.EvidenceRowVO;
import com.diluxue.diplus.boot.module.business.srm.evidence.domain.vo.EvidenceVO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.vo.RelationVO;
import com.diluxue.diplus.boot.module.business.srm.relation.service.RelationService;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.diluxue.diplus.boot.module.business.order.service.OrderKind.FABRIC_PURCHASE;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 评分证据的来源判定、无样本、跨单位与权限回归，不依赖数据库。
 * @author DiPlus
 * @since 2026/12/29
 */
class EvidenceServiceTest {
    /** 固定承诺日，避免运行日期改变结果。 */
    private static final LocalDate DUE = LocalDate.of(2026, 12, 10);

    /** 结束测试 -> 清理开放应用及字段权限。 */
    @AfterEach
    void clear() {
        // 不影响同一测试线程内的后续请求。
        RequestUtil.remove();
    }

    /** 注册证据字段 -> 验证全部只读，缺权默认不可见，单号授权与金额详情互不继承。 */
    @Test
    void fieldsAreReadOnlyAndIsolated() {
        // 明细和总览共享一个资源。
        var access = new FieldAccess(EvidenceVO.class, EvidenceRowVO.class);
        assertEquals(10, access.catalog().size());
        assertTrue(access.catalog().stream().noneMatch(FieldAccess.Definition::editable));
        assertFalse(access.canView("srmEvidence", "sourceNo"));
        // 只给单号的读取权。
        var grants = new UserPermission();
        grants.setFieldPermissions(List.of(new UserPermission.FieldGrant("srmEvidence", "sourceNo", true, false)));
        RequestUtil.setPermissionSource(() -> grants);
        assertTrue(access.canView("srmEvidence", "sourceNo"));
        assertFalse(access.canView("srmEvidence", "detail"));
        assertFalse(access.canView("srmEvidence", "summary"));
    }

    /** 非法区间、无权及开放应用失去原单授权 -> 均在访问组合之前拒绝。 */
    @Test
    void invalidDateOrMissingSourcePermissionStopsBeforeLookup() {
        // 只有组合与权限模拟对象可以被调用，其余业务来源不具备查询条件。
        var fields = mock(FieldAccess.class);
        var relations = mock(RelationService.class);
        var service = new EvidenceService(fields, relations, null, null, null, null, null, null, null, null, null, null, null, null);
        var input = new EvidenceQueryDTO();
        input.setRelationId(7L);
        input.setDateStart(DUE);
        input.setDateEnd(DUE.plusDays(366));
        assertThrows(BusinessException.class, () -> service.queryList(input));
        input.setDateEnd(DUE.minusDays(1));
        assertThrows(BusinessException.class, () -> service.queryList(input));
        input.setDateEnd(DUE.plusDays(365));
        assertThrows(BusinessException.class, () -> service.queryList(input));
        // 管理员也不能绕过应用独立授权。
        var actor = mock(RequestUser.class);
        when(actor.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(actor);
        RequestUtil.setOpenAccount(5L);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var calls = new ArrayList<String>();
        RequestUtil.setOpenRouteVerifier(key -> {
            calls.add(key);
            if (key.contains("/relation/")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
        });
        assertThrows(BusinessException.class, () -> service.queryList(input));
        assertEquals(List.of("GET /openapi/srm/score/page", "GET /openapi/srm/relation/{id}"), calls);
        verifyNoInteractions(relations);
    }

    /** 同一组合连续读取 -> 只看已授权的工厂流水，撤销明细或账簿权时不得从摘要看出原值。 */
    @Test
    @SuppressWarnings("unchecked")
    void factoryAndPermissionChangesDoNotLeakSourceCounts() {
        // 组合、目录和原档案均来自服务读取，无法通过查询参数改成供应商。
        var relations = mock(RelationService.class);
        var directory = mock(SrmDirectoryService.class);
        var partners = mock(PartnerArchiveService.class);
        var ledger = mock(FinanceLedgerService.class);
        var fields = mock(FieldAccess.class);
        var relation = new RelationVO();
        relation.setArchiveId(12L);
        relation.setCategoryId(15L);
        when(relations.queryDetail(3L)).thenReturn(relation);
        var category = new SrmDirectoryVO();
        category.setMainName("加工厂");
        when(directory.queryDetail(15L)).thenReturn(category);
        var archive = new PartnerArchiveEntity();
        archive.setArchiveType(PartnerArchiveEnum.FACTORY_VALUE);
        LambdaQueryChainWrapper<PartnerArchiveEntity> chain = mock(LambdaQueryChainWrapper.class, RETURNS_SELF);
        when(partners.lambdaQuery()).thenReturn(chain);
        doReturn(chain).when(chain).eq(any(), any());
        when(chain.one()).thenReturn(archive);
        when(partners.canReference(PartnerArchiveEnum.FACTORY)).thenReturn(true);
        // 只开放往来和证据入口，采购、打样和外协服务不应收到调用。
        var permission = new UserPermission();
        permission.setPermissionList(List.of("srm:evidence:query", "srm:score:query", "srm:relation:query",
                "srm:directory:query", "finance:ledger:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permission);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("financeLedger", "settledAmount")).thenReturn(false);
        // 已过账与冲销不能合并，原币与符号均须保留。
        var movement = new FinanceLedgerVO();
        movement.setId("123");
        movement.setDocumentId(6L);
        movement.setNumber("P-EXAMPLE");
        movement.setEntryTime(DUE.atStartOfDay());
        movement.setKind("payout");
        movement.setNet(new BigDecimal("-2.5"));
        movement.setCurrencyCode("CNY");
        movement.setEventType("REVERSED");
        var page = new PageResult<FinanceLedgerVO>();
        page.setList(List.of(movement));
        page.setTotal(1L);
        when(ledger.queryPage(any())).thenAnswer(invocation -> {
            // 校验实际往来查询按主体、类型和区间取交集。
            FinanceLedgerQueryDTO query = invocation.getArgument(0);
            assertEquals(FinanceLedgerQueryDTO.View.DETAIL, query.getView());
            assertEquals(FinanceKind.Partner.FACTORY, query.getPartnerType());
            assertEquals(12L, query.getPartnerId());
            assertEquals(DUE, query.getStartDate());
            assertEquals(DUE, query.getEndDate());
            return page;
        });
        // 对同一入口多次查证，切换权限不得命中先前的摘要。
        var service = new EvidenceService(fields, relations, directory, partners, null, null, null, null, null,
                null, ledger, null, null, null);
        var input = new EvidenceQueryDTO();
        input.setRelationId(3L);
        input.setDateStart(DUE);
        input.setDateEnd(DUE);
        var result = service.queryList(input);
        assertEquals(7, result.size());
        assertNull(result.getFirst().getSampleCount());
        assertTrue(result.getLast().getRows().getFirst().getDetail().contains("-2.5 CNY"));
        assertEquals(6L, result.getLast().getRows().getFirst().getSourceId());
        // 撤销账簿金额权限，拒绝整组及其派生指标。
        when(fields.canView("financeLedger", "net")).thenReturn(false);
        var restricted = service.queryList(input).getLast();
        assertNull(restricted.getSampleCount());
        assertTrue(restricted.getRows().isEmpty());
        // 撤销证据明细权，禁止从无样本提示和样本数反查流水。
        when(fields.canView("srmEvidence", "rows")).thenReturn(false);
        var hidden = service.queryList(input).getLast();
        assertNull(hidden.getRows());
        assertNull(hidden.getSummary());
        verify(ledger, times(1)).queryPage(any());
    }

    /** 构造隔离的聚合视图 -> 为本次样本创建空列表。 */
    private EvidenceVO group() {
        // 每个用例独立累加。
        var group = new EvidenceVO();
        group.setRows(new ArrayList<>());
        return group;
    }

    /** 构造固定交期的采购行 -> 指定数量和原单版本。 */
    private PurchaseProgressVO purchase(long id, String unit, String received) {
        // 不跨单位加总。
        var purchase = new PurchaseProgressVO();
        purchase.setId(id);
        purchase.setOrderId(100L);
        purchase.setOrderNo("PO-EXAMPLE");
        purchase.setVersion(3);
        purchase.setUnitName(unit);
        purchase.setDueDate(DUE);
        purchase.setQuantity("10");
        purchase.setReceivedQty(received);
        return purchase;
    }

    /** 创建可见的原单追溯 -> 按类别和数量组成有效记录。 */
    private PurchaseTraceVO trace(long id, SupplyKind kind, String qty, String rejected) {
        // 日期默认含承诺日当天，个别测试再移至次日。
        var trace = new PurchaseTraceVO();
        trace.setId(id);
        trace.setStatus("APPROVED");
        trace.setKind(kind.name());
        trace.setNumber("EX-" + id);
        trace.setBizDate(DUE);
        trace.setQuantity(qty);
        trace.setRejected(rejected);
        return trace;
    }

    /** 分批收货 -> 排除作废和重复行 -> 当日足量计入，次日补交不计入。 */
    @Test
    void deliveryUsesCumulativeAuthorizedReceiptsByDueDate() {
        // 第一张采购行按时足量，另有一笔迟到收货。
        var first = purchase(1, "米", "12");
        var second = purchase(2, "粒", "10");
        var partial = trace(10, SupplyKind.Receipt, "6", null);
        var late = trace(11, SupplyKind.Receipt, "2", null);
        late.setBizDate(DUE.plusDays(1));
        first.setTraces(List.of(partial, partial, trace(12, SupplyKind.Receipt, "4", null), late));
        // 第二张采购行不能靠重复入账、作废、入库或晚到的收货满足承诺。
        var canceled = trace(13, SupplyKind.Receipt, "10", null);
        canceled.setStatus("CANCELLED");
        var timely = trace(14, SupplyKind.Receipt, "8", null);
        second.setTraces(List.of(canceled, timely, timely, trace(15, SupplyKind.Inbound, "9", null), late));
        var group = group();
        EvidenceService.deliveryEvidence(List.of(first, second), FABRIC_PURCHASE, group, DUE.plusDays(2));
        assertEquals(2, group.getSampleCount());
        assertTrue(group.getSummary().contains("1 / 2（50%）"));
        assertEquals(100L, group.getRows().getFirst().getSourceId());
        assertTrue(group.getRows().getLast().getDetail().contains("8 / 10 粒"));
    }

    /** 未到期、收货失权和追溯不完整 -> 不显示零样本或伪造零达标率。 */
    @Test
    void partialReceiptEvidenceIsNotAZero() {
        // 全量进度与可见收货矛盾时，拒绝计算。
        var mismatch = purchase(1, "米", "10");
        mismatch.setTraces(List.of());
        var hidden = purchase(2, "米", null);
        hidden.setTraces(List.of());
        var future = purchase(3, "米", "0");
        future.setDueDate(DUE.plusDays(1));
        future.setTraces(List.of());
        var group = group();
        EvidenceService.deliveryEvidence(List.of(mismatch, hidden, future), FABRIC_PURCHASE, group, DUE);
        assertNull(group.getSampleCount());
        assertNull(group.getSummary());
        assertTrue(group.getRows().isEmpty());
        // 有权明确认定未收，才可以判为零达标。
        future.setDueDate(DUE);
        EvidenceService.deliveryEvidence(List.of(future), FABRIC_PURCHASE, group, DUE);
        assertEquals(1, group.getSampleCount());
        assertTrue(group.getSummary().contains("（0%）"));
    }

    /** 历史和全检同单位按量核算 -> 免检、抽检及未判不进入分母。 */
    @Test
    void qualityCountsOnlyDecidedQuantities() {
        // 免检和抽检的覆盖量不充作全检数量。
        var source = purchase(1, "米", "20");
        var inspections = List.of(trace(1, SupplyKind.Quality, "3", "1"), trace(2, SupplyKind.FabricQuality, "7", "0"),
                trace(3, SupplyKind.FabricQuality, "4", "0"), trace(4, SupplyKind.FabricQuality, "5", "0"),
                trace(5, SupplyKind.Quality, "1", null));
        var group = group();
        EvidenceService.qualityRows(inspections, Map.of(1L, source, 2L, source, 3L, source, 4L, source, 5L, source),
                Map.of(2L, "FULL", 3L, "SAMPLE", 4L, "EXEMPT"), group);
        assertEquals(2, group.getSampleCount());
        assertEquals(5, group.getRows().size());
        assertTrue(group.getSummary().contains("9 / 10（90%）"));
    }

    /** 不同单位仅按已判定检验单比较 -> 拒收量非零的单据不算全批合格。 */
    @Test
    void mixedUnitsUseDecidedBatches() {
        // 不能把米和粒累计为共同数量分母。
        var group = group();
        EvidenceService.qualityRows(List.of(trace(1, SupplyKind.Quality, "100", "1"),
                        trace(2, SupplyKind.AccessoryQuality, "5", "0")),
                Map.of(1L, purchase(1, "米", "100"), 2L, purchase(2, "粒", "5")), Map.of(2L, "FULL"), group);
        assertEquals(2, group.getSampleCount());
        assertTrue(group.getSummary().contains("1 / 2（50%）"));
    }
}
