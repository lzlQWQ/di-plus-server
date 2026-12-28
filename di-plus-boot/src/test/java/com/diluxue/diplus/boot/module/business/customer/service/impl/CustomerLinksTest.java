package com.diluxue.diplus.boot.module.business.customer.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerAddressDao;
import com.diluxue.diplus.boot.module.business.customer.domain.bo.CustomerPreparedBO;
import com.diluxue.diplus.boot.module.business.customer.domain.dto.CustomerAddressUpdateDTO;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerAddressEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CustomerLinksTest {
    private final CustomerAddressDao dao = mock(CustomerAddressDao.class);
    private final FieldAccess access = mock(FieldAccess.class);
    private final PageDesignService pages = mock(PageDesignService.class);
    private final CustomerLinks service = new CustomerLinks(dao, access, pages);

    @BeforeEach
    void setUp() {
        when(access.canView(anyString(), anyString())).thenReturn(true);
        when(access.canEdit(anyString(), anyString())).thenReturn(true);
    }

    private CustomerAddressUpdateDTO address(String text, Boolean preferred) {
        var row = new CustomerAddressUpdateDTO();
        row.setShippingAddress(text);
        row.setPreferred(preferred);
        return row;
    }

    @Test
    void rejectsRepeatedBlankAndMultipleDefaultsBeforeWriting() {
        var first = address("一区", true);
        assertThrows(BusinessException.class, () -> service.save(1L, List.of(first, address(" 一区 ", false)), true));
        assertThrows(BusinessException.class, () -> service.save(1L, List.of(first, address("二区", true)), true));
        assertThrows(BusinessException.class, () -> service.save(1L, List.of(address("  ", false)), true));
        verifyNoInteractions(dao, pages);
    }

    @Test
    void rejectsForgedIdAndMissingCreatePermission() {
        var row = address("东门", true);
        row.setId(42L);
        assertThrows(BusinessException.class, () -> service.save(1L, List.of(row), false));
        row.setId(null);
        when(access.canEdit("customerCreate", "shippingPreferred")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.save(1L, List.of(row), true));
        verifyNoInteractions(pages);
    }

    @Test
    void preservesHiddenDefaultAndBlocksItsRemoval() {
        var old = existing();
        when(access.canView("customer", "shippingPreferred")).thenReturn(false);
        when(dao.updateById(any(CustomerAddressEntity.class))).thenReturn(1);
        var patch = address("新地址", null);
        patch.setId(old.getId());
        assertTrue(service.save(1L, List.of(patch), false));
        var entity = ArgumentCaptor.forClass(CustomerAddressEntity.class);
        verify(dao).updateById(entity.capture());
        assertEquals("新地址", entity.getValue().getAddress());
        assertTrue(entity.getValue().getPreferred());
        assertThrows(BusinessException.class, () -> service.save(1L, List.of(), false));
    }

    @Test
    void importPreservesMatchedDefaultAndProtectsDynamicCells() {
        var old = existing();
        var row = new CustomerPreparedBO();
        row.setShippingAddress(List.of(old.getAddress()));
        assertFalse(service.importRows(1L, row, false));
        when(dao.hasDynamicData(1L)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.importRows(1L, row, false));
    }

    @Test
    void retainsDisabledHistoricalCategoriesButRejectsNewInvalidChoice() {
        var historical = List.of("旧分类");
        assertEquals(historical, service.categories(historical, historical, false));
        assertThrows(BusinessException.class, () -> service.categories(historical, null, true));
        assertThrows(BusinessException.class, () -> service.categories(List.of("A","A"), null, true));
        when(dao.lockCategories("product_series", List.of("A"))).thenReturn(List.of("A"));
        assertEquals(List.of("A"), service.categories(List.of("A"), null, true));
    }

    private CustomerAddressEntity existing() {
        var old = new CustomerAddressEntity();
        old.setId(11L);
        old.setCustomerId(1L);
        old.setSortOrder(1);
        old.setVersion(0);
        old.setAddress("旧地址");
        old.setPreferred(true);
        when(dao.selectList(any())).thenReturn(List.of(old));
        return old;
    }
}
