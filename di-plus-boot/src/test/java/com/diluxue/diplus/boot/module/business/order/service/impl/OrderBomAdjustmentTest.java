package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionAdjustmentDTO.Consumption;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OrderBomAdjustmentTest {
    private final FieldAccess fields = mock(FieldAccess.class);
    private final ProductionSnapshots service = new ProductionSnapshots(fields, null, null, null, null, null, null, null, null);

    private static ProductionBomEntity item(long id) {
        var row = new ProductionBomEntity();
        row.setId(id);
        row.setQuantity(BigDecimal.ONE);
        row.setPrice(BigDecimal.TEN);
        row.setAccessoryFlag(false);
        return row;
    }

    @Test
    void onlyChangesSubmittedFieldsAndChecksTheirPermissions() {
        var row = item(3);
        var rows = new ArrayList<>(List.of(row, item(4)));
        var untouched = rows.getLast();
        service.applyConsumption(rows, List.of(new Consumption(3L, null, BigDecimal.ZERO)), Set.of("accessory"));
        assertSame(untouched, rows.getLast());
        assertNull(row.getLossRate());
        assertEquals(BigDecimal.ZERO, rows.getFirst().getLossRate());
        assertEquals(BigDecimal.TEN, rows.getFirst().getPrice());
        verify(fields).requireEdit("productionOrderBom", "lossRate");
        verifyNoMoreInteractions(fields);
    }

    @Test
    void refusesWrongOwnerDuplicateUnchangedClosedAndApprovedRows() {
        var patch = new Consumption(3L, BigDecimal.TEN, null);
        var rows = new ArrayList<>(List.of(item(3)));
        for (var invalid : List.of(new Consumption(4L, BigDecimal.TEN, null), new Consumption(3L, null, null),
                new Consumption(3L, new BigDecimal("1.00000"), null))) {
            assertThrows(BusinessException.class, () -> service.applyConsumption(rows, List.of(invalid), Set.of()));
        }
        assertThrows(BusinessException.class, () -> service.applyConsumption(rows, List.of(patch), Set.of("fabric")));
        assertThrows(BusinessException.class, () -> service.applyConsumption(rows, List.of(patch, patch), Set.of()));
        rows.getFirst().setClosedByPurchaseId(1L);
        assertThrows(BusinessException.class, () -> service.applyConsumption(rows, List.of(patch), Set.of()));
    }
}
