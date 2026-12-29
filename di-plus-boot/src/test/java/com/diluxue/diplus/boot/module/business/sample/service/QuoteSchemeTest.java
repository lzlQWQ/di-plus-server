package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDetail;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleLine;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;

import static com.diluxue.diplus.boot.module.business.sample.service.SampleKind.quote;
import static org.junit.jupiter.api.Assertions.*;

/** 报价成本精度、币种边界和可写白名单。 */
class QuoteSchemeTest {
    /** 从工序单件用量核价 -> 逐行舍入 -> 仅计一次工费和利润。 */
    @Test void sumsCraftsOnceAtLinePrecision() {
        // 参考工时刻意不同于用量，不能代替计价依据。
        var seam=new SampleDetail();
        seam.quantity=new BigDecimal("2.5");
        seam.price=new BigDecimal("4");
        seam.hours=new BigDecimal("7");
        // 两行半个最小计价单位应先逐行取整。
        var tiny=new SampleDetail();
        tiny.quantity=new BigDecimal("0.00000001");
        tiny.price=new BigDecimal("0.5");
        // 旧工费只由主动核价覆盖，汇总结果不叠加旧金额。
        var doc=new SampleDocument();
        doc.laborCost=SampleService.craftCost(List.of(seam,tiny,tiny));
        assertEquals(new BigDecimal("10.00000002"),doc.laborCost);
        // 料价与重算后工费共同参与利润。
        var row=new SampleLine();
        row.quantity=BigDecimal.ONE;
        row.price=BigDecimal.TEN;
        doc.profitRate=BigDecimal.TEN;
        SampleService.calculate(quote,doc,List.of(row));
        assertEquals(new BigDecimal("22.00000002"),doc.amount);
        assertEquals(new BigDecimal("2.00000000"),doc.profitAmount);
    }

    /** 允许参考工序暂存 -> 核价必须完整且合计可存储 -> 明确免费有效。 */
    @Test void rejectsMissingOrOverflowingCraftsBeforeReplacingLabor() {
        // 历史工序无用量，不能推测为一件或零费用。
        var row=new SampleDetail();
        row.detailGroup="crafts";
        row.price=BigDecimal.ONE;
        SampleService.checkDetail(row);
        assertThrows(BusinessException.class,() -> SampleService.craftCost(List.of()));
        assertThrows(BusinessException.class,() -> SampleService.craftCost(List.of(row)));
        row.quantity=BigDecimal.ZERO;
        assertThrows(BusinessException.class,() -> SampleService.checkDetail(row));
        row.quantity=new BigDecimal("500000000000000000");
        assertThrows(BusinessException.class,() -> SampleService.craftCost(List.of(row,row)));
        row.price=BigDecimal.TEN;
        assertThrows(BusinessException.class,() -> SampleService.checkDetail(row));
        row.price=null;
        assertThrows(BusinessException.class,() -> SampleService.craftCost(List.of(row)));
        row.price=BigDecimal.ZERO;
        assertEquals(0,SampleService.craftCost(List.of(row)).signum());
    }

    @Test void pricesIncludeOnlyExplicitLossAndRoundPerLine() {
        var doc=new SampleDocument();
        doc.profitRate=new BigDecimal("10");
        doc.laborCost=new BigDecimal("2");
        var line=new SampleLine();
        line.price=new BigDecimal("8.00");
        line.quantity=new BigDecimal("2.5");
        SampleService.calculate(quote,doc,List.of(line));
        assertEquals(new BigDecimal("24.20000000"),doc.amount);
        line.lossRate=new BigDecimal("5");
        SampleService.calculate(quote,doc,List.of(line));
        assertEquals(new BigDecimal("21.00000000"),line.lineAmount);
        assertEquals(new BigDecimal("2.30000000"),doc.profitAmount);
        assertEquals(new BigDecimal("25.30000000"),doc.amount);
        line.lossRate=new BigDecimal("100.00000001");
        assertThrows(BusinessException.class,() -> SampleService.calculate(quote,doc,List.of(line)));
    }

    @Test void currencyAndVolumeAreCheckedBeforeSaving() {
        var scheme=new SampleDetail();
        scheme.projectQty=new BigDecimal("10");
        scheme.currency="USD";
        scheme.exchangeRate=new BigDecimal("7.25");
        var base=new BigDecimal("25.30");
        assertEquals(new BigDecimal("3.48965517"),SampleService.schemePrice(base,scheme));
        scheme.currency="CNY";
        assertThrows(BusinessException.class,() -> SampleService.schemePrice(base,scheme));
        scheme.exchangeRate=BigDecimal.ONE;
        assertEquals(0,base.compareTo(SampleService.schemePrice(base,scheme)));
        scheme.currency="ZZZ";
        assertThrows(BusinessException.class,() -> SampleService.schemePrice(base,scheme));
        scheme.currency="EUR";
        scheme.projectQty=new BigDecimal("0.5");
        assertThrows(BusinessException.class,() -> SampleService.schemePrice(base,scheme));
        scheme.projectQty=BigDecimal.TEN;
        scheme.exchangeRate=BigDecimal.ZERO;
        assertThrows(BusinessException.class,() -> SampleService.schemePrice(base,scheme));
        scheme.exchangeRate=new BigDecimal("0.00000001");
        assertThrows(BusinessException.class,() -> SampleService.schemePrice(new BigDecimal("1000000000"),scheme));
    }

    @Test void financialReviewAndSignatureMustBeUndoneInReverseOrder() {
        var doc=new SampleDocument();
        doc.status="DRAFT";
        assertThrows(BusinessException.class,() -> SampleService.applyQuoteApproval(doc,"finance",null));
        doc.status="APPROVED";
        assertThrows(BusinessException.class,() -> SampleService.applyQuoteApproval(doc,"sign","张三"));
        SampleService.applyQuoteApproval(doc,"finance",null);
        assertNotNull(doc.financeTime);
        assertThrows(BusinessException.class,() -> SampleService.applyQuoteApproval(doc,"finance",null));
        assertThrows(BusinessException.class,() -> SampleService.applyQuoteApproval(doc,"sign"," "));
        SampleService.applyQuoteApproval(doc,"sign","张三");
        assertEquals("张三",doc.signedName);
        assertNotNull(doc.signedAt);
        assertThrows(BusinessException.class,() -> SampleService.applyQuoteApproval(doc,"sign","李四"));
        assertThrows(BusinessException.class,() -> SampleService.applyQuoteApproval(doc,"unfinance",null));
        SampleService.applyQuoteApproval(doc,"unsign",null);
        assertNull(doc.signedName);
        assertNull(doc.signedAt);
        SampleService.applyQuoteApproval(doc,"unfinance",null);
        assertNull(doc.financeTime);
    }

    @Test void approvalAndDerivedOutputsCannotBePatched() {
        assertTrue(quote.transitions().containsAll(List.of("finance","unfinance","sign","unsign")));
        assertFalse(SampleKind.order.transitions().contains("sign"));
        assertFalse(quote.headers.contains("signedName"));
        assertFalse(quote.headers.contains("profitAmount"));
        assertFalse(quote.sections().get("schemes").contains("schemePrice"));
        assertFalse(quote.sections().get("schemes").contains("schemeTotal"));
        assertFalse(quote.sections().get("crafts").contains("employeeId"));
        assertTrue(quote.sections().get("crafts").contains("quantity"));
        assertFalse(quote.sections().get("crafts").contains("lineAmount"));
        assertFalse(SampleKind.order.sections().get("crafts").contains("quantity"));
        assertEquals(List.of("schemeName","currency","exchangeRate","projectQty"),quote.requiredIn("schemes"));
    }
}
