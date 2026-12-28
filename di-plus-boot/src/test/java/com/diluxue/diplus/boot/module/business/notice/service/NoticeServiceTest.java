package com.diluxue.diplus.boot.module.business.notice.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeDocument;
import com.diluxue.diplus.boot.module.business.notice.domain.entity.NoticeLine;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 主单审批、资格、联合来源键及精度边界。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
class NoticeServiceTest {
    /** 不可穿透审核，也不可将已转单的配库再转一次。 */
    @Test
    void requireApprovalAndSingleTransfer() {
        assertThrows(BusinessException.class,()->NoticeService.next("DRAFT","allocate"));
        var approved=NoticeService.next("DRAFT","approve");
        assertEquals("DRAFT",NoticeService.next(approved,"unapprove"));
        var allocated=NoticeService.next(approved,"allocate");
        assertEquals(approved,NoticeService.next(allocated,"release"));
        assertEquals("VOID",NoticeService.next(allocated,"void"));
        var transferred=NoticeService.next(allocated,"transfer");
        assertEquals("TRANSFERRED",transferred);
        for (String action:List.of("allocate","release","transfer","delete","post","reverse")) {
            assertThrows(BusinessException.class,()->NoticeService.next(transferred,action));
        }
    }

    /** 数量只收非零十进制文本，不以浮点数截断。 */
    @Test
    void respectPrecisionAndDates() {
        assertEquals(new BigDecimal("0.00000001"),NoticeService.parse("quantity","0.00000001"));
        for (String value:List.of("-1","0","0.000000001","1e2","10000000000000000")) {
            assertThrows(BusinessException.class,()->NoticeService.parse("quantity",value));
        }
        assertThrows(BusinessException.class,()->NoticeService.parse("date","2026-02-29"));
        assertThrows(BusinessException.class,()->NoticeService.parse("sourceType","issue"));
    }

    /** 生产行必须属于当前计划，外协行不能混用组合键。 */
    @Test
    void protectCompositeSourceIdentity() {
        var doc=new NoticeDocument();
        doc.sourceId=21L;
        doc.sourceType="plan";
        var row=new NoticeLine();
        for (String key:List.of("22/30/31","31","21/30/31/32","21/30/0","21/00/3")) {
            assertThrows(BusinessException.class,()->NoticeService.bind(doc,row,key));
        }
        NoticeService.bind(doc,row,"21/30/31");
        assertEquals("21/30/31",NoticeService.demandKey(doc,row));
        doc.sourceType="process";
        assertThrows(BusinessException.class,()->NoticeService.bind(doc,row,"21/30/31"));
        NoticeService.bind(doc,row,"40");
        assertEquals("40",NoticeService.demandKey(doc,row));
        assertNull(row.bomId);
        assertNull(row.styleLineId);
    }

    /** 同一来源不得重复占量或拆行绕过上限。 */
    @Test
    void enforceDemandLimitAndUniqueness() {
        var doc=new NoticeDocument();
        doc.sourceType="material";
        var row=new NoticeLine();
        row.sourceLineId=91L;
        row.quantity=new BigDecimal("3");
        var demand=new NoticeSource.Demand("91","第 1 行",11L,"布",null,null,"米",new BigDecimal("2.5"));
        var source=new NoticeSource.Source("A",null,Map.of("91",demand));
        doc.lines=List.of(row);
        assertThrows(BusinessException.class,()->NoticeService.validateLines(doc,source));
        row.quantity=demand.remaining();
        NoticeService.validateLines(doc,source);
        assertEquals(11L,row.materialId);
        assertEquals(demand.remaining(),doc.totalQuantity);
        doc.lines=List.of(row,row);
        assertThrows(BusinessException.class,()->NoticeService.validateLines(doc,source));
    }
}
