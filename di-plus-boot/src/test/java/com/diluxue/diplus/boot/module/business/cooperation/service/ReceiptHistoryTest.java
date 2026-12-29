package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 历史成品入库和退货不允许用今天的价格、来源或匹数覆盖。 */
class ReceiptHistoryTest {
    /** 保留原价时小数位变化允许 -> 真改价或移除匹数时必须失败。 */
    @Test
    void pricedStockHistoryPreservesAmountBasis() {
        for (var kind : List.of(CooperationKind.buyin, CooperationKind.processin, CooperationKind.buyreturn, CooperationKind.processreturn)) {
            var doc = new CooperationDocument();
            doc.kind = kind.name();
            var prior = new CooperationLine();
            prior.id = 1L;
            prior.price = new BigDecimal("2.30000000");
            prior.rollCount = 5L;
            var row = new CooperationLine();
            row.id = prior.id;
            row.rollCount = prior.rollCount;
            row.price = new BigDecimal("2.3");
            CooperationService.protectHistory(doc, doc, List.of(prior), List.of(row));
            row.price = new BigDecimal("2.31");
            assertThrows(BusinessException.class, () -> CooperationService.protectHistory(doc, doc, List.of(prior), List.of(row)));
            row.price = prior.price;
            row.rollCount = null;
            assertThrows(BusinessException.class, () -> CooperationService.protectHistory(doc, doc, List.of(prior), List.of(row)));
        }
    }
}
