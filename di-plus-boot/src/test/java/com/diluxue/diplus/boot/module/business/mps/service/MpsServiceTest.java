package com.diluxue.diplus.boot.module.business.mps.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsData;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.ProductionBomEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

/** 分单与领料的数值和状态边界。不写共享库。 */
class MpsServiceTest {
    @Test
    void groupedIssueKeepsDifferentColorCodesAndStylesApartAndRequiresWholeGroup() {
        var a = original(1, "一", 6);
        var b = original(2, "二", 6);
        var c = original(3, "一", 2);
        var d = original(4, "一", 2);
        var source = List.of(a, b, c, d);
        for (var line : source) {
            line.setColor("藏青");
            line.setColorCode("NV");
            line.setItemId(101L);
        }
        c.setColorCode("NV2");
        d.setItemId(102L);
        assertEquals(List.of(List.of(a,b,c), List.of(d)), MpsService.issueGroups(source, false, null));
        assertEquals(List.of(List.of(a,b), List.of(c), List.of(d)), MpsService.issueGroups(source, true, null));
        assertEquals(List.of(List.of(a,b)), MpsService.issueGroups(source, true, List.of(2L,1L)));
        assertThrows(BusinessException.class, () -> MpsService.issueGroups(source, true, List.of(1L)));
        assertThrows(BusinessException.class, () -> MpsService.issueGroups(source, true, List.of(3L,3L)));
        assertThrows(BusinessException.class, () -> MpsService.issueGroups(source, true, List.of(5L)));
        d.setColor(null);
        assertThrows(BusinessException.class, () -> MpsService.issueGroups(source, true, null));
    }

    private static OrderLineEntity original(long id,String po,int count) {
        var row = new OrderLineEntity();
        row.setId(id);
        row.setItemId(8L);
        row.setColor("焦糖");
        row.setColorCode("01");
        row.setSizeName("M");
        row.setPo(po);
        row.setQuantity(BigDecimal.valueOf(count));
        return row;
    }

    private static MpsLine line(OrderLineEntity source,int qty) {
        var row = MpsService.from(source);
        row.quantity = BigDecimal.valueOf(qty);
        return row;
    }

    @Test
    void partialBatchesUseSeparateProductionRowBudgets() {
        var a = original(1,"淘宝",6);
        var b = original(2,"海外",4);
        var rows = List.of(line(a,3),line(b,2));
        var production = Map.of(1L,a,2L,b);
        var used = Map.of(1L,BigDecimal.valueOf(3),2L,BigDecimal.valueOf(2));
        assertEquals(BigDecimal.valueOf(5),MpsService.validate(rows,production,used));
        rows.getLast().quantity = BigDecimal.valueOf(3);
        assertThrows(BusinessException.class,() -> MpsService.validate(rows,production,used));
        assertEquals(BigDecimal.valueOf(6),MpsService.validate(rows,production,Map.of()));
    }

    @Test
    void invalidSourceDuplicateStyleAndFractionalAmountsAreRejected() {
        var a = original(1,"同 PO",6);
        var b = original(2,"同 PO",4);
        var production = Map.of(1L,a,2L,b);
        var first = line(a,1);
        assertThrows(BusinessException.class,() -> MpsService.validate(List.of(first,first),production,Map.of()));
        assertThrows(BusinessException.class,() -> MpsService.validate(List.of(first),Map.of(),Map.of()));
        b.setItemId(9L);
        assertThrows(BusinessException.class,() -> MpsService.validate(List.of(first,line(b,2)),production,Map.of()));
        for (String qty : List.of("0","-1","0.25")) {
            first.quantity = new BigDecimal(qty);
            assertThrows(BusinessException.class,() -> MpsService.validate(List.of(first),production,Map.of()));
        }
    }

    @Test
    void releaseOnlyViaVoidOrDeleteAndNoDuplicateApproval() {
        assertEquals("APPROVED",MpsService.next("DRAFT","approve"));
        assertEquals("DRAFT",MpsService.next("APPROVED","unapprove"));
        assertEquals("VOID",MpsService.next("DRAFT","void"));
        assertEquals("DRAFT",MpsService.next("DRAFT","delete"));
        for (var action : List.of("delete","void","approve"))
            assertThrows(BusinessException.class,() -> MpsService.next("APPROVED",action));
        for (var action : MpsService.TRANSITIONS)
            assertThrows(BusinessException.class,() -> MpsService.next("VOID",action));
    }

    /** 仅已审可结案，结案后须先撤销结案才可再次操作。 */
    @Test
    void closeOnlyApprovedAndReopenOnlyClosed() {
        assertEquals("CLOSED", MpsService.next("APPROVED", "close"));
        assertEquals("APPROVED", MpsService.next("CLOSED", "reopen"));
        for (var action : List.of("close", "reopen")) {
            assertThrows(BusinessException.class, () -> MpsService.next("DRAFT", action));
        }
        for (var action : List.of("close", "approve", "unapprove", "void", "delete")) {
            assertThrows(BusinessException.class, () -> MpsService.next("CLOSED", action));
        }
        assertThrows(BusinessException.class, () -> MpsService.next("APPROVED", "reopen"));
    }

    @Test
    void aliasesResolveButAmbiguousColorAndDifferentPoCannotLeakAcross() {
        var bom = new ProductionBomEntity();
        bom.setItemId(8L);
        bom.setPo("Ab");
        bom.setStyleColor("01");
        bom.setStyleSize("中码");
        var aliases = Map.of("01",Set.of("01"),"焦糖",Set.of("01"));
        var sizes = Map.of("M",Set.of("M"),"中码",Set.of("M"));
        var row = original(1,"Ab",6);
        assertTrue(MpsService.applies(bom,row,aliases,sizes));
        assertFalse(MpsService.applies(bom,original(2,"ab",1),aliases,sizes));
        assertThrows(BusinessException.class,() -> MpsService.applies(bom,row,Map.of("焦糖",Set.of("01","02")),sizes));
        row.setColor("");
        assertTrue(MpsService.applies(bom,row,aliases,sizes));
    }

    @Test
    void frozenAllocationSurvivesJsonRoundTripAndLaterStyleChanges() throws Exception {
        var fabric = new MpsData.Material(37L,9L,false,"ML","全棉","150cm","米","大身","焦糖",
                "01","中码",null,new BigDecimal("1.3"),new BigDecimal("3"),List.of(1L));
        var original = new MpsData(List.of(fabric),List.of(),List.of(),List.of(),List.of());
        var mapper = new ObjectMapper();
        var saved = mapper.readValue(mapper.writeValueAsBytes(original),MpsData.class);
        var rows = List.of(line(original(1,"淘宝",6),3),line(original(2,"海外",4),2));
        var expected = new MpsService.Bom(37L,1L,new BigDecimal("4.01700000"));
        assertEquals(List.of(expected),MpsService.allocate(saved.materials().getFirst(),rows));
        rows.getFirst().quantity = BigDecimal.valueOf(2);
        assertEquals(new BigDecimal("2.67800000"),MpsService.allocate(fabric,rows).getFirst().quantity());
    }
}
