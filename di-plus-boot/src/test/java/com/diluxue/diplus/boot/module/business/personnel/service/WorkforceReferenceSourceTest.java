package com.diluxue.diplus.boot.module.business.personnel.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.attendance.dao.AttendanceRecordDao;
import com.diluxue.diplus.boot.module.business.attendance.dao.AttendanceRuleDao;
import com.diluxue.diplus.boot.module.business.attendance.domain.entity.AttendanceRecordEntity;
import com.diluxue.diplus.boot.module.business.attendance.domain.entity.AttendanceRuleEntity;
import com.diluxue.diplus.boot.module.business.attendance.service.AttendanceRecordService;
import com.diluxue.diplus.boot.module.business.attendance.service.AttendanceRuleService;
import com.diluxue.diplus.boot.module.business.performance.dao.PerformanceAccountDao;
import com.diluxue.diplus.boot.module.business.performance.dao.PerformanceRuleDao;
import com.diluxue.diplus.boot.module.business.performance.domain.entity.PerformanceAccountEntity;
import com.diluxue.diplus.boot.module.business.performance.domain.entity.PerformanceRuleEntity;
import com.diluxue.diplus.boot.module.business.performance.service.PerformanceService;
import com.diluxue.diplus.boot.module.business.personnel.dao.CapacityDao;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeDao;
import com.diluxue.diplus.boot.module.business.personnel.dao.TeamDao;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.CapacityEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.TeamEntity;
import com.diluxue.diplus.boot.module.business.workpay.dao.WorkpayDao;
import com.diluxue.diplus.boot.module.business.workpay.domain.entity.WorkpayEntity;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static com.diluxue.diplus.boot.module.system.design.PageModule.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 按真实领域服务和数据范围生成只读查询，替代持久层，不读取实际考勤及工资。 */
class WorkforceReferenceSourceTest {
    private final FieldAccess fields = mock(FieldAccess.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final DataScopeOperations scopes = new DataScopeOperations(resolver);
    private final EmployeeDao employees = mock(EmployeeDao.class);
    private final TeamDao teams = mock(TeamDao.class);
    private final CapacityDao capacity = mock(CapacityDao.class);
    private final AttendanceRecordDao records = mock(AttendanceRecordDao.class);
    private final AttendanceRuleDao attendanceRules = mock(AttendanceRuleDao.class);
    private final PerformanceAccountDao accounts = mock(PerformanceAccountDao.class);
    private final PerformanceRuleDao performanceRules = mock(PerformanceRuleDao.class);
    private final WorkpayDao sheets = mock(WorkpayDao.class);
    private final UserPermission rights = new UserPermission();
    private WorkforceReferenceSource source;

    /** 只初始化主档列元数据，不构造连接池或容器。 */
    @BeforeAll
    static void metadata() {
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "workforceReference");
        for (Class<?> type : List.of(EmployeeEntity.class, TeamEntity.class, CapacityEntity.class,
                AttendanceRecordEntity.class, AttendanceRuleEntity.class, WorkpayEntity.class,
                PerformanceRuleEntity.class, PerformanceAccountEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) TableInfoHelper.initTableInfo(assistant, type);
        }
    }

    /** 由真实服务拼装范围条件，使用同一个非管理员授权上下文。 */
    @BeforeEach
    void setUp() {
        var people = new PersonnelService(employees, teams, capacity, scopes, resolver, fields, null, null, null, null, null);
        var rules = new AttendanceRuleService(null, fields, null, null, null);
        var attendance = new AttendanceRecordService(null, fields, null, null, people, rules, null, scopes, resolver, null, null);
        ReflectionTestUtils.setField(rules, "baseMapper", attendanceRules);
        ReflectionTestUtils.setField(attendance, "baseMapper", records);
        var performance = new PerformanceService(performanceRules, accounts, null, null, null, people, null, null,
                scopes, resolver, fields, null, null, null, null);
        var pay = new WorkpayService(sheets, null, null, null, null, null, null, null, people, fields, scopes,
                resolver, null, null, null, null);
        source = new WorkforceReferenceSource(people, attendance, rules, performance, pay);
        var user = new AdminRequestUser();
        user.setId(73L);
        user.setAdministratorFlag(false);
        RequestUtil.setRequestUser(user);
        rights.setPermissionList(new ArrayList<>(source.referenceModules().stream().map(PageModule::queryPermission).toList()));
        RequestUtil.setPermissionSource(() -> rights);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS,
                73L, List.of(923L)));
    }

    @AfterEach
    void clean() {
        RequestUtil.remove();
    }

    /** 检查固定投影、绑定候选键以及本人和部门的合并条件，防止改用裸主键读取。 */
    private static String assertQuery(LambdaQueryWrapper<?> query, String columns, boolean scoped, Long... ids) {
        assertEquals(columns, query.getSqlSelect().replace(" ", "").toLowerCase(Locale.ROOT));
        var sql = query.getSqlSegment().toLowerCase(Locale.ROOT);
        assertTrue(sql.contains("id in"), sql);
        assertTrue(query.getParamNameValuePairs().values().containsAll(List.of(ids)));
        if (scoped) {
            assertTrue(sql.contains("create_by") && sql.contains("department_id"), sql);
            assertTrue(query.getParamNameValuePairs().values().containsAll(List.of(73L, 923L)));
        }
        assertFalse(sql.contains("for update"));
        return sql;
    }

    @Test
    void exactModulesAndNoUnboundedReads() {
        for (Class<?> type : List.of(EmployeeEntity.class, TeamEntity.class, CapacityEntity.class,
                AttendanceRecordEntity.class, AttendanceRuleEntity.class, WorkpayEntity.class)) {
            assertNotNull(TableInfoHelper.getTableInfo(type).getLogicDeleteFieldInfo(), type.getSimpleName());
        }
        assertEquals(Set.of(attendanceRecord, attendanceRule, performanceAccount, performanceRule,
                personnelCapacity, personnelEmployee, personnelTeam, workpaySheet), source.referenceModules());
        for (var module : source.referenceModules()) {
            assertTrue(source.referenceIds(module, List.of()).isEmpty());
            assertThrows(BusinessException.class, () -> source.referenceIds(module, List.of(0L)));
            assertThrows(BusinessException.class, () -> source.referenceIds(module, Collections.nCopies(101, 1L)));
            var permissions = rights.getPermissionList();
            permissions.remove(module.queryPermission());
            assertThrows(BusinessException.class, () -> source.referenceIds(module, List.of(1L)));
            permissions.add(module.queryPermission());
        }
        assertThrows(BusinessException.class, () -> source.referenceIds(productItem, List.of(1L)));
        RequestUtil.remove();
        assertThrows(BusinessException.class, () -> source.referenceIds(personnelTeam, List.of(1L)));
        verifyNoInteractions(employees, teams, capacity, records, attendanceRules, accounts, performanceRules, sheets);
    }

    @Test
    void employeeAndTeamReferencesNeverUseNamesOrCurrentStatus() {
        var employee = new EmployeeEntity();
        employee.setId(3L);
        var team = new TeamEntity();
        team.setId(4L);
        team.setDisabled(true);
        when(employees.selectList(any())).thenAnswer(call -> {
            var sql = assertQuery(call.getArgument(0), "id", true, 3L, 4L);
            assertFalse(sql.contains("leave_date"));
            return List.of(employee);
        });
        when(teams.selectList(any())).thenAnswer(call -> {
            var sql = assertQuery(call.getArgument(0), "id", true, 3L, 4L);
            assertFalse(sql.contains("disabled"));
            return List.of(team);
        });
        assertEquals(List.of(3L), source.referenceIds(personnelEmployee, List.of(3L, 4L, 3L)));
        assertEquals(List.of(4L), source.referenceIds(personnelTeam, List.of(3L, 4L)));
        verify(resolver).resolve(DataScopeTypeEnum.PERSONNEL_EMPLOYEE);
        verify(resolver).resolve(DataScopeTypeEnum.PERSONNEL_TEAM);
    }

    /** 产线人时只查询已绑定的档案键，班组和日人力任一关键列撤权都不能恢复分项。 */
    @Test
    void scheduleHoursRequireBothSourcesAndVisibleComponents() {
        var people = new PersonnelService(employees, teams, capacity, scopes, resolver, fields, null, null, null, null, null);
        var first = new CapacityEntity();
        first.setId(11L);
        first.setTeamId(3L);
        var hidden = new CapacityEntity();
        hidden.setId(12L);
        hidden.setTeamId(4L);
        var team = new TeamEntity();
        team.setId(3L);
        when(capacity.selectList(any())).thenReturn(List.of(first, hidden));
        when(teams.selectList(any())).thenReturn(List.of(team));
        var ids = List.of(11L, 12L);
        assertEquals(List.of(11L), people.visibleScheduleCapacityIds(ids));
        for (var field : List.of("workDate", "teamId", "people", "hours", "extraPeople", "extraHours", "personHours")) {
            when(fields.canView("personnelCapacity", field)).thenReturn(false);
            assertTrue(people.visibleScheduleCapacityIds(ids).isEmpty());
            when(fields.canView("personnelCapacity", field)).thenReturn(true);
        }
        when(fields.canView("personnelTeam", "scheduled")).thenReturn(false);
        assertTrue(people.visibleScheduleCapacityIds(ids).isEmpty());
        verify(capacity).selectList(any());
        verify(teams).selectList(any());
    }

    @Test
    void capacityIntersectsTeamAndDayInTwoReads() {
        var first = new CapacityEntity();
        first.setId(11L);
        first.setTeamId(3L);
        var hidden = new CapacityEntity();
        hidden.setId(12L);
        hidden.setTeamId(4L);
        var other = new CapacityEntity();
        other.setId(13L);
        other.setTeamId(3L);
        var team = new TeamEntity();
        team.setId(3L);
        when(capacity.selectList(any())).thenAnswer(call -> {
            assertQuery(call.getArgument(0), "id,team_id", true, 11L, 12L, 13L);
            return List.of(first, hidden, other);
        });
        when(teams.selectList(any())).thenAnswer(call -> {
            assertQuery(call.getArgument(0), "id", true, 3L, 4L);
            return List.of(team);
        });
        assertEquals(List.of(13L, 11L), source.referenceIds(personnelCapacity, List.of(13L, 12L, 11L, 11L)));
        verify(capacity).selectList(any());
        verify(teams).selectList(any());
        verify(resolver).resolve(DataScopeTypeEnum.PERSONNEL_CAPACITY);
        verify(resolver).resolve(DataScopeTypeEnum.PERSONNEL_TEAM);
    }

    @Test
    void emptyInputStillChecksMandatoryUpstreamRights() {
        when(fields.canView("personnelCapacity", "teamId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> source.referenceIds(personnelCapacity, List.of()));
        when(fields.canView("workpaySheet", "employeeId")).thenReturn(false);
        assertThrows(BusinessException.class, () -> source.referenceIds(workpaySheet, List.of()));
        when(fields.canView("personnelEmployee", "name")).thenReturn(false);
        assertThrows(BusinessException.class, () -> source.referenceIds(attendanceRecord, List.of()));
        when(fields.canView("personnelEmployee", "name")).thenReturn(true);
        RequestUtil.setOpenAccount(73L);
        assertThrows(BusinessException.class, () -> source.referenceIds(attendanceRecord, List.of()));
        verifyNoInteractions(records, sheets, employees, teams, capacity);
    }

    @Test
    void attendanceAndPayrollUseVisibleEmployeeIdsOnly() {
        var employee = new EmployeeEntity();
        employee.setId(5L);
        var first = new AttendanceRecordEntity();
        first.setId(10L);
        first.setEmployeeId(5L);
        var second = new AttendanceRecordEntity();
        second.setId(20L);
        second.setEmployeeId(6L);
        var sheet = new WorkpayEntity();
        sheet.setId(10L);
        sheet.setEmployeeId(5L);
        var hidden = new WorkpayEntity();
        hidden.setId(20L);
        hidden.setEmployeeId(6L);
        hidden.setIncludeReward(true);
        when(employees.selectList(any())).thenAnswer(call -> {
            assertQuery(call.getArgument(0), "id", true, 5L, 6L);
            return List.of(employee);
        });
        when(records.selectList(any())).thenAnswer(call -> {
            assertQuery(call.getArgument(0), "id,employee_id", true, 10L, 20L);
            return List.of(first, second);
        });
        when(sheets.selectList(any())).thenAnswer(call -> {
            assertQuery(call.getArgument(0), "id,employee_id,include_reward", true, 10L, 20L);
            return List.of(sheet, hidden);
        });
        var granted = new ArrayList<String>();
        RequestUtil.setOpenAccount(73L);
        RequestUtil.setOpenRouteVerifier(granted::add);
        assertEquals(List.of(10L), source.referenceIds(attendanceRecord, List.of(10L, 20L)));
        assertEquals(List.of(10L), source.referenceIds(workpaySheet, List.of(10L, 20L)));
        assertEquals(List.of("GET /openapi/business/personnel/employees/{id}"), granted);
        verify(employees, times(2)).selectList(any());
        verify(records).selectList(any());
        verify(sheets).selectList(any());
        verify(resolver).resolve(DataScopeTypeEnum.ATTENDANCE_RECORD);
        verify(resolver).resolve(DataScopeTypeEnum.WORKPAY_SHEET);
        sheet.setIncludeReward(true);
        RequestUtil.setOpenRouteVerifier(key -> {
            assertEquals("GET /openapi/performance/account/page", key);
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        });
        assertThrows(BusinessException.class, () -> source.referenceIds(workpaySheet, List.of(10L, 20L)));
        RequestUtil.setOpenRouteVerifier(key -> when(fields.canView("workpaySheet", "employeeId")).thenReturn(false));
        assertThrows(BusinessException.class, () -> source.referenceIds(workpaySheet, List.of(10L, 20L)));
    }

    @Test
    void sharedRulesUseSeparateMasterKeys() {
        var attendance = new AttendanceRuleEntity();
        attendance.setId(2L);
        var performance = new PerformanceRuleEntity();
        performance.setId(3L);
        when(attendanceRules.selectList(any())).thenAnswer(call -> {
            assertQuery(call.getArgument(0), "id", false, 2L, 3L);
            return List.of(attendance);
        });
        when(performanceRules.selectList(any())).thenAnswer(call -> {
            assertQuery(call.getArgument(0), "id", false, 2L, 3L);
            return List.of(performance);
        });
        assertEquals(List.of(2L), source.referenceIds(attendanceRule, List.of(2L, 3L)));
        assertEquals(List.of(3L), source.referenceIds(performanceRule, List.of(2L, 3L)));
        verifyNoInteractions(resolver);
    }

    @Test
    void performanceUsesOriginalSourceFiltersAndExcludesVoidRows() {
        rights.getPermissionList().addAll(List.of("order:task:query", "order:productionorder:query", "product:item:query"));
        var row = new PerformanceAccountEntity();
        row.setId(5L);
        when(accounts.selectList(any())).thenAnswer(call -> {
            LambdaQueryWrapper<?> query = call.getArgument(0);
            var sql = assertQuery(query, "id", true, 5L, 6L);
            assertTrue(query.getParamNameValuePairs().containsValue("VOID"));
            for (var table : List.of("trade_order_task", "trade_order ", "personnel_employee", "product_item")) {
                assertTrue(sql.contains(table), sql);
            }
            return List.of(row);
        });
        assertEquals(List.of(5L), source.referenceIds(performanceAccount, List.of(5L, 6L)));
        verify(accounts).selectList(any());
        verify(resolver).resolve(DataScopeTypeEnum.PERFORMANCE_ACCOUNT);
    }

    @Test
    void missingLinkedApplicationRoutesRestrictPerformanceWithoutRevealingDetails() {
        RequestUtil.setOpenAccount(73L);
        RequestUtil.setOpenRouteVerifier(key -> { throw new BusinessException(UserErrorCode.NO_PERMISSION); });
        when(accounts.selectList(any())).thenAnswer(call -> {
            var sql = assertQuery(call.getArgument(0), "id", true, 7L);
            for (var field : List.of("task_id", "employee_id", "item_id", "tenure_years")) {
                assertTrue(sql.contains(field + " is null"), sql);
            }
            return List.of();
        });
        assertTrue(source.referenceIds(performanceAccount, List.of(7L)).isEmpty());
        verifyNoInteractions(employees, teams, sheets);
    }
}
