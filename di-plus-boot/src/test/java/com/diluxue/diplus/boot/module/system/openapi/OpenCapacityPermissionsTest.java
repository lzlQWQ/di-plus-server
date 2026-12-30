package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.personnel.dao.CapacityDao;
import com.diluxue.diplus.boot.module.business.personnel.dao.TeamDao;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityPlanDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.CapacityEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.TeamEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.CapacityVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.TeamVO;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.business.schedule.domain.dto.ScheduleTeamDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.SupplyFields;
import com.diluxue.diplus.boot.module.business.supply.service.ScheduleService;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 覆盖开放应用的上游接口白名单与逐接口字段交集，使用真实服务和字段引擎，持久层隔离。 */
class OpenCapacityPermissionsTest {
    private static final String TEAM = "GET /openapi/business/personnel/teams/{id}";
    private static final String DAYS = "GET /openapi/business/personnel/capacities/page";
    private static final String EDIT = "PUT /openapi/business/personnel/capacities";
    private static final String CAPACITY = "GET /openapi/production/schedule/capacities";
    private static final String WORKLOAD = "PUT /openapi/production/schedule/workloads";
    private static final LocalDate DATE = LocalDate.of(2027, 1, 4);
    private static final CapacityPlanDTO.Source DAY = new CapacityPlanDTO.Source(2L, 1);
    private static final CapacityPlanDTO.Apply APPLY = new CapacityPlanDTO.Apply(3L, 4, List.of(DAY));
    private static final ScheduleTeamDTO.Refresh REFRESH = new ScheduleTeamDTO.Refresh(3L, 4, 5L, 6L,
            BigDecimal.TEN, List.of(new ScheduleTeamDTO.Target(DAY, null, null)));

    private final FieldAccess fields = new FieldAccess(TeamVO.class, CapacityVO.class, SupplyFields.Schedule.class);
    private final TeamDao teams = mock(TeamDao.class);
    private final CapacityDao days = mock(CapacityDao.class);
    private final PersonnelService personnel = new PersonnelService(null, teams, days, null,
            mock(DataScopeResolver.class), fields, null, null, null, null, null);
    private final SupplyService supply = mock(SupplyService.class);
    private final ScheduleService schedule = new ScheduleService(supply, null, fields, null, null, null, null, personnel);
    private final List<OpenFields.Endpoint> grants = new ArrayList<>();
    private final List<String> checks = new ArrayList<>();

    /** 操作和基础字段已授权。仅应用接口白名单及针对各入口的收窄规则不同。 */
    @BeforeEach
    void bindApplication() {
        var user = new AdminRequestUser();
        user.setAdministratorFlag(false);
        user.setId(9L);
        var rights = new UserPermission();
        rights.setPermissionList(List.of("personnel:team:query", "personnel:capacity:query", "personnel:capacity:update",
                "personnel:capacity:applyStandards", "supply:schedule:query", "supply:schedule:capacityQuery",
                "supply:schedule:workload", "supply:schedule:capacityAdd", "supply:schedule:refreshTeam"));
        rights.setFieldPermissions(fields.catalog().stream().map(field -> new UserPermission.FieldGrant(
                field.resourceCode(), field.fieldCode(), true, field.editable())).toList());
        RequestUtil.setRequestUser(user);
        RequestUtil.setOpenAccount(9L);
        RequestUtil.setPermissionSource(() -> rights);
        // 按真实请求的逐入口收窄顺序执行，缺少授权行即拒绝。
        RequestUtil.setOpenRouteVerifier(route -> {
            checks.add(route);
            OpenIdentity.restrict(route, grants);
        });
    }

    /** 单项授权的规则不能放宽应用账号或前序接口权限。 */
    private void grant(String route, OpenFields.Scope... scopes) {
        var endpoint = new OpenFields.Endpoint();
        endpoint.setRoute(route);
        if (scopes.length > 0) {
            endpoint.setConfigured(true);
            endpoint.setFieldRules(new OpenFields.FieldRules(List.of(scopes)));
        }
        grants.add(endpoint);
    }

    @AfterEach
    void clearRequest() {
        RequestUtil.remove();
    }

    /** 即使账号拥有全部业务操作，缺普通单日查询和修改接口也不能借用批量入口。 */
    @Test
    void standardRequiresDayQueryAndEditRoutes() {
        grant(TEAM);
        var range = new CapacityPlanDTO(3L, DATE, DATE);
        assertThrows(BusinessException.class, () -> personnel.previewPlan(range, false));
        assertEquals(List.of(TEAM, DAYS), checks);
        grant(DAYS);
        assertThrows(BusinessException.class, () -> personnel.applyStandards(APPLY));
        assertEquals(EDIT, checks.getLast());
        verifyNoInteractions(teams, days);
    }

    /** 普通单日接口仅允许查看时，后续查询权不能恢复工时写入权。 */
    @Test
    void standardCannotRestoreEditRights() {
        grant(EDIT, new OpenFields.Scope("personnelCapacity",
                List.of("teamId", "workDate", "people", "hours", "extraPeople", "extraHours", "personHours"), List.of()));
        grant(TEAM);
        grant(DAYS);
        assertTrue(fields.canEdit("personnelCapacity", "hours"));
        assertThrows(BusinessException.class, () -> personnel.applyStandards(APPLY));
        assertEquals(List.of(EDIT, TEAM, DAYS), checks);
        assertTrue(fields.canView("personnelCapacity", "hours"));
        assertFalse(fields.canEdit("personnelCapacity", "hours"));
        verifyNoInteractions(teams, days);
    }

    /** 预览和写入分别确认读取产能、维护产线工时的应用授权。 */
    @Test
    void scheduleRequiresCapacityAndWorkloadRoutes() {
        var range = new ScheduleTeamDTO(3L, 5L, 6L, DATE, DATE);
        assertThrows(BusinessException.class, () -> schedule.previewTeam(range));
        assertEquals(List.of(CAPACITY), checks);
        grant(CAPACITY);
        assertThrows(BusinessException.class, () -> schedule.refreshTeam(REFRESH));
        assertEquals(List.of(CAPACITY, CAPACITY, WORKLOAD), checks);
        verifyNoInteractions(teams, days, supply);
    }

    /** 产能白名单屏蔽单件分钟，预览不能返回工时换算依据。 */
    @Test
    void scheduleRequiresAllTargetLaborFields() {
        grant(CAPACITY, new OpenFields.Scope("supplySchedule", List.of("factoryId", "lineId", "bizDate",
                "capacity", "occupied", "available", "workers", "shiftHours"), List.of()));
        assertTrue(fields.canView("supplySchedule", "minutesPerPiece"));
        var range = new ScheduleTeamDTO(3L, 5L, 6L, DATE, DATE);
        assertThrows(BusinessException.class, () -> schedule.previewTeam(range));
        assertFalse(fields.canView("supplySchedule", "minutesPerPiece"));
        verifyNoInteractions(teams, days, supply);
    }

    /** 即使联动入口和产能入口已获授权，读取日人力受限时也不能推算产量。 */
    @Test
    void scheduleRejectsHiddenSourceHoursBeforeLockingDays() {
        grant(CAPACITY);
        grant(WORKLOAD);
        grant(TEAM);
        grant(DAYS, new OpenFields.Scope("personnelCapacity",
                List.of("teamId", "workDate", "people", "hours", "extraPeople", "personHours"), List.of()));
        assertThrows(BusinessException.class, () -> schedule.refreshTeam(REFRESH));
        assertEquals(List.of(CAPACITY, WORKLOAD, TEAM, DAYS), checks);
        assertFalse(fields.canView("personnelCapacity", "extraHours"));
        verifyNoInteractions(teams, days);
    }

    /** 排程仅需当日保存值，即便看不到班组标准且无日人力修改权也可读取。 */
    @Test
    void scheduleReadsOnlySavedHours() {
        grant(TEAM, new OpenFields.Scope("personnelTeam", List.of("name", "scheduled", "disabled"), List.of()));
        grant(DAYS, new OpenFields.Scope("personnelCapacity",
                List.of("teamId", "workDate", "people", "hours", "extraPeople", "extraHours", "personHours"), List.of()));
        var team = new TeamEntity();
        team.setId(3L);
        team.setVersion(4);
        team.setScheduled(true);
        team.setDisabled(false);
        team.setHours(BigDecimal.TEN);
        var row = new CapacityEntity();
        row.setId(DAY.id());
        row.setTeamId(team.getId());
        row.setVersion(DAY.version());
        row.setWorkDate(DATE);
        row.setHours(BigDecimal.valueOf(8));
        when(teams.lock(anyList(), any())).thenReturn(List.of(team));
        when(days.lock(anyList(), any())).thenReturn(List.of(row));
        var source = personnel.lockScheduleDays(APPLY).getFirst();
        assertEquals(row.getHours(), source.hours());
        assertNull(source.teamHours());
        assertFalse(fields.canView("personnelTeam", "hours"));
        assertFalse(fields.canEdit("personnelCapacity", "hours"));
    }
}
