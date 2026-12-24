package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import java.math.BigDecimal;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SupplyServiceTest {
    @Test
    void everyDocumentHasARegisteredNumberAndResolvableSources() {
        for (var k: SupplyKind.values()) {
            assertNotNull(BizOrderTypeEnum.valueOf("SUPPLY_"+k.name().toUpperCase(Locale.ROOT)));
            for (var source:k.sources) assertNotEquals(k,SupplyKind.valueOf(source));
            assertTrue(k.inputs.containsAll(k.required));
            assertFalse(k.inputs.contains("status"));
            assertFalse(k.inputs.contains("number"));
            assertEquals("APPROVED",SupplyService.next(k,"DRAFT","approve"));
            assertThrows(BusinessException.class,()->SupplyService.next(k,"DRAFT","post"));
            if (k.posting) {
                assertEquals("POSTED",SupplyService.next(k,"APPROVED","post"));
                assertEquals("REVERSED",SupplyService.next(k,"POSTED","reverse"));
                assertThrows(BusinessException.class,()->SupplyService.next(k,"POSTED","post"));
            } else assertThrows(BusinessException.class,()->SupplyService.next(k,"APPROVED","post"));
        }
    }
    @Test
    void payableUsesDecimalWithoutRoundingQuantity() {
        assertEquals("0.0000003300",SupplyService.money(new BigDecimal("0.00000011"),new BigDecimal("3")).toPlainString());
        assertThrows(BusinessException.class,()->SupplyService.money(BigDecimal.ONE,BigDecimal.ZERO));
    }
}
