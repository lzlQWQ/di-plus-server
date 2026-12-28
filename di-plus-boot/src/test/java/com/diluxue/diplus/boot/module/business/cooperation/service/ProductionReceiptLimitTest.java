package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/** 自制和外协共用生产行上限，入库重算和退货冲销的排除条件不同。 */
class ProductionReceiptLimitTest {
    private final SupplyDao dao = mock(SupplyDao.class);
    private final CooperationDocument head = new CooperationDocument();

    private SupplyRecord source(Long id, int limit) {
        var source = new SupplyRecord();
        source.sourceId = id;
        source.productionId = 25L;
        source.orderId = 12L;
        source.quantity = BigDecimal.valueOf(limit);
        return source;
    }

    private CooperationLine row(long source, int quantity) {
        var row = new CooperationLine();
        row.sourceLineId = source;
        row.quantity = BigDecimal.valueOf(quantity);
        return row;
    }

    @Test
    void splitReceiptsCannotConsumeTheSameCapacityTwice() {
        head.id = 100L;
        head.sourceId = 3L;
        when(dao.receiptSources(3L, false)).thenReturn(List.of(source(1L, 10), source(2L, 10)));
        when(dao.lockOrder(12L)).thenReturn(12L);
        when(dao.finishedUsedBatch(Set.of(25L), null, 100L)).thenReturn(List.of(source(null, 6)));
        ProductionReceiptLimit.verify(dao, CooperationKind.processin, head, List.of(row(1, 2), row(2, 2)), "update");
        assertThrows(BusinessException.class, () -> ProductionReceiptLimit.verify(
                dao, CooperationKind.processin, head, List.of(row(1, 2), row(2, 3)), "post"));
    }

    @Test
    void reversingAReturnChecksTheNetAfterOtherReceipts() {
        head.id = 101L;
        head.sourceId = 100L;
        when(dao.receiptSources(100L, true)).thenReturn(List.of(source(8L, 10)));
        when(dao.lockOrder(12L)).thenReturn(12L);
        when(dao.finishedUsedBatch(Set.of(25L), null, null)).thenReturn(List.of(source(null, 9)));
        assertThrows(BusinessException.class, () -> ProductionReceiptLimit.verify(
                dao, CooperationKind.processreturn, head, List.of(row(8, 2)), "reverse"));
        verify(dao).lockOrder(12L);
    }

    @Test
    void independentProcessingStaysIndependentAndBrokenLinksFailClosed() {
        head.sourceId = 3L;
        var source = new SupplyRecord();
        source.sourceId = 1L;
        when(dao.receiptSources(3L, false)).thenReturn(List.of(source));
        ProductionReceiptLimit.verify(dao, CooperationKind.processin, head, List.of(row(1, 2)), "create");
        verify(dao, never()).lockOrder(any());
        source.orderId = 12L;
        assertThrows(BusinessException.class, () -> ProductionReceiptLimit.verify(
                dao, CooperationKind.processin, head, List.of(row(1, 2)), "create"));
    }
}
