package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceLineDao;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceLine;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 普通对账的金额、来源识别、反向保护和跨旧付款入口占用。
 * @author DiPlus
 * @since 2026/12/28
 */
class StatementSourcesTest {
    private final FinanceDocumentDao documents = mock(FinanceDocumentDao.class);
    private final FinanceLineDao lines = mock(FinanceLineDao.class);
    private final SupplyDao supply = mock(SupplyDao.class);
    private final StatementSources service = new StatementSources(documents, lines, null, null, null, null, supply,
            null, null, null, null, null, null, null, null, null);

    /** 只注册 MyBatis 元数据，不连接真实共享数据库。 */
    @BeforeEach
    void setup() {
        var metadata = new MapperBuilderAssistant(new MybatisConfiguration(), "statement");
        TableInfoHelper.initTableInfo(metadata, FinanceLine.class);
        TableInfoHelper.initTableInfo(metadata, FinanceDocument.class);
    }

    /** 原单保留十位小数，扣完已付款再转为记账精度，退货冲减应收。 */
    @Test
    void netAfterClaims() {
        assertEquals(new BigDecimal("99.99"), StatementSources.net(new BigDecimal("100"), new BigDecimal("0.005"), false));
        assertEquals(new BigDecimal("7.00"), StatementSources.net(new BigDecimal("10.006"), new BigDecimal("3.001"), false));
        assertEquals(new BigDecimal("-10.01"), StatementSources.net(new BigDecimal("10.006"), BigDecimal.ZERO, true));
        assertEquals(BigDecimal.ZERO, StatementSources.net(BigDecimal.ONE, BigDecimal.TEN, false));
        assertEquals(BigDecimal.ZERO, StatementSources.net(null, BigDecimal.ZERO, true));
    }

    /** 搜索可模糊，导入必须原文，禁止用另一行或前缀误匹配。 */
    @Test
    void identifier() {
        assertTrue(StatementSources.matches("OUT100#13", "OUT100#13", true));
        assertTrue(StatementSources.matches("OUT100#13", "OUT100", true));
        assertFalse(StatementSources.matches("OUT100#13", "OUT100#1", true));
        assertTrue(StatementSources.matches("OUT100#13", "out10", false));
        assertNull(service.find("SALE", "CUSTOMER", 1L, 2L, "  "));
        assertNull(service.resolve("SALE", "CUSTOMER", 1L, 2L, null, true));
    }

    /** 模拟已有对账，只暴露通用阻止信息。 */
    private void claimed() {
        var line = new FinanceLine();
        line.documentId = 42L;
        when(lines.selectList(any())).thenReturn(List.of(line));
        when(documents.exists(any())).thenReturn(true);
    }

    /** 无关业务不查询对账，销售及外协业务不允许删除历史行。 */
    @Test
    void removedLines() {
        service.guardRemoved(StockKind.transfer, List.of(1L));
        service.guardRemoved(CooperationKind.process, List.of(1L));
        verifyNoInteractions(lines, documents);
        claimed();
        assertThrows(BusinessException.class, () -> service.guardRemoved(StockKind.sale, List.of(1L)));
        assertThrows(BusinessException.class, () -> service.guardRemoved(StockKind.salereturn, List.of(1L)));
        assertThrows(BusinessException.class, () -> service.guardRemoved(CooperationKind.settle, List.of(1L)));
    }

    /** 支持已占用的旧付款继续流转，不允许新增、调额和冲销改变已对账余额。 */
    @Test
    void legacyPayment() {
        var settlement = new SupplyRecord();
        settlement.id = 11L;
        settlement.kind = "Settlement";
        var payment = new SupplyRecord();
        payment.id = 12L;
        payment.sourceId = 11L;
        payment.kind = "Payment";
        payment.amount = new BigDecimal("13.00");
        claimed();
        assertThrows(BusinessException.class, () -> service.guardPayment(payment, settlement));
        var stored = new SupplyRecord();
        stored.sourceId = 11L;
        stored.amount = new BigDecimal("13.0");
        when(supply.selectById(12L)).thenReturn(stored);
        assertDoesNotThrow(() -> service.guardPayment(payment, settlement));
        payment.amount = new BigDecimal("13.01");
        assertThrows(BusinessException.class, () -> service.guardPayment(payment, settlement));
        when(supply.lock(11L)).thenReturn(11L);
        assertThrows(BusinessException.class, () -> service.guardSupply(payment, false));
        verify(supply).lock(11L);
    }
}
