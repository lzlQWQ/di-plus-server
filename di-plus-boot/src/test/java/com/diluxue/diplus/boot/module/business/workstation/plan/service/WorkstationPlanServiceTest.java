package com.diluxue.diplus.boot.module.business.workstation.plan.service;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsStep;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.workstation.plan.dao.WorkstationLineDao;
import com.diluxue.diplus.boot.module.business.workstation.plan.dao.WorkstationPlanDao;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.dto.WorkstationPlanUpdateDTO;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationLineEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.entity.WorkstationPlanEntity;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo.WorkstationPlanExcelVO;
import com.diluxue.diplus.boot.module.business.workstation.plan.domain.vo.WorkstationPlanVO;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 边界均使用独立的内存输入或替身，不能查询真实人员、制单、设备和派工。
 * @author DiPlus
 * @since 2026/12/31
 */
class WorkstationPlanServiceTest {
    /** 构造不同方案下可复用的真实分配键。 */
    private static WorkstationLineEntity row(Long stepId, Long employeeId, Long equipmentId) {
        var line = new WorkstationLineEntity();
        line.setStepId(stepId);
        line.setEmployeeId(employeeId);
        line.setEquipmentId(equipmentId);
        line.setBorrowed(false);
        return line;
    }

    /** 区分制单工序行和工序档案。 */
    private static MpsStep step(Long id, Long operationId) {
        var result = new MpsStep();
        result.id = id;
        result.operationId = operationId;
        return result;
    }

    /** 分配和方案主档分别按静态字段登记，导出不额外获得来源权。 */
    @Test
    void registerOnlyWritableFields() {
        var registry = new FieldAccess(WorkstationPlanVO.View.class, WorkstationPlanVO.Create.class,
                WorkstationPlanExcelVO.class, WorkstationPlanExcelVO.Line.class);
        for (var key : List.of("mode", "mpsId", "teamId", "groupId")) {
            assertTrue(registry.definition("workstationPlanCreate", key).editable());
            assertFalse(registry.definition("workstationPlan", key).editable());
        }
        for (var key : List.of("number", "status", "approvedTime", "createTime", "updateTime")) {
            assertFalse(registry.definition("workstationPlan", key).editable());
        }
        for (var key : List.of("lines", "stepId", "employeeId", "equipmentId", "stationNo", "borrowed", "lineRemark")) {
            assertTrue(registry.definition("workstationPlan", key).editable());
        }
    }

    /** 一人多工序、同工序多人均可，重复分配同一资源拒绝。 */
    @Test
    void uniquePerStepAndResource() {
        var first = row(11L, 1L, null);
        assertDoesNotThrow(() -> WorkstationPlanService.unique(List.of(first, row(12L, 1L, null), row(11L, 2L, null))));
        assertThrows(BusinessException.class, () -> WorkstationPlanService.unique(List.of(first, row(11L, 1L, null))));
        assertThrows(BusinessException.class, () -> WorkstationPlanService.unique(List.of(row(11L, null, 2L), row(11L, null, 2L))));
    }

    /** 复制按工序档案唯一映射，绝不以工序名称或出现次序猜测。 */
    @Test
    void copyMappingAndAppend() {
        var a = row(11L, 1L, null);
        var b = row(11L, 2L, null);
        b.setBorrowed(true);
        var from = Map.of(11L, step(11L, 41L), 12L, step(12L, 42L));
        var to = Map.of(21L, step(21L, 41L));
        var result = WorkstationPlanService.mapped(List.of(a, b, row(12L, 1L, null)), from, to);
        assertEquals(2, result.size());
        assertEquals(21L, result.getFirst().stepId());
        assertTrue(result.getLast().borrowed());
        var append = WorkstationPlanService.additions(result, List.of(row(21L, 1L, null)));
        assertEquals(List.of(result.getLast()), append);
        assertThrows(BusinessException.class, () -> WorkstationPlanService.additions(result, List.of(row(21L, 1L, null), row(21L, 2L, null))));
        assertThrows(BusinessException.class, () -> WorkstationPlanService.mapped(List.of(a), from, Map.of()));
        assertThrows(BusinessException.class, () -> WorkstationPlanService.mapped(List.of(a), from,
                Map.of(21L, step(21L, 41L), 22L, step(22L, 41L))));
        assertThrows(BusinessException.class, () -> WorkstationPlanService.mapped(List.of(a),
                Map.of(11L, step(11L, 41L), 12L, step(12L, 41L)), to));
    }

    /** 漏交、重复、移除并保留同一行及外单主键都不得保存。 */
    @Test
    void completeRemovalContract() {
        var dto = new WorkstationPlanUpdateDTO();
        var line = new WorkstationPlanUpdateDTO.Line();
        line.setId(1L);
        var stored = Set.of(1L, 2L);
        dto.setLines(List.of(line));
        assertThrows(BusinessException.class, () -> WorkstationPlanService.removals(dto, stored));
        dto.setRemovedIds(List.of(2L));
        assertEquals(Set.of(2L), WorkstationPlanService.removals(dto, stored));
        for (var removed : List.of(List.of(1L), List.of(3L), List.of(2L, 2L))) {
            dto.setRemovedIds(removed);
            assertThrows(BusinessException.class, () -> WorkstationPlanService.removals(dto, stored));
        }
        dto.setRemovedIds(List.of(2L));
        dto.setLines(List.of(line, line));
        assertThrows(BusinessException.class, () -> WorkstationPlanService.removals(dto, stored));
    }

    /** 组合派工既核对员工又核对工序行，不能借用其他机台方案。 */
    @Test
    void dispatchMustMatch() {
        var staff = row(11L, 44L, null);
        var machine = row(11L, null, 55L);
        assertDoesNotThrow(() -> WorkstationDispatchService.match(staff, null, 44L));
        assertDoesNotThrow(() -> WorkstationDispatchService.match(staff, machine, 44L));
        assertThrows(BusinessException.class, () -> WorkstationDispatchService.match(staff, machine, 45L));
        assertThrows(BusinessException.class, () -> WorkstationDispatchService.match(staff, staff, 44L));
        assertThrows(BusinessException.class, () -> WorkstationDispatchService.match(staff, row(12L, null, 55L), 44L));
    }

    /** 已审版本过期或存在下游派工时不得撤销。 */
    @Test
    void revokeBlockedByAnyLiveDispatch() {
        var user = mock(RequestUser.class);
        var rights = new UserPermission();
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> rights);
        var plans = mock(WorkstationPlanDao.class);
        var reader = mock(WorkstationPlanReader.class);
        var sources = mock(WorkstationSources.class);
        var service = new WorkstationPlanService(plans, mock(WorkstationLineDao.class), reader, sources, mock(BizNoUtil.class),
                mock(PageDesignService.class), mock(DataScopeResolver.class), mock(DataScopeOperations.class));
        var doc = new WorkstationPlanEntity();
        doc.setId(100L);
        doc.setVersion(2);
        doc.setStatus("APPROVED");
        doc.setMpsId(110L);
        var order = new MpsOrder();
        order.id = 110L;
        var now = new WorkstationPlanUpdateDTO.Action(100L, 2);
        rights.setPermissionList(List.of("workstation:plan:query", "workstation:plan:update"));
        assertThrows(BusinessException.class, () -> service.unapprove(now));
        verifyNoInteractions(reader);
        rights.setPermissionList(List.of("workstation:plan:query", "workstation:plan:unapprove"));
        when(reader.get(eq(100L), anyBoolean())).thenReturn(doc);
        when(sources.order(110L, true, false)).thenReturn(order);
        when(reader.lines(100L, true)).thenReturn(List.of(row(11L, 1L, null)));
        when(plans.activeDispatch(100L)).thenReturn(999L);
        assertThrows(BusinessException.class, () -> service.unapprove(new WorkstationPlanUpdateDTO.Action(100L, 1)));
        verify(plans, never()).activeDispatch(anyLong());
        assertThrows(BusinessException.class, () -> service.unapprove(now));
        verify(plans).activeDispatch(100L);
        verify(plans, never()).update(any(WorkstationPlanEntity.class), any());
        assertEquals("APPROVED", doc.getStatus());
    }

    /** 清理独立请求授权。 */
    @AfterEach
    void release() {
        RequestUtil.remove();
    }
}
