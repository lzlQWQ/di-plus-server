package com.diluxue.diplus.boot.module.business.product.item.service;

import static com.diluxue.diplus.boot.module.business.product.item.service.ProductItemPolicies.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemSequenceDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemCustomerEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSequenceEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechLineEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** 公司策略默认值、条件查重、自动填值及生产后锁定。 */
class ProductItemPolicyServiceTest {
    private final AutomationService automation = mock(AutomationService.class);
    private final ProductItemDao items = mock(ProductItemDao.class);
    private final ProductItemSequenceDao sequences = mock(ProductItemSequenceDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final ProductItemPolicyService policy = new ProductItemPolicyService(automation, items, sequences,
            null, mock(DataScopeResolver.class), fields);

    ProductItemPolicyServiceTest() {
        when(automation.get(any())).thenAnswer(call -> {
            AutomationService.Key<?> key = call.getArgument(0);
            return key.parse(key.defaultValue());
        });
    }

    @Test
    void switchesAreOffAndLimitZeroKeepsExistingEntryRules() {
        var item = new ProductItemEntity();
        item.setName("历史手录");
        item.setDesignNo("D 17");
        policy.validate(null, item);
        policy.checkLoss(true, new BigDecimal("88.88"));
        policy.checkMutable(12L);
        assertFalse(policy.defaultSizes());
        item.setName(null);
        assertThrows(BusinessException.class, () -> policy.validate(null, item));
        verifyNoInteractions(items, sequences);
        var keys = new ProductItemPolicies().keys();
        assertEquals(15, keys.stream().map(AutomationService.Key::code).distinct().count());
        for (var key : keys) {
            if (key.type() == AutomationService.Type.BOOLEAN) assertEquals("false", key.defaultValue());
        }
    }

    @Test
    void customerNumbersAreUniqueInsideSubmissionAndAcrossOtherStyles() {
        when(automation.get(CUSTOMER)).thenReturn(true);
        var a = new ProductItemCustomerEntity();
        var b = new ProductItemCustomerEntity();
        a.setCustomerItemCode("P23");
        b.setCustomerItemCode(" P23 ");
        assertThrows(BusinessException.class, () -> policy.validateCustomers(7L, List.of(a, b)));
        verifyNoInteractions(items);
        b.setCustomerItemCode(null);
        when(items.lockPolicy()).thenReturn(1L);
        when(items.customerConflict(7L, Set.of("P23"))).thenReturn(true);
        assertThrows(BusinessException.class, () -> policy.validateCustomers(7L, List.of(a, b)));
        var ordered = inOrder(items);
        ordered.verify(items).lockPolicy();
        ordered.verify(items).customerConflict(7L, Set.of("P23"));
    }

    @Test
    void productionLockAndLossCeilingsAreIndependent() {
        when(automation.get(FABRIC)).thenReturn(new BigDecimal("3.00000001"));
        when(automation.get(ACCESSORY)).thenReturn(new BigDecimal("7"));
        policy.checkLoss(false, new BigDecimal("3.00000001"));
        assertThrows(BusinessException.class, () -> policy.checkLoss(false, new BigDecimal("3.00000002")));
        policy.checkLoss(true, new BigDecimal("7"));
        assertThrows(BusinessException.class, () -> policy.checkLoss(true, new BigDecimal("7.01")));
        when(automation.get(FROZEN)).thenReturn(true);
        when(items.usedInProduction(9L)).thenReturn(true);
        assertThrows(BusinessException.class, () -> policy.checkMutable(9L));
        policy.checkMutable(10L);
    }

    @Test
    void leafAndDesignPoliciesRejectInvalidReferencesAndNormalizeWhitespaceForComparison() {
        when(automation.get(LEAF)).thenReturn(true);
        var item = new ProductItemEntity();
        item.setName("上衣");
        assertThrows(BusinessException.class, () -> policy.validate(null, item));
        item.setCategoryId(100L);
        when(items.lockCategory(eq(100L), any())).thenReturn(100L);
        when(items.hasChildCategory(100L)).thenReturn(true, false);
        assertThrows(BusinessException.class, () -> policy.validate(null, item));
        when(automation.get(DESIGN)).thenReturn(true);
        when(items.lockPolicy()).thenReturn(1L);
        item.setDesignNo("SK 8");
        when(items.designConflict(null, "SK8")).thenReturn(true);
        assertThrows(BusinessException.class, () -> policy.validate(null, item));
        verify(items).designConflict(null, "SK8");
    }

    @Test
    void namesRespectUnicodePaddingAndNeverTruncateSerialOverflow() {
        assertEquals("0衫", ProductItemPolicyService.fit("衫", 2, true));
        assertEquals("夹克", ProductItemPolicyService.fit("印花夹克", 2, true));
        assertEquals("衫", ProductItemPolicyService.fit("衫", 0, true));
        assertEquals("1000", ProductItemPolicyService.fit("1000", 3, false));
    }

    @Test
    void automaticNameSkipsManualCollisionAndDoesNotRenameOnEdit() {
        when(automation.get(NAME)).thenReturn(true);
        when(items.lockPolicy()).thenReturn(1L);
        when(items.exists(any())).thenReturn(true, false);
        when(sequences.insert(any(ProductItemSequenceEntity.class))).thenReturn(1);
        var item = new ProductItemEntity();
        policy.validate(null, item);
        assertEquals("0002", item.getName());
        verify(fields).requireEdit("productItem", "name");
        var serial = ArgumentCaptor.forClass(ProductItemSequenceEntity.class);
        verify(sequences).insert(serial.capture());
        assertEquals(2L, serial.getValue().getLastNumber());
        var edited = new ProductItemEntity();
        assertThrows(BusinessException.class, () -> policy.validate(item, edited));
        verify(sequences, times(1)).insert(any(ProductItemSequenceEntity.class));
    }

    @Test
    void defaultSizesRespectExplicitSelectionAndKeepPriorLinesById() {
        var old = new ProductItemTechLineEntity();
        old.setId(8L);
        old.setQuantity(BigDecimal.TEN);
        var all = new ProductItemMaterialEntity();
        all.setId(21L);
        all.setQuantity(new BigDecimal("1.00000001"));
        var limited = new ProductItemMaterialEntity();
        limited.setId(22L);
        limited.setQuantity(BigDecimal.ONE);
        limited.setStyleSize("M");
        limited.setStyleColor("红");
        var rows = ProductItemTechService.buildDefaultRows(List.of(old), List.of(all, limited), List.of("S", "M"));
        assertEquals(4, rows.size());
        assertEquals(8L, rows.getFirst().getId());
        assertNull(rows.getFirst().getQuantity());
        assertEquals("S", rows.get(1).getStyleSize());
        assertEquals("M", rows.get(2).getStyleSize());
        assertEquals(new BigDecimal("1.00000001"), rows.get(2).getQuantity());
        assertEquals("红", rows.getLast().getStyleColor());
        assertEquals("M", rows.getLast().getStyleSize());
        assertEquals(22L, rows.getLast().getMaterialLineId());
        assertEquals(0, ProductItemTechService.buildDefaultRows(List.of(), List.of(limited), List.of("S")).size());
        assertThrows(BusinessException.class, () -> ProductItemTechService.buildDefaultRows(
                Collections.nCopies(200, old), List.of(all), List.of("S")));
    }
}
