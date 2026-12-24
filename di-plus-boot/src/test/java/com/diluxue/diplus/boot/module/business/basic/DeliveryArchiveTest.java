package com.diluxue.diplus.boot.module.business.basic;

import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.dto.BasicTransportAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.PartnerSupplierAddressAddDTO;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 配送资料的权限和历史数据边界。 */
class DeliveryArchiveTest {
    @Test
    void createAndUpdateHaveIndependentGrants() {
        var access = MvcConfig.fieldAccess();
        assertTrue(access.definition("basicTransportCreate", "name").editable());
        assertTrue(access.definition("basicTransport", "name").editable());
        assertFalse(access.definition("basicTransport", "createTime").editable());
        assertTrue(access.definition("basicDeliveryAddressCreate", "name").editable());
        assertTrue(access.definition("basicDeliveryAddress", "name").editable());
        assertFalse(access.definition("basicDeliveryAddress", "createTime").editable());
        assertTrue(access.definition("basicDeliveryCategoryCreate", "name").editable());
        assertTrue(access.definition("basicDeliveryCategory", "name").editable());
        assertFalse(access.definition("basicDeliveryCategory", "createTime").editable());
        assertTrue(access.definition("basicDeliveryCompanyCreate", "name").editable());
        assertTrue(access.definition("basicDeliveryCompany", "name").editable());
        assertFalse(access.definition("basicDeliveryCompany", "createTime").editable());
        assertTrue(access.definition("partnerSupplierAddressCreate", "supplierId").editable());
        assertTrue(access.definition("partnerSupplierAddress", "supplierId").editable());
        assertFalse(access.definition("partnerSupplierAddress", "createTime").editable());
        assertNull(access.definition("partnerSupplierAddressCreate", "disabledFlag"));
        assertNull(access.definition("partnerSupplierAddress", "id"));
    }

    @Test
    void transportAcceptsSameDayAndRejectsNegativeDays() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var row = new BasicTransportAddDTO();
            row.setName("当日达");
            row.setArrivalDays(0);
            assertTrue(factory.getValidator().validate(row).isEmpty());
            row.setArrivalDays(-1);
            assertFalse(factory.getValidator().validate(row).isEmpty());
        }
    }

    @Test
    void supplierIsRequiredButHistoricalAddressCanBeIncomplete() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var row = new PartnerSupplierAddressAddDTO();
            row.setName("大货点");
            assertFalse(factory.getValidator().validate(row).isEmpty());
            row.setSupplierId(10L);
            row.setExchangeRate(new BigDecimal("0.0000000001"));
            row.setTaxRate(BigDecimal.ZERO);
            assertTrue(factory.getValidator().validate(row).isEmpty());
            row.setTaxRate(new BigDecimal("100.000001"));
            assertFalse(factory.getValidator().validate(row).isEmpty());
        }
    }
}
