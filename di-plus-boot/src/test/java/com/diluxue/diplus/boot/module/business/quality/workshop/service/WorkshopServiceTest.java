package com.diluxue.diplus.boot.module.business.quality.workshop.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.quality.workshop.constant.WorkshopStatus;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.dto.WorkshopDTO;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.dto.WorkshopQueryDTO;
import com.diluxue.diplus.boot.module.business.quality.workshop.domain.entity.Workshop;
import com.diluxue.diplus.boot.module.business.quality.workshop.service.WorkshopService.Action;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 车间检验流程和分组核对。 */
class WorkshopServiceTest {
    /** 生成一条六件的任务 -> 用于验证派工来源。 */
    private Workshop row(String color, String size) {
        var row = new Workshop();
        row.mpsId = 8L;
        row.itemCode = "夏装";
        row.color = color;
        row.sizeName = size;
        row.inspectionQty = BigDecimal.valueOf(6);
        row.repairedQty = BigDecimal.ZERO;
        row.status = WorkshopStatus.DRAFT.name();
        return row;
    }

    /** 首批修复 -> 拒绝重复、超量及错误来源 -> 末批才可交接，原不良不减少。 */
    @Test
    void repairProgressRequiresMatchingTotals() {
        // 六件中三件不良，首次只修好一件。
        var row = row("蓝", "S");
        row.status = WorkshopStatus.RESULT.name();
        row.dispatchId = 10L;
        row.badQty = BigDecimal.valueOf(3);
        WorkshopService.applyRepair(row, 10L, row.badQty, null, BigDecimal.ONE);
        assertFalse(WorkshopService.ready(row));
        assertThrows(BusinessException.class, () -> WorkshopService.next(row, Action.reverse));
        // 错误的历史基数、派工来源或进度都不得覆盖第一次结果。
        assertThrows(BusinessException.class, () -> WorkshopService.applyRepair(row, 10L, row.badQty, null, BigDecimal.ONE));
        assertThrows(BusinessException.class, () -> WorkshopService.applyRepair(row, 11L, row.badQty, BigDecimal.ONE, row.badQty));
        assertThrows(BusinessException.class, () -> WorkshopService.applyRepair(row, 10L, row.badQty, BigDecimal.ONE, BigDecimal.TEN));
        assertThrows(BusinessException.class, () -> WorkshopService.applyRepair(row, 10L, BigDecimal.TEN, BigDecimal.ONE, row.badQty));
        assertEquals(BigDecimal.ONE, row.repairedQty);
        // 第二批全部修复后原不良不变，累计返修达到计划。
        WorkshopService.applyRepair(row, 10L, row.badQty, row.repairedQty, BigDecimal.valueOf(3));
        assertEquals(BigDecimal.valueOf(3), row.badQty);
        assertTrue(WorkshopService.ready(row));
    }

    /** 校验负数、超量及漏填说明 -> 核对合格数量。 */
    @Test
    void confirmsOnlyMeasuredPieces() {
        var row = row("蓝", "S");
        for (int bad : List.of(-1, 7, 2)) {
            var invalid = new WorkshopDTO.Transition(1L, 2, BigDecimal.valueOf(bad), bad == 2 ? "  " : "跳线",null,null);
            assertThrows(BusinessException.class, () -> WorkshopService.confirm(row, invalid));
        }
        WorkshopService.confirm(row, new WorkshopDTO.Transition(1L, 2, BigDecimal.valueOf(2), "跳线",null,null));
        assertEquals(BigDecimal.valueOf(4), row.acceptedQty);
    }

    /** 委派 -> 确认 -> 出结果 -> 修复完成前不允许交接计件，之后不允许撤回。 */
    @Test
    void supportsRepairWithoutDoubleCounting() {
        var row = row("蓝", "M");
        assertThrows(BusinessException.class, () -> WorkshopService.next(row, Action.result));
        row.status = WorkshopService.next(row, Action.assign).name();
        assertEquals(WorkshopStatus.DRAFT, WorkshopService.next(row, Action.reverse));
        row.status = WorkshopService.next(row, Action.confirm).name();
        assertEquals(WorkshopStatus.ASSIGNED, WorkshopService.next(row, Action.reverse));
        WorkshopService.confirm(row, new WorkshopDTO.Transition(1L, 1, BigDecimal.ONE, "破损",null,null));
        row.status = WorkshopService.next(row, Action.result).name();
        assertFalse(WorkshopService.ready(row));
        assertEquals(WorkshopStatus.CONFIRMED, WorkshopService.next(row, Action.reverse));
        row.repairedQty = BigDecimal.ONE;
        assertTrue(WorkshopService.ready(row));
        assertEquals(row.inspectionQty, row.acceptedQty.add(row.repairedQty));
        assertEquals(BigDecimal.ONE, row.badQty);
        assertThrows(BusinessException.class, () -> WorkshopService.next(row, Action.reverse));
        assertThrows(BusinessException.class, () -> WorkshopService.next(row, Action.result));
    }

    /** 按制单聚合 -> 款色分离 -> 尺码维度保留两种规格。 */
    @Test
    void drillsByOrderStyleColorAndSize() {
        var docs = List.of(row("蓝","S"),row("蓝","M"),row("白","M"));
        for (var doc : docs) WorkshopService.confirm(doc, new WorkshopDTO.Transition(1L,1,BigDecimal.ZERO,null,null,null));
        var query = new WorkshopQueryDTO();
        var total = WorkshopService.group(docs,query);
        assertEquals(1,total.size());
        assertEquals(BigDecimal.valueOf(18),total.iterator().next().acceptedQty);
        query.setMpsId(8L);
        assertEquals(2, WorkshopService.group(docs,query).size());
        query.setItemCode("夏装");
        query.setColor("蓝");
        assertEquals(2, WorkshopService.group(docs.subList(0,2),query).size());
    }

    /** 三阶段文件引用校验 -> 拒绝重复、溢出及超量文件。 */
    @Test
    void validatesIndependentImageKeys() {
        assertEquals(List.of(8L, 3L), WorkshopService.imageIds("8,3"));
        for (String invalid : List.of("0","01","2,2","1,,2","9223372036854775808","1,2,3,4,5,6,7,8,9,10")) {
            assertThrows(BusinessException.class, () -> WorkshopService.imageIds(invalid));
        }
    }

    /** 作废后不得重复办理。 */
    @Test
    void voidIsTerminal() {
        var row = row("蓝","M");
        row.status = WorkshopService.next(row, Action.cancel).name();
        for (var action : Action.values()) assertThrows(BusinessException.class, () -> WorkshopService.next(row, action));
    }
}
