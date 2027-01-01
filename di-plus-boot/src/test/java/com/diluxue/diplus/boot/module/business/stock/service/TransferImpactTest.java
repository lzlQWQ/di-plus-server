package com.diluxue.diplus.boot.module.business.stock.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.notice.service.NoticeService;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 用模拟原单验证冲销确认的授权、版本与来源隔离。实际库存引擎和审计不应被调用。
 *
 * @author DiPlus
 * @since 2027/01/01
 */
class TransferImpactTest {
    private final StockDocumentDao documents = mock(StockDocumentDao.class);
    private final StockLineDao lines = mock(StockLineDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final StockReferences refs = mock(StockReferences.class);
    private final StockEngine engine = mock(StockEngine.class);
    private final StockAudit audit = mock(StockAudit.class);
    private final StockDocument doc = new StockDocument();
    private final StockLine row = new StockLine();
    private StockService service;

    /** 用两个独立仓、一行物料和超出前端安全整数的单据主键构造可见调拨。 */
    @BeforeEach
    void initialize() {
        var mapper = new MapperBuilderAssistant(new MybatisConfiguration(), "reverse-impact");
        TableInfoHelper.initTableInfo(mapper, StockDocument.class);
        TableInfoHelper.initTableInfo(mapper, StockLine.class);
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of()));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(refs.visible(any(), anyString())).thenReturn(true);
        when(refs.canSeeWarehouse(anyLong())).thenReturn(true);
        when(refs.canSeeLot(StockKind.transfer, 21L)).thenReturn(true);
        doc.id = 9007199254740993L;
        doc.version = 0;
        doc.kind = "transfer";
        doc.status = "POSTED";
        doc.warehouseId = 31L;
        doc.targetWarehouseId = 32L;
        row.id = 22L;
        row.documentId = doc.id;
        row.lotId = 21L;
        row.quantity = BigDecimal.TEN;
        row.materialId = 23L;
        when(lines.selectList(any())).thenReturn(List.of(row));
        when(documents.selectOne(any())).thenReturn(doc);
        service = new StockService(documents, lines, fields, null, new DataScopeOperations(resolver), resolver,
                null, refs, engine, audit, null, null);
    }

    /** 检查预览不会借用写权限加锁或落账，清除本次请求身份。 */
    @AfterEach
    void release() {
        RequestUtil.remove();
        verify(documents, never()).lock(anyLong());
        verifyNoInteractions(engine, audit);
    }

    /** 普通调拨和同仓改批冲销均保留预占，不能按仓库主键猜测预留来源。 */
    @Test
    void retainsClaimForIndependentTransfer() {
        var expected = new StockVO.ReverseImpact("9007199254740993", 0, "APPROVED", 1, "VOID_TO_RELEASE");
        assertEquals(expected, service.queryTransferImpact(doc.id, 0));
        doc.targetWarehouseId = doc.warehouseId;
        assertEquals(expected, service.queryTransferImpact(doc.id, 0));
        assertEquals("POSTED", doc.status);
        assertEquals("APPROVED", StockService.next(StockKind.transfer, doc.status, "reverse"));
    }

    /** 版本、单据范围、仓库操作范围及批次撤权均不可推断下游存在性。 */
    @Test
    void rejectsChangedVersionOrRange() {
        var expected = assertThrows(BusinessException.class, () -> service.queryTransferImpact(doc.id, 1)).getMessage();
        doc.status = "APPROVED";
        assertEquals(expected, denied());
        doc.status = "POSTED";
        when(refs.canSeeLot(StockKind.transfer, 21L)).thenReturn(false);
        assertEquals(expected, denied());
        when(refs.canSeeLot(StockKind.transfer, 21L)).thenReturn(true);
        when(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.WAREHOUSES, 1L, List.of(), null, List.of(31L)));
        assertEquals(expected, denied());
        when(documents.selectOne(any())).thenReturn(null);
        assertEquals(expected, denied());
    }

    /** 空明细和撤销任何组成字段都会拒绝，不能使用缓存的原单摘要。 */
    @Test
    void protectsEveryRequiredField() {
        for (var key : List.of("status", "warehouseId", "targetWarehouseId", "lines", "lotId", "quantity")) {
            when(fields.canView(StockKind.transfer.resource, key)).thenReturn(false);
            denied();
            when(fields.canView(StockKind.transfer.resource, key)).thenReturn(true);
        }
        when(lines.selectList(any())).thenReturn(List.of());
        denied();
    }

    /** 预留冲销先核原需求，再返回直接作废的提示，不调用实际反拨。 */
    @Test
    @SuppressWarnings("unchecked")
    void previewsReservationWithoutExecution() {
        ObjectProvider<SupplyService> provider = mock(ObjectProvider.class);
        var supply = mock(SupplyService.class);
        when(provider.getObject()).thenReturn(supply);
        ReflectionTestUtils.setField(service, "reservations", provider);
        doc.reservationHoldId = 81L;
        denied();
        doc.targetWarehouseId = doc.warehouseId;
        var impact = service.queryTransferImpact(doc.id, doc.version);
        assertEquals("VOID", impact.statusAfter());
        assertEquals("DEMAND_RESTORED", impact.followUp());
        verify(supply).requireReservationPreview(81L, 31L, 21L, BigDecimal.TEN);
        verifyNoMoreInteractions(supply);
    }

    /** 通知必须按来源校验，配货和通知不得混用，不得向调用人转发受限来源提示。 */
    @Test
    @SuppressWarnings("unchecked")
    void checksNoticeAndAllocationOrigin() {
        ObjectProvider<NoticeService> provider = mock(ObjectProvider.class);
        var notices = mock(NoticeService.class);
        when(provider.getObject()).thenReturn(notices);
        ReflectionTestUtils.setField(service, "notices", provider);
        doc.noticeAllotId = 71L;
        assertEquals("VOID_BEFORE_REALLOT", service.queryTransferImpact(doc.id, 0).followUp());
        doThrow(new BusinessException(UserErrorCode.NO_PERMISSION, "受限来源原文"))
                .when(notices).requireAllotPreview(71L, 31L, 32L);
        var expected = denied();
        assertFalse(expected.contains("受限来源原文"));
        doc.allocationOriginId = 72L;
        assertEquals(expected, denied());
        doc.noticeAllotId = null;
        assertEquals("VOID_BEFORE_REOPEN", StockService.transferImpact(doc, 1).followUp());
        // 即使有配货查询按钮也不能用不匹配的原单。
        assertEquals(expected, denied());
    }

    /** 应用有预览入口却未授调拨详情或仓库源路径时，不读取单据。 */
    @Test
    void requiresOpenPaths() {
        RequestUtil.setOpenAccount(1L);
        for (var blocked : List.of("GET /openapi/stock/transfer/{id}", "GET /openapi/basic/warehouse/tree")) {
            RequestUtil.setOpenRouteVerifier(key -> {
                if (key.equals(blocked)) throw new BusinessException(UserErrorCode.NO_PERMISSION);
            });
            denied();
        }
        verifyNoInteractions(lines);
        verify(documents, never()).selectOne(any());
    }

    /** 拒绝结果统一使用无来源信息的错误。 */
    private String denied() {
        return assertThrows(BusinessException.class, () -> service.queryTransferImpact(doc.id, doc.version)).getMessage();
    }
}
