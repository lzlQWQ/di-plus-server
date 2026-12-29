package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionBomUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.ProductionReleaseDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.OrderActionDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderUpdateDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionRatioPlanEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductionReviewTest {
    @Test
    void batchValidatesAndSortsBeforeRelease() {
        var first = new ProductionReleaseDTO();
        first.setId(7L);
        first.setVersion(2);
        assertEquals(List.of(first), ProductionReview.releaseList(first));
        var second = new OrderActionDTO();
        second.setId(4L);
        first.setOthers(List.of(second));
        assertThrows(BusinessException.class, () -> ProductionReview.releaseList(first));
        second.setVersion(0);
        assertEquals(List.of(second, first), ProductionReview.releaseList(first));
        second.setId(7L);
        assertThrows(BusinessException.class, () -> ProductionReview.releaseList(first));
    }

    @Test
    void oldOrdersNeedNoNewApprovalAndSubmittedDraftIsFrozen() {
        var row = new TradeOrderEntity();
        row.setStatus("DRAFT");
        var settings = mock(AutomationService.class);
        ProductionReview.transition(row, "approve", settings, null);
        when(settings.get(ProductionReviewPolicies.SUBMIT)).thenReturn(true);
        assertThrows(BusinessException.class, () -> ProductionReview.transition(row, "approve", settings, null));
        row.setProductionReviews(Set.of("submitted"));
        ProductionReview.transition(row, "approve", settings, null);
        assertThrows(BusinessException.class, () -> ProductionReview.editable(row, new TradeOrderUpdateDTO()));
        assertThrows(BusinessException.class, () -> ProductionReview.lineChange(row));
        ProductionReview.transition(row, "reject", settings, null);
        ProductionReview.editable(row, new TradeOrderUpdateDTO());
        assertTrue(ProductionReview.marks(row).isEmpty());
    }

    @Test
    void recallRequiredBeforeRollback() {
        var row = new TradeOrderEntity();
        row.setProductionReviews(Set.of("released", "submitted", "hours"));
        assertThrows(BusinessException.class, () -> ProductionReview.transition(row, "unapprove", null, null));
        row.setProductionReviews(Set.of("submitted", "hours"));
        ProductionReview.transition(row, "unapprove", null, null);
        assertEquals(Set.of("hours"), ProductionReview.marks(row));
        var update = new TradeOrderUpdateDTO();
        update.setMilestones(List.of());
        assertThrows(BusinessException.class, () -> ProductionReview.editable(row, update));
    }

    @Test
    void accessoryApprovalDoesNotFreezeFabricChanges() {
        var old = new TradeOrderEntity();
        var changed = new TradeOrderEntity();
        var fabric = new ProductionBomEntity();
        fabric.setAccessoryFlag(false);
        var accessory = new ProductionBomEntity();
        accessory.setAccessoryFlag(true);
        old.setProductionReviews(Set.of("accessory"));
        old.setProductionBom(List.of(fabric, accessory));
        changed.setProductionBom(List.of(accessory));
        ProductionReview.bomChange(changed, old);
        changed.setProductionBom(List.of(fabric));
        assertThrows(BusinessException.class, () -> ProductionReview.bomChange(changed, old));
    }

    @Test
    void frozenBomRowCannotClearDynamicColumnsButOtherCategoryIsEditable() {
        var old = new TradeOrderEntity();
        var fabric = new ProductionBomEntity();
        fabric.setId(1L);
        fabric.setAccessoryFlag(false);
        var accessory = new ProductionBomEntity();
        accessory.setId(2L);
        accessory.setAccessoryFlag(true);
        old.setProductionReviews(Set.of("accessory"));
        old.setProductionBom(List.of(fabric, accessory));
        var patch = new ProductionBomUpdateDTO();
        patch.setId(2L);
        ProductionReview.bomExtensions(old, List.of(patch));
        patch.setRowExtensions(java.util.Map.of("extra", List.of()));
        assertThrows(BusinessException.class, () -> ProductionReview.bomExtensions(old, List.of(patch)));
        patch.setId(1L);
        ProductionReview.bomExtensions(old, List.of(patch));
    }

    @Test
    void approvesWholePacksAndOnlyAddsLoosePiecesOnce() {
        var plan = new ProductionRatioPlanEntity();
        plan.setItemId(1L);
        plan.setPlanName("普通");
        plan.setSizeName("L");
        plan.setRatio(new BigDecimal("1.5"));
        plan.setBoxCount(2);
        plan.setPackCount(5);
        plan.setLooseQty(3);
        plan.setPlannedQty(18);
        var line = new OrderLineEntity();
        line.setItemId(1L);
        line.setSizeName("L");
        line.setQuantity(new BigDecimal("18"));
        ProductionReview.checkPacking(List.of(plan), List.of(line));
        plan.setPackCount(null);
        ProductionReview.checkPacking(List.of(plan), List.of(line));
        plan.setLooseQty(4);
        assertThrows(BusinessException.class, () -> ProductionReview.checkPacking(List.of(plan), List.of(line)));
        plan.setLooseQty(3);
        assertThrows(BusinessException.class, () -> ProductionReview.checkPacking(List.of(plan), List.of(line, line)));
    }
}
