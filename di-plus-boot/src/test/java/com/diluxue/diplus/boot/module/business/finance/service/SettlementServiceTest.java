package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.SettlementUpdateDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.SettlementVO;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 结算行状态、精度和反向占用。 */
class SettlementServiceTest {
    private static final SettlementUpdateDTO INPUT = new SettlementUpdateDTO(1L, 3, List.of(2L), null, null, null);

    /** 真实范围增强器必须允许来源查询通过，且在数据库无匹配行时仍不允许动作继续。 */
    @Test
    void sourceLocksPreserveSelfScopeForTransferReviewAndConsumption() {
        var metadata = new MapperBuilderAssistant(new MybatisConfiguration(), "settlement");
        TableInfoHelper.initTableInfo(metadata, StockDocument.class);
        TableInfoHelper.initTableInfo(metadata, CooperationDocument.class);
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 15L, List.of()));
        var stock = mock(StockService.class);
        var cooperation = mock(CooperationService.class);
        var stockDocs = mock(StockDocumentDao.class);
        var docs = mock(CooperationDocumentDao.class);
        when(stock.authorized(any(), anyString())).thenReturn(true);
        when(cooperation.authorized(any(), anyString())).thenReturn(true);
        var service = new SettlementService(null, null, stock, null, stockDocs, null, cooperation, null,
                null, docs, null, null, new DataScopeOperations(resolver), null);
        try {
            RequestUtil.setRequestUser(mock(RequestUser.class));
            var permissions = new UserPermission();
            permissions.setPermissionList(List.of("cooperation:settle:query", "cooperation:consume:query"));
            RequestUtil.setPermissionSource(() -> permissions);
            assertThrows(BusinessException.class, () -> service.update(true, "transferSettlement", INPUT));
            assertThrows(BusinessException.class, () -> service.update(false, "reviewSettlement", INPUT));
            assertEquals(Map.of(), ReflectionTestUtils.invokeMethod(service, "consumptions", List.of(4L), 1L, true));
            verify(stockDocs).selectOne(argThat(q -> lockedSelf(q.getSqlSegment())));
            verify(docs).selectOne(argThat(q -> lockedSelf(q.getSqlSegment())));
            verify(docs).selectList(argThat(q -> lockedSelf(q.getSqlSegment())));
            verifyNoInteractionsExceptQueries(stock, cooperation);
        } finally {
            RequestUtil.remove();
        }
    }

    private static boolean lockedSelf(String sql) {
        return sql.contains("create_by") && sql.contains("kind") && sql.endsWith("FOR UPDATE");
    }

    private static void verifyNoInteractionsExceptQueries(StockService stock, CooperationService cooperation) {
        verify(stock, never()).recordSettlement(any(), any());
        verify(cooperation, never()).recordSettlement(any(), any());
    }

    /** 原始金额、上次扣费和上次差额保持独立。 */
    private SettlementVO.Row row(String status) {
        return new SettlementVO.Row(2L, 1, "100.00", status, "CJ", "88.00", "10.00", "-2.00", "0", "核销");
    }

    @Test
    void usesActualConsumptionWithoutLossAtExactIssuePrice() {
        var source = new CooperationLine();
        source.documentId = 9L;
        source.price = new BigDecimal("3.335");
        var item = new CooperationLine();
        item.sourceLineId = 5L;
        item.quantity = new BigDecimal("3");
        item.lossQuantity = new BigDecimal("17");
        var rows = Map.of(item.sourceLineId, source);
        assertEquals(new BigDecimal("10.01"), SettlementService.charge(List.of(item), rows, 9L));
        assertNull(SettlementService.charge(List.of(item), rows, 8L));
        source.price = null;
        assertNull(SettlementService.charge(List.of(item), rows, 9L));
    }

    @Test
    void shippingBlocksClosedAndUnreviewedThenAllowsReview() {
        var closed = SettlementService.transition(true, "closeSettlement", row("OPEN"), INPUT, null);
        assertFalse(SettlementService.available(closed));
        assertThrows(BusinessException.class, () -> SettlementService.transition(true, "transferSettlement", row("CLOSED"), INPUT, null));
        assertThrows(BusinessException.class, () -> SettlementService.transition(true, "reviewSettlement", row("OPEN"), INPUT, null));
        assertTrue(SettlementService.available(SettlementService.transition(true, "reviewSettlement", row("PENDING"), INPUT, null)));
        assertFalse(SettlementService.available(SettlementService.transition(true, "unreviewSettlement", row("REVIEWED"), INPUT, null)));
    }

    @Test
    void adjustmentReopensReviewWithoutChangingBase() {
        var adjust = new SettlementUpdateDTO(1L, 3, List.of(2L), null, null, new BigDecimal("-1.35"));
        var current = SettlementService.transition(false, "adjustSettlement", row("REVIEWED"), adjust, null);
        assertEquals("88.65", current.amount.toPlainString());
        assertFalse(SettlementService.available(current));
        var released = SettlementService.transition(false, "cancelSettlement", row("PENDING"), INPUT, null);
        assertEquals("100.00", released.amount.toPlainString());
        assertEquals(BigDecimal.TEN, SettlementService.effective(released, BigDecimal.TEN));
        assertThrows(BusinessException.class, () -> SettlementService.transition(false, "adjustSettlement", row("PAID"), adjust, null));
    }

    @Test
    void internalPaymentIsExclusiveAndReversible() {
        var paid = SettlementService.transition(false, "paySettlement", row("REVIEWED"), INPUT, null);
        assertEquals(new BigDecimal("88.00"), paid.payment);
        assertFalse(SettlementService.available(paid));
        assertThrows(BusinessException.class, () -> SettlementService.transition(false, "paySettlement", row("PAID"), INPUT, null));
        var reversed = SettlementService.transition(false, "reversePayment", row("PAID"), INPUT, null);
        assertEquals(0, reversed.payment.signum());
        assertTrue(SettlementService.available(reversed));
    }

    @Test
    void rejectsMixedPayloadAndDuplicateCharges() {
        var fee = new SettlementUpdateDTO(1L, 3, List.of(2L), 9L, 4, null);
        var repeated = new SettlementUpdateDTO(1L, 3, List.of(2L, 2L), null, null, null);
        assertThrows(BusinessException.class, () -> SettlementService.validate(false, "generateFee",
                new SettlementUpdateDTO(1L, 3, List.of(2L), 9L, null, null)));
        assertThrows(BusinessException.class, () -> SettlementService.validate(true, "reviewSettlement", fee));
        assertThrows(BusinessException.class, () -> SettlementService.validate(false, "generateFee", INPUT));
        assertThrows(BusinessException.class, () -> SettlementService.validate(true, "paySettlement", INPUT));
        assertThrows(BusinessException.class, () -> SettlementService.validate(true, "transferSettlement", repeated));
        assertThrows(BusinessException.class, () -> SettlementService.transition(false, "generateFee", row("PENDING"), fee, BigDecimal.TEN));
        var original = new SettlementVO.Row(2L, 1, "30.00", "OPEN", null, "30.00", null, null, null, null);
        assertThrows(BusinessException.class, () -> SettlementService.transition(false, "generateFee", original, fee, new BigDecimal("30.01")));
        assertEquals("20.00", SettlementService.transition(false, "generateFee", original, fee, BigDecimal.TEN).amount.toPlainString());
    }
}
