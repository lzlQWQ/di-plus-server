package com.diluxue.diplus.boot.module.business.cutting.service;

import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingEntity;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.cutting.domain.vo.CuttingVO;
import com.diluxue.diplus.boot.module.business.cutting.domain.dto.CuttingDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsFields;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 核对裁剪件数、尾扎、异常卡与重复扫码。 */
class CuttingServiceTest {
    /** 不同配码按主键顺序加锁 -> 请求顺序不变 -> 排产与直接来源重复占用被拒。 */
    @Test
    void batchesLockDistinctLinesInOrder() throws Exception {
        // 验证大主键字符串及批量包装反序列化。
        var mapper = new ObjectMapper();
        var batch = mapper.readValue("""
                {"plans":[{"mpsLineId":"9007199254740993","quantity":3},{"mpsLineId":"2","quantity":1}]}
                """, CuttingDTO.Batch.class);
        // 服务内部排序不影响响应映射。
        assertEquals(2L, CuttingService.batchOrder(batch.plans()).getFirst().mpsLineId());
        assertEquals(9007199254740993L, batch.plans().getFirst().mpsLineId());
        // 同一制单配码行不能在一批中重复使用。
        var scheduled = mapper.readValue("{\"mpsLineId\":\"2\",\"scheduleId\":\"34\"}", CuttingDTO.class);
        assertThrows(BusinessException.class, () -> CuttingService.batchOrder(List.of(batch.plans().getLast(), scheduled)));
        assertThrows(BusinessException.class, () -> CuttingService.batchOrder(List.of(scheduled, mapper.readValue("{}", CuttingDTO.class))));
    }

    /** 反序列化边界拒绝小数件和小数版本。 */
    @Test
    void rejectsFractionalTicketInput() throws Exception {
        var mapper = new ObjectMapper();
        assertEquals(3, mapper.readValue("{\"splitQty\":\"3\"}", CuttingDTO.Action.class).splitQty());
        assertThrows(MismatchedInputException.class,
                () -> mapper.readValue("{\"splitQty\":1.4}", CuttingDTO.Action.class));
        assertThrows(MismatchedInputException.class,
                () -> mapper.readValue("{\"version\":2.3}", CuttingDTO.Action.class));
    }

    /** 实际输出注册 -> 计算、来源及工票状态不可作为修改字段。 */
    @Test
    void registersProjectionFieldsWithoutEscalatingAccess() {
        var fields = new FieldAccess(MpsFields.Edit.class, MpsFields.Create.class,
                CuttingVO.class, CuttingVO.Bundle.class, CuttingVO.Source.class, CuttingVO.Create.class,
                CuttingService.Ticket.class, CuttingService.Excess.class);
        assertTrue(fields.definition("cuttingPlanCreate", "actualQty").editable());
        assertTrue(fields.definition("cuttingPlan", "actualQty").editable());
        assertFalse(fields.definition("cuttingPlan", "ticketStatus").editable());
        assertFalse(fields.definition("cuttingPlan", "excessQty").editable());
        assertFalse(fields.definition("cuttingPlan", "mpsLineId").editable());
    }

    /** 明确无范围、本人部门不匹配和指定部门边界都在创建前核对。 */
    @Test
    void verifiesDepartmentBeforeOccupyingSource() {
        assertFalse(CuttingService.canCreate(new ResolvedDataScope(Kind.NONE, 1L, List.of()), 2L));
        assertFalse(CuttingService.canCreate(new ResolvedDataScope(Kind.DEPARTMENTS, 1L, List.of(3L)), 2L));
        assertFalse(CuttingService.canCreate(new ResolvedDataScope(Kind.SELF, 1L, List.of(), 3L), 2L));
        assertTrue(CuttingService.canCreate(new ResolvedDataScope(Kind.DEPARTMENTS, 1L, List.of(2L)), 2L));
        assertTrue(CuttingService.canCreate(new ResolvedDataScope(Kind.SELF, 1L, List.of(), 2L), 2L));
    }

    /** 按制单和排产各自占用的剩余量取较小值。 */
    @Test
    void quantityIsBoundedByBothSources() {
        var used = new CuttingEntity();
        used.setQuantity(4);
        used.setScheduleId(9L);
        var selected = new SupplyRecord();
        selected.id = 9L;
        selected.quantity = BigDecimal.TEN;
        assertEquals(6, CuttingService.available(BigDecimal.valueOf(13), selected, List.of(used)));
        selected.id = 10L;
        assertEquals(9, CuttingService.available(BigDecimal.valueOf(13), selected, List.of(used)));
        assertEquals(0, CuttingService.available(new BigDecimal("4.9"), null, List.of(used)));
    }

    /** 尾扎不能多发件数，错配和极端发号请求拒绝。 */
    @Test
    void bundleRemainderAndLimits() {
        var plan = new CuttingEntity();
        plan.setMarker("A");
        plan.setMarkerLength(new BigDecimal("2.300"));
        plan.setLayers(6);
        plan.setRatio(4);
        plan.setQuantity(20);
        assertThrows(BusinessException.class, () -> CuttingService.bundles(plan));
        plan.setActualQty(24);
        plan.setBundleSize(10);
        assertEquals(List.of(10, 10, 4), CuttingService.bundles(plan));
        plan.setBundleSize(8);
        assertEquals(List.of(8, 8, 8), CuttingService.bundles(plan));
        plan.setActualQty(25);
        assertThrows(BusinessException.class, () -> CuttingService.bundles(plan));
        plan.setLayers(10000);
        plan.setActualQty(40000);
        assertThrows(BusinessException.class, () -> CuttingService.bundles(plan));
    }

    /** 实裁按制单累计超量，只计入本次跨越额度的增量。 */
    @Test
    void confirmsOnlyActualExcessIncrement() {
        assertEquals(0, CuttingService.excessIncrement(BigDecimal.TEN, 6, 4));
        assertEquals(2, CuttingService.excessIncrement(BigDecimal.TEN, 6, 6));
        assertEquals(5, CuttingService.excessIncrement(BigDecimal.TEN, 12, 5));
        assertThrows(BusinessException.class, () -> CuttingService.excessIncrement(new BigDecimal("10.1"), 6, 6));
    }

    /** 正向、异常、反向和作废扫码覆盖同一状态机。 */
    @Test
    void cardLifecycleRejectsInvalidReplays() {
        assertEquals("SCANNED", CuttingService.nextState("READY", "scan"));
        assertEquals("READY", CuttingService.nextState("SCANNED", "unscan"));
        assertEquals("EXCEPTION", CuttingService.nextState("READY", "exception"));
        assertEquals("READY", CuttingService.nextState("EXCEPTION", "restore"));
        assertEquals("READY", CuttingService.nextState("READY", "split"));
        for (var status : List.of("SCANNED", "EXCEPTION", "VOID")) {
            assertThrows(BusinessException.class, () -> CuttingService.nextState(status, "scan"));
            assertThrows(BusinessException.class, () -> CuttingService.nextState(status, "split"));
        }
        assertThrows(BusinessException.class, () -> CuttingService.nextState("READY", "unscan"));
        assertThrows(BusinessException.class, () -> CuttingService.nextState("READY", "restore"));
    }
}
