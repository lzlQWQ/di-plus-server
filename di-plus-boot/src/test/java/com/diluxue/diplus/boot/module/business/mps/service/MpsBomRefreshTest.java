package com.diluxue.diplus.boot.module.business.mps.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsData;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 只允许有变化的草稿替换用料，原技术要求不变。 */
class MpsBomRefreshTest {
    private static MpsData.Material material(String value, Long line) {
        return new MpsData.Material(12L, 44L, false, "M1", "面料", null, "米", "衣身", null, null,
                null, "PO", new BigDecimal(value), BigDecimal.ZERO, List.of(line));
    }

    private static MpsOrder order(String status) {
        var doc = new MpsOrder();
        doc.status = status;
        doc.productionData = new MpsData(List.of(material("1", 2L)), List.of(),
                List.of(new MpsData.Craft("领口", "包边")), List.of(), List.of());
        return doc;
    }

    @Test
    void preservesOtherSnapshotsAndSkipsDecimalScaleChanges() {
        var doc = order("DRAFT");
        var original = doc.productionData;
        assertFalse(MpsService.replaceMaterials(doc, List.of(material("1.00000000", 2L))));
        assertSame(original, doc.productionData);
        assertTrue(MpsService.replaceMaterials(doc, List.of(material("1.00000001", 2L))));
        assertSame(original.crafts(), doc.productionData.crafts());
        assertSame(original.routes(), doc.productionData.routes());
        assertSame(original.packs(), doc.productionData.packs());
        assertSame(original.measurements(), doc.productionData.measurements());
        assertFalse(MpsService.replaceMaterials(doc, List.of(material("1.00000001", 2L))));
        assertTrue(MpsService.replaceMaterials(doc, List.of(material("1.00000001", 3L))));
        assertTrue(MpsService.replaceMaterials(doc, List.of()));
    }

    @Test
    void changedIssuedOrdersCannotBeOverwritten() {
        for (var status : List.of("APPROVED", "CLOSED", "VOID")) {
            var doc = order(status);
            var original = doc.productionData;
            assertFalse(MpsService.replaceMaterials(doc, List.of(material("1.0", 2L))));
            assertThrows(BusinessException.class, () -> MpsService.replaceMaterials(doc, List.of(material("3", 2L))));
            assertSame(original, doc.productionData);
        }
    }
}
