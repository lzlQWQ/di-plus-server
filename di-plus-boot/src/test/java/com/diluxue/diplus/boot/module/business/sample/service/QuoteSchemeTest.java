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
        assertEquals(List.of("schemeName","currency","exchangeRate","projectQty"),quote.requiredIn("schemes"));
    }
}