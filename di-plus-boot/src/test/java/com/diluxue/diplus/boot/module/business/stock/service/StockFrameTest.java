package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 在内存中验证辅料赋码、出入流水、整框占用与批次归属。 */
class StockFrameTest {
    private final StockLots lots = mock(StockLots.class);
    private final StockLineDao lines = mock(StockLineDao.class);
    private final SupplyDao supply = mock(SupplyDao.class);
    private final BizNoUtil numbers = mock(BizNoUtil.class);
    private final StockEngine engine = new StockEngine(lots, mock(StockDocumentDao.class), lines, supply,
            mock(SnowflakeIdGenerator.class), numbers, mock(StockPeriodGuard.class));
    /** 当前登记单，和来源批次使用不同主键。 */
    private final StockDocument doc = new StockDocument();
    /** 已有辅料批次。 */
    private final StockLots.Lot source = new StockLots.Lot();

    /** 设置同仓来源 -> 固定实存十个及可用六个。 */
    @BeforeEach
    void prepare() {
        doc.id = 12L;
        doc.version = 3;
        doc.warehouseId = 89L;
        source.materialId = 78L;
        source.warehouseId = doc.warehouseId;
        source.balance = BigDecimal.TEN;
        source.available = BigDecimal.valueOf(6);
        when(lots.lock(88L, doc.id)).thenReturn(source);
    }

    /** 区分原批次与拆出批次 -> 每码一行，同批可拆多行。 */
    private StockLine item(long id, String code) {
        var row = new StockLine();
        row.id = id;
        row.documentId = doc.id;
        row.lotId = 88L;
        row.quantity = BigDecimal.valueOf(4);
        row.barcode = code;
        return row;
    }

    /** 批量发码仅填新行的空值 -> 手工码与历史行保留 -> 无新空码禁止重发。 */
    @Test
    void generateOnlyForBlankNewRows() {
        var manual = new StockLine();
        manual.barcode = "001";
        var blank = new StockLine();
        var existing = item(31, null);
        var rows = List.of(manual, blank, existing);
        when(numbers.generateOrderNos(BizOrderTypeEnum.STOCK_ACCESSORY_CODE, 1))
                .thenReturn(new LinkedHashSet<>(List.of("UF0001")));
        engine.issueAccessoryCodes(rows);
        assertEquals("001", manual.barcode);
        assertEquals("UF0001", blank.barcode);
        assertNull(existing.barcode);
        assertThrows(BusinessException.class, () -> engine.issueAccessoryCodes(rows));
    }

    /** 同单重复 -> 同批超可用 -> 历史重号，任何一项均阻断记账。 */
    @Test
    void checkCodesAndAvailability() {
        var first = item(31, "001");
        var second = item(32, " 001 ");
        var rows = List.of(first, second);
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.frame, doc, rows, "save"));
        second.barcode = "002";
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.frame, doc, rows, "save"));
        second.quantity = BigDecimal.ONE;
        engine.verify(StockKind.frame, doc, rows, "save");
        assertEquals("001", first.batch);
        when(lines.hasBarcode(31L, "001")).thenReturn(true);
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.frame, doc, rows, "post"));
        verifyNoInteractions(supply);
    }

    /** 审核无流水 -> 过账原批出、唯一码批入 -> 已占用时冲销被阻止。 */
    @Test
    void sourceOutAndFrameInArePaired() {
        var row = item(31, "001");
        engine.verify(StockKind.frame, doc, List.of(row), "approve");
        verifyNoInteractions(supply);
        when(supply.insert(any(SupplyRecord.class))).thenReturn(1);
        when(supply.event(anyLong(), any(), anyString(), any(), any(), any())).thenReturn(1);
        engine.verify(StockKind.frame, doc, List.of(row), "post");
        verify(supply).event(anyLong(), argThat(r -> row.lotId.equals(r.lotId)), eq("stock-out"),
                eq(row.quantity.negate()), any(), any());
        verify(supply).event(anyLong(), argThat(r -> row.id.equals(r.lotId)), eq("stock-in"),
                eq(row.quantity), any(), any());
        verify(supply).insert(argThat((SupplyRecord r) -> row.id.equals(r.lotId) && "001".equals(r.batch)));
        when(lots.lock(row.id, doc.id)).thenReturn(source);
        assertThrows(BusinessException.class, () -> engine.verify(StockKind.frame, doc, List.of(row), "reverse"));
        verify(supply, times(2)).event(anyLong(), any(), anyString(), any(), any(), any());
    }

    /** 下游预占、异单来源、空批须分别核验 -> 空批只允许清框。 */
    @Test
    void checkBindingBeforeReusingCode() {
        var row = item(31, "001");
        row.materialId = source.materialId;
        var rows = List.of(row);
        when(lots.lock(row.id, doc.id)).thenReturn(source);
        assertThrows(BusinessException.class, () -> engine.verifyFrameLots(doc, rows, true));
        source.originId = doc.id;
        assertThrows(BusinessException.class, () -> engine.verifyFrameLots(doc, rows, false));
        source.available = source.balance;
        engine.verifyFrameLots(doc, rows, true);
        source.balance = source.available = BigDecimal.ZERO;
        assertThrows(BusinessException.class, () -> engine.verifyFrameLots(doc, rows, true));
        engine.verifyFrameLots(doc, rows, false);
    }
}
