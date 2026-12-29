package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.supply.dao.InspectionDetailDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.Flaw;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.LabTest;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity.Roll;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.AqlVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 规则预览、临界值、历史配置与明细授权回归。 */
class InspectionDetailTest {
    private final InspectionDetailDao dao = mock(InspectionDetailDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final InspectionDetailService service = new InspectionDetailService(dao, fields, new ObjectMapper());

    private static SupplyRecord sample() {
        var row = new SupplyRecord();
        row.id = 1L;
        row.inspectionType = "SAMPLE";
        row.samplingLevel = "II";
        row.qualityLevel = "2.5";
        row.quantity = new BigDecimal("100.0000000000");
        row.sampleQuantity = new BigDecimal("20");
        row.rejected = BigDecimal.ONE;
        return row;
    }

    @Test
    void rejectUnsupportedQuantitiesAndOverlappingRules() {
        for (String invalid : List.of("1", "3.5", "100000000")) {
            assertThrows(BusinessException.class, () -> service.rule(new BigDecimal(invalid), "II", "2.5"));
        }
        verifyNoInteractions(dao);
        when(dao.matchRule(2, "III", "2.5")).thenReturn(List.of(new AqlVO(3, 0, 1)));
        assertThrows(BusinessException.class, () -> service.rule(BigDecimal.TWO, "III", "2.5"));
        var rule = new AqlVO(20, 1, 2);
        when(dao.matchRule(100, "II", "2.5")).thenReturn(List.of(rule, rule));
        assertThrows(BusinessException.class, () -> service.rule(sample().quantity, "II", "2.5"));
    }

    @Test
    void exactThresholdsAndNoReratingAfterEditingAnUnrelatedField() {
        var row = sample();
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(dao.matchRule(100, "II", "2.5")).thenReturn(List.of(new AqlVO(20, 1, 2)));
        service.configure(SupplyKind.AccessoryQuality, row, null);
        assertEquals("接收", InspectionDetailService.result(row));
        row.rejected = BigDecimal.TWO;
        service.configure(SupplyKind.AccessoryQuality, row, sample());
        assertEquals("拒收", InspectionDetailService.result(row));
        verify(dao, times(1)).matchRule(100, "II", "2.5");
        row.sampleQuantity = BigDecimal.TEN;
        assertThrows(BusinessException.class, () -> service.configure(SupplyKind.AccessoryQuality, row, sample()));
        row.samplingLevel = null;
        assertThrows(BusinessException.class, () -> service.configure(SupplyKind.AccessoryQuality, row, sample()));
        row.qualityLevel = null;
        service.configure(SupplyKind.AccessoryQuality, row, sample());
        assertNull(row.aqlRe);
    }

    @Test
    void verifyRollSourceTotalsDuplicatesAndFileMembership() {
        var row = sample();
        var detail = new InspectionDetailEntity();
        row.defectImages = "10,20";
        detail.setRolls(List.of(new Roll("R1", "20", "1")));
        detail.setFlaws(List.of(new Flaw("R1", "破洞", "1米", "2", "1", "10")));
        InspectionDetailService.validate(row, detail, "R1");
        assertThrows(BusinessException.class, () -> InspectionDetailService.validate(row, detail, "R2"));
        row.defectImages = "20";
        assertThrows(BusinessException.class, () -> InspectionDetailService.validate(row, detail, null));
        detail.setFlaws(List.of());
        detail.setRolls(List.of(new Roll("R1", "10", "1"), new Roll("R1", "10", "0")));
        assertThrows(BusinessException.class, () -> InspectionDetailService.validate(row, detail, null));
        detail.setRolls(List.of(new Roll("R1", "10", "1"), new Roll("R2", "10", "0")));
        InspectionDetailService.validate(row, detail, null);
        row.rejected = BigDecimal.ZERO;
        assertThrows(BusinessException.class, () -> InspectionDetailService.validate(row, detail, null));
    }

    @Test
    void savedRollUsesBothRateDirectionsAndRechecksSourceOnApproval() {
        var detail = new InspectionDetailEntity();
        var roll = new Roll("Z1", "20", "1");
        detail.setRolls(List.of(roll));
        when(dao.selectOne(any())).thenReturn(detail);
        roll.setSupplierUnit("公斤");
        roll.setInputUnit("MATERIAL");
        roll.setRateMode("0");
        roll.setRollRate("3");
        roll.setSupplierMeasured("6.6667");
        service.verifySaved(sample(), () -> "Z1");
        assertThrows(BusinessException.class, () -> service.verifySaved(sample(), () -> "Z2"));
        roll.setInputUnit("SUPPLIER");
        assertThrows(BusinessException.class, () -> service.verifySaved(sample(), () -> "Z1"));
        roll.setRateMode("1");
        roll.setSupplierMeasured("60");
        service.verifySaved(sample(), () -> "Z1");
        for (var invalid : List.of("0", "-3", "1E-4", "3.00000000001", "")) {
            roll.setRollRate(invalid);
            assertThrows(BusinessException.class, () -> service.verifySaved(sample(), () -> "Z1"));
        }
        roll.setRollRate("3");
        roll.setColorLight("蓝".repeat(65));
        assertThrows(BusinessException.class, () -> service.verifySaved(sample(), () -> "Z1"));
        var kind = SupplyKind.FabricQuality;
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView(kind.resource, "rollRate")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.checkSnapshot(kind, java.util.Set.of("rolls")));
        assertThrows(BusinessException.class, () -> service.save(kind, sample(), Map.of("rolls", "[]"), false, () -> null));
    }

    @Test
    void levelResultRequiresAuthorizedValuesAndExactMembership() {
        var item = new LabTest();
        item.setTestName("耐水色牢度");
        item.setLevelValues("A,B，C");
        item.setLevelAccepted("A, B");
        item.setLevelActual("B");
        var detail = new InspectionDetailEntity();
        detail.setTests(List.of(item));
        InspectionDetailService.validate(sample(), detail, null);
        assertTrue(InspectionDetailService.passes(item));
        item.setLevelActual("C");
        assertFalse(InspectionDetailService.passes(item));
        when(dao.selectOne(any())).thenReturn(detail);
        var kind = SupplyKind.AccessoryQuality;
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var projected = new HashMap<String,Object>();
        service.project(kind, sample(), projected);
        assertTrue(projected.get("tests").toString().contains("不合格"));
        when(fields.canView(kind.resource, "levelAccepted")).thenReturn(false);
        service.project(kind, sample(), projected);
        assertFalse(projected.get("tests").toString().contains("testResult"));
        assertFalse(projected.get("tests").toString().contains("levelAccepted"));
        assertThrows(BusinessException.class, () -> service.checkSnapshot(kind, java.util.Set.of("tests")));
        for (var invalid : List.of("A,B", "A,,B,C", "A,A,B,C", "A,B,C,", "B,C", "A,B,C," + "x".repeat(33))) {
            item.setLevelValues(invalid);
            assertThrows(BusinessException.class, () -> InspectionDetailService.validate(sample(), detail, null));
        }
        item.setLevelValues("A,B,C");
        item.setTestValue("1");
        assertThrows(BusinessException.class, () -> InspectionDetailService.validate(sample(), detail, null));
    }

    @Test
    void hiddenColumnCannotLeakOrBeErasedByReplacingGroup() {
        var row = sample();
        var detail = new InspectionDetailEntity();
        var kind = SupplyKind.FabricQuality;
        detail.setRolls(List.of(new Roll("Z1", "20", "1")));
        when(dao.selectOne(any())).thenReturn(detail);
        when(fields.canView(kind.resource, "rolls")).thenReturn(true);
        when(fields.canView(kind.resource, "rollNo")).thenReturn(true);
        var projected = new HashMap<String,Object>();
        service.project(kind, row, projected);
        assertEquals("[{\"rollNo\":\"Z1\"}]", projected.get("rolls"));
        assertThrows(BusinessException.class, () -> service.save(kind, row, Map.of("rolls", "[]"), false, () -> null));
        verify(dao, never()).updateById(any(InspectionDetailEntity.class));
    }

    @Test
    void switchingSourceRequiresExplicitRowsAndWebhookRequiresAllColumns() {
        var detail = new InspectionDetailEntity();
        detail.setRolls(List.of(new Roll("Z1", "20", "1")));
        when(dao.selectOne(any())).thenReturn(detail);
        assertThrows(BusinessException.class, () -> service.checkTransfer(1L, Map.of()));
        service.checkTransfer(1L, Map.of("rolls", "[]"));
        var kind = SupplyKind.FabricQuality;
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        service.checkSnapshot(kind, java.util.Set.of("rolls", "flaws"));
        when(fields.canView(kind.resource, "defectImages")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.checkSnapshot(kind, java.util.Set.of("flaws")));
        service.checkSnapshot(kind, java.util.Set.of("rolls"));
    }

    @Test
    void strictValidationRejectsMalformedNestedInput() {
        for (String malformed : List.of("null", "[null]", "[{\"spoofed\":1}]", "[] []", "{}")) {
            assertThrows(BusinessException.class, () -> service.save(SupplyKind.FabricQuality, sample(),
                    Map.of("rolls", malformed), true, () -> null));
        }
    }
}
