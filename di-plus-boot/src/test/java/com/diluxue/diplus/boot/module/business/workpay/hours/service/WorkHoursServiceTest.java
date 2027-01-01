package com.diluxue.diplus.boot.module.business.workpay.hours.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingEntity;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import com.diluxue.diplus.boot.module.business.dispatch.service.DispatchService;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsStepDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsStep;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.workpay.dao.WorkpayItemDao;
import com.diluxue.diplus.boot.module.business.workpay.hours.dao.WorkHoursDao;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.dto.WorkHoursUpdateDTO;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.entity.WorkHoursEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 用内存数据模拟人员和计划锁，不启动站点或连接数据库。 */
class WorkHoursServiceTest {

    private final WorkHoursDao hours = mock(WorkHoursDao.class);
    private final WorkpayItemDao wages = mock(WorkpayItemDao.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final PersonnelService staff = mock(PersonnelService.class);
    private final CuttingService cutting = mock(CuttingService.class);
    private final DispatchService dispatch = mock(DispatchService.class);
    private final MpsService mps = mock(MpsService.class);
    private final MpsStepDao steps = mock(MpsStepDao.class);
    private final ProcessOperationDao operations = mock(ProcessOperationDao.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final UserPermission rights = new UserPermission();
    private final WorkHoursSources sources = new WorkHoursSources(hours, fields, cutting, dispatch, staff, mps, steps, operations);
    private final WorkHoursService service = new WorkHoursService(hours, sources, wages, staff, null, null, null,
            fields, new DataScopeOperations(resolver), resolver);

    /** 每个工作线程单独绑定普通会话。 */
    private void session() {
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> rights);
    }

    /** 不借管理员放行，按每项权限检查。 */
    @BeforeEach void setup() {
        for (var type : List.of(WorkHoursEntity.class, ProcessOperationEntity.class, MpsStep.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            }
        }
        rights.setPermissionList(List.of("workpay:hours:query", "workpay:hours:unfinance", "personnel:employee:query"));
        session();
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 9L, List.of(), 4L));
        when(staff.visibleEmployeeIds()).thenReturn(List.of(5L));
        when(staff.lockHistoricalEmployeeNames(List.of(5L))).thenReturn(Map.of(5L, "示例"));
        when(staff.lockEmployeeNamesOn(List.of(5L), LocalDate.of(2026, 12, 8))).thenReturn(Map.of(5L, "示例"));
    }

    /** 受限身份不能残留到下一用例。 */
    @AfterEach void clear() {
        RequestUtil.remove();
    }

    /** 构造当前员工的已财核工单。 */
    private static WorkHoursEntity row() {
        var result = new WorkHoursEntity();
        result.setId(40L);
        result.setVersion(2);
        result.setStatus("FINANCED");
        result.setWorkDate(LocalDate.of(2026, 12, 8));
        result.setEmployeeId(5L);
        result.setPrice(new BigDecimal("12"));
        result.setHours(BigDecimal.ONE);
        result.setAmount(new BigDecimal("12.00"));
        return result;
    }

    /** 旧工资手填、有效月结和占用均能阻断各自的冲突动作，离职人员仍走原历史范围。 */
    @Test void refuseManualPayAndPostedOrClaimedReversal() {
        when(hours.manual(5L, "2026-12")).thenReturn(true);
        assertThrows(BusinessException.class, () -> sources.lockEmployee(row(), false));
        when(hours.posted(5L, "2026-12")).thenReturn(true, false);
        var action = new WorkHoursUpdateDTO.Action();
        action.setId(40L);
        action.setVersion(2);
        when(hours.selectOne(any())).thenReturn(row());
        assertThrows(BusinessException.class, () -> service.transition(action, "unfinance"));
        verifyNoInteractions(wages);
        when(wages.occupied("TIMED", 40L)).thenReturn(71L);
        assertThrows(BusinessException.class, () -> service.transition(action, "unfinance"));
        verify(wages).occupied("TIMED", 40L);
        verify(staff, times(2)).lockHistoricalEmployeeNames(List.of(5L));
        verify(hours, never()).update(any(WorkHoursEntity.class), any());
        // 工资作废释放占用后才准撤销财核。
        when(wages.occupied("TIMED", 40L)).thenReturn(null);
        when(hours.update(any(WorkHoursEntity.class), any())).thenReturn(1);
        service.transition(action, "unfinance");
        verify(hours).update(any(WorkHoursEntity.class), any());
    }

    /** 转入须另有独立授予，财核后仍核验来源员工、月份、价格字段和上游可见范围。 */
    @Test void employeeMonthAndFieldGrantsCannotBeBypassed() {
        assertThrows(BusinessException.class, service::requireTransfer);
        var query = sources.limit(Wrappers.lambdaQuery(WorkHoursEntity.class));
        assertTrue(query.getSqlSegment().contains("employee_id"));
        assertTrue(query.getSqlSegment().contains("plan_id IS NULL"));
        verifyNoInteractions(cutting, dispatch);
        when(hours.selectOne(any())).thenReturn(row());
        assertThrows(BusinessException.class, () -> service.paySource(40L, 6L, "2026-12", true));
        assertThrows(BusinessException.class, () -> service.paySource(40L, 5L, "2026-11", true));
        assertEquals(40L, service.paySource(40L, 5L, "2026-12", true).getId());
        when(fields.canView("workHours", "price")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.paySource(40L, 5L, "2026-12", false));
        assertTrue(service.paySources(List.of(40L), true).isEmpty());
    }

    /** 月结前确认所有当月工作已接收，并覆盖派工和质检的两个计件入口。 */
    @Test void blockUnsettledAndDuplicatePieceSources() {
        when(hours.unsettled(5L, LocalDate.of(2028, 2, 1), LocalDate.of(2028, 2, 29), 99L)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.requireSettled(5L, "2028-02", 99L));
        when(hours.timed(12L, false)).thenReturn(true);
        when(hours.timed(25L, true)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.requirePieceFree(12L, false));
        assertThrows(BusinessException.class, () -> service.requirePieceFree(25L, true));
        service.requirePieceFree(25L, false);
        when(hours.exists(any())).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.requireProductionFree(50L, true));
        assertThrows(BusinessException.class, () -> service.requireProductionFree(12L, false));
        assertThrows(BusinessException.class, () -> service.requireManualFree(5L, "2026-12"));
    }

    /** 两位员工同时登记同一工序。模拟事务结束释放计划锁，后到者必须读到先到者的占用。 */
    @Test void sharedPlanLockPreventsParallelOverbooking() throws Exception {
        rights.setPermissionList(List.of("workpay:hours:query", "cutting:plan:query", "mps:order:query", "process:operation:query"));
        when(mps.authorized(anyString())).thenReturn(true);
        var step = new MpsStep();
        step.operationName = "整烫";
        when(steps.selectList(any())).thenReturn(List.of(step));
        when(operations.selectOne(any())).thenReturn(new ProcessOperationEntity());
        var plan = new CuttingEntity();
        plan.setId(300L);
        plan.setNumber("DEMO");
        plan.setMpsId(100L);
        plan.setQuantity(10);
        plan.setActualQty(10);
        var mutex = new ReentrantLock();
        var arrivals = new CountDownLatch(2);
        var saved = new CopyOnWriteArrayList<WorkHoursEntity>();
        when(cutting.lockTimingPlan(300L, null)).thenAnswer(call -> {
            // 两次登记都明确经过计划级锁，不能仅靠同员工锁串行。
            arrivals.countDown();
            assertTrue(arrivals.await(5, TimeUnit.SECONDS));
            assertTrue(mutex.tryLock(5, TimeUnit.SECONDS));
            return plan;
        });
        when(hours.selectList(any())).thenAnswer(call -> {
            assertTrue(mutex.isHeldByCurrentThread());
            String filter = ((com.baomidou.mybatisplus.core.conditions.Wrapper<?>) call.getArgument(0)).getSqlSegment();
            assertTrue(filter.contains("plan_id") && filter.contains("operation_id"));
            assertFalse(filter.contains("department_id") || filter.contains("employee_id"));
            return List.copyOf(saved);
        });
        try (var pool = Executors.newFixedThreadPool(2)) {
            var attempts = List.of(5L, 6L).stream().map(employee -> pool.submit(() -> {
                session();
                try {
                    var work = row();
                    work.setId(null);
                    work.setEmployeeId(employee);
                    work.setPlanId(300L);
                    work.setOperationId(71L);
                    work.setQuantity(6);
                    sources.production(work, true);
                    saved.add(work);
                    return true;
                } catch (BusinessException unavailable) {
                    return false;
                } finally {
                    if (mutex.isHeldByCurrentThread()) mutex.unlock();
                    RequestUtil.remove();
                }
            })).toList();
            assertNotEquals(attempts.get(0).get(12, TimeUnit.SECONDS), attempts.get(1).get(12, TimeUnit.SECONDS));
        }
        assertEquals(1, saved.size());
        assertEquals(6, saved.getFirst().getQuantity());
        verify(cutting, times(2)).lockTimingPlan(300L, null);
        verify(hours, times(2)).selectList(any());
    }
}
