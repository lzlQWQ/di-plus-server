package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockRatioDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockRatioDTO.Cell;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockRatioDTO.Group;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockAllocationRatio;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

/**
 * 配货配比核量、原行追溯、尾包、开放关联授权和请求绑定。
 *
 * @author DiPlus
 * @since 2027/01/01
 */
class StockRatiosTest {
    private static final Long FIRST = 9007199254740993147L;
    private static final Long SECOND = 9007199254740993148L;

    /** 两条同款同色同码的不同原行，键超出 JS 安全范围。 */
    private static StockLine row(Long id, String qty) {
        var line = new StockLine();
        line.documentId = 42L;
        line.id = id;
        line.version = 2;
        line.lotId = id.equals(FIRST) ? 71L : 72L;
        line.skuId = 3L;
        line.styleId = 5L;
        line.color = "蓝";
        line.size = "M";
        line.unit = "件";
        line.quantity = new BigDecimal(qty);
        return line;
    }

    /** 原单版本可随审批持续推进，配比仍须精确绑定原行版本。 */
    private static StockDocument head() {
        var doc = new StockDocument();
        doc.id = 42L;
        doc.version = 9;
        return doc;
    }

    /** 两箱重复配码，再以原行生成尾包。没有改写原单数量和批次。 */
    @Test
    void preservesSourcesAndGroups() {
        var rows = List.of(row(FIRST, "7.00"), row(SECOND, "2"));
        var main = new Group(2, false, List.of(new Cell(SECOND, 2, 1), new Cell(FIRST, 2, 3)));
        var tail = new Group(1, true, List.of(new Cell(FIRST, 2, 1)));
        var boxes = StockRatios.batches(head(), rows, List.of(main, tail), true);
        assertEquals(List.of(Map.of(FIRST, BigDecimal.valueOf(3), SECOND, BigDecimal.ONE),
                Map.of(FIRST, BigDecimal.valueOf(3), SECOND, BigDecimal.ONE), Map.of(FIRST, BigDecimal.ONE)), boxes);
        assertEquals(new BigDecimal("7.00"), rows.getFirst().quantity);
        assertEquals(72L, rows.getLast().lotId);
        assertThrows(UnsupportedOperationException.class, () -> boxes.getFirst().clear());
        // 草稿允许临时余量，审核门槛绝不以总件数相等替代逐行核平。
        assertEquals(2, StockRatios.batches(head(), rows, List.of(main), false).size());
        assertThrows(BusinessException.class, () -> StockRatios.batches(head(), rows, List.of(main), true));
        assertThrows(BusinessException.class, () -> StockRatios.batches(head(), rows, List.of(
                new Group(1, false, List.of(new Cell(FIRST, 2, 6), new Cell(SECOND, 2, 3)))), false));
    }

    /** 来源串单、已换版本、明细重复、空箱、非整件和尾包排在常规箱前均拒绝。 */
    @Test
    void rejectsInvalidRowsAndTail() {
        var rows = List.of(row(FIRST, "200"), row(SECOND, "2"));
        var line = new Cell(FIRST, 2, 1);
        var main = new Group(1, false, List.of(line));
        assertThrows(BusinessException.class, () -> StockRatios.batches(head(), rows, List.of(), false));
        for (var group : List.of(new Group(1, false, List.of(line, line)), new Group(1, false, List.of()),
                new Group(1, false, List.of(new Cell(33L, 2, 1))), new Group(1, false, List.of(new Cell(FIRST, 3, 1))),
                new Group(1, false, List.of(new Cell(FIRST, 2, 0))), new Group(2, true, List.of(line)),
                new Group(101, false, List.of(line)), new Group(0, false, List.of(line)))) {
            assertThrows(BusinessException.class, () -> StockRatios.batches(head(), rows, List.of(group), false));
        }
        var tail = new Group(1, true, List.of(line));
        assertThrows(BusinessException.class, () -> StockRatios.batches(head(), rows, List.of(tail, main), false));
        assertThrows(BusinessException.class, () -> StockRatios.batches(head(), rows, List.of(new Group(100, false, List.of(line)), tail), false));
        rows.getLast().unit = "套";
        assertThrows(BusinessException.class, () -> StockRatios.batches(head(), rows, List.of(main), false));
        rows.getLast().unit = "件";
        rows.getLast().quantity = new BigDecimal("2.1");
        assertThrows(BusinessException.class, () -> StockRatios.batches(head(), rows, List.of(main), false));
        rows.getLast().quantity = BigDecimal.ONE;
        rows.getFirst().documentId = 88L;
        assertThrows(BusinessException.class, () -> StockRatios.batches(head(), rows, List.of(main), false));
    }

    /** 从库读取时不能拿第一行的箱数或修订掩盖后续冲突。 */
    @Test
    void storedGroupsMustBelongToOneRevision() {
        var records = new ArrayList<StockAllocationRatio>();
        for (var id : List.of(FIRST, SECOND)) {
            var line = new StockAllocationRatio();
            line.setDocumentId(42L);
            line.setDocumentVersion(8);
            line.setSourceLineId(id);
            line.setSourceLineVersion(2);
            line.setGroupNo(1);
            line.setBoxCount(3);
            line.setTail(false);
            line.setUnitsPerBox(5);
            records.add(line);
        }
        assertEquals(List.of(new Group(3, false, List.of(new Cell(FIRST, 2, 5), new Cell(SECOND, 2, 5)))),
                StockRatios.rebuild(head(), records));
        var last = records.getLast();
        last.setDocumentId(44L);
        assertThrows(BusinessException.class, () -> StockRatios.rebuild(head(), records));
        last.setDocumentId(42L);
        last.setDocumentVersion(7);
        assertThrows(BusinessException.class, () -> StockRatios.rebuild(head(), records));
        last.setDocumentVersion(8);
        last.setGroupNo(3);
        assertThrows(BusinessException.class, () -> StockRatios.rebuild(head(), records));
        last.setGroupNo(1);
        last.setBoxCount(2);
        assertThrows(BusinessException.class, () -> StockRatios.rebuild(head(), records));
    }

    /** 禁止将 JSON 小数截断成合法版本或件数，禁止把大主键当 JS 数值传输。 */
    @Test
    void rejectsLossyInput() throws Exception {
        var json = """
                {"id":"42","version":4,"clear":false,"groups":[{"boxCount":2,"tail":false,
                "lines":[{"id":"9007199254740993147","version":2,"unitsPerBox":3}]}]}
                """;
        var mapper = new ObjectMapper();
        var dto = mapper.readValue(json, StockRatioDTO.class);
        assertEquals(FIRST, dto.groups().getFirst().lines().getFirst().id());
        assertTrue(mapper.writeValueAsString(dto).contains("\"9007199254740993147\""));
        for (var invalid : List.of(json.replace(":4,", ":4.8,"), json.replace(":2,", ":2.1,"),
                json.replace(":3}", ":3.1}"), json.replace("\"42\"", "42"), json.replace("false", "0"))) {
            assertThrows(JsonProcessingException.class, () -> mapper.readValue(invalid, StockRatioDTO.class));
        }
    }

    /** 网关缺少任一原操作时，在读取仓库、配货行或发号前拒绝。 */
    @Test
    void requiresSourceAndTransferRoutes() {
        var service = mock(StockService.class, CALLS_REAL_METHODS);
        var calls = new ArrayList<String>();
        RequestUtil.setOpenAccount(67L);
        try {
            RequestUtil.setOpenRouteVerifier(key -> {
                calls.add(key);
                if (calls.size() == 3) throw new BusinessException(UserErrorCode.NO_PERMISSION);
            });
            var read = "GET /openapi/stock/allocate/{id}/ratios";
            var detail = "GET /openapi/stock/allocate/{id}";
            assertThrows(BusinessException.class, () -> service.dispatchRatios(new StockRatioDTO.Source(42L, 9)));
            assertEquals(List.of(read, detail, "POST /openapi/stock/allocate/packages"), calls);
            calls.clear();
            assertThrows(BusinessException.class, () -> service.replaceRatios(new StockRatioDTO(42L, 9, true, List.of())));
            assertEquals(List.of(read, detail, "PUT /openapi/stock/allocate"), calls);
        } finally {
            RequestUtil.setOpenRouteVerifier(null);
            RequestUtil.setOpenAccount(null);
        }
    }
}
