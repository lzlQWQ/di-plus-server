package com.diluxue.diplus.boot.module.business.personnel.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.personnel.dao.CapacityDao;
import com.diluxue.diplus.boot.module.business.personnel.dao.TeamDao;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityPlanDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.TeamEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.CapacityPlanVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityAddDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityUpdateDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeAddDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeUpdateDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.TeamAddDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.TeamUpdateDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.CapacityEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.CapacityVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeVO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.TeamVO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

/** 员工授权、来源时点、排名与产能边界。 */
class PersonnelServiceTest {
    /** 旧功能及字段均已授权时，缺一项新增操作仍不得预览、锁定或写入。 */
    @Test
    void oldRightsDoNotGrantNewActions() {
        // 普通账号只有旧的查询、单日编辑及工时维护权。
        var user = mock(RequestUser.class);
        var grants = new UserPermission();
        grants.setPermissionList(List.of("personnel:capacity:query", "personnel:capacity:update", "personnel:team:query",
                "supply:schedule:query", "supply:schedule:capacityQuery", "supply:schedule:workload", "supply:schedule:capacityAdd"));
        var fields = mock(FieldAccess.class);
        var teams = mock(TeamDao.class);
        var days = mock(CapacityDao.class);
        var service = new PersonnelService(null, teams, days, null, null, fields, null, null, null, null, null);
        var start = LocalDate.of(2026, 12, 30);
        var range = new CapacityPlanDTO(3L, start, start);
        var apply = new CapacityPlanDTO.Apply(3L, 4, List.of(new CapacityPlanDTO.Source(2L, 1)));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> grants);
        try {
            assertThrows(BusinessException.class, () -> service.previewPlan(range, false));
            assertThrows(BusinessException.class, () -> service.previewPlan(range, true));
            assertThrows(BusinessException.class, () -> service.applyStandards(apply));
            assertThrows(BusinessException.class, () -> service.lockScheduleDays(apply));
            verifyNoInteractions(teams, days);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 留空继承，手工同值也固定，未提交字段不能误改来源。 */
    @Test
    void standardOriginRequiresExplicitEdit() {
        // 旧档即使同值也按手工保护，明确清空才重新加入继承。
        var old = new CapacityEntity();
        old.setHours(BigDecimal.TEN);
        assertTrue(PersonnelService.inheritedHours(null, false, null));
        assertFalse(PersonnelService.inheritedHours(null, false, old.getHours()));
        assertFalse(PersonnelService.inheritedHours(old, false, null));
        assertTrue(PersonnelService.inheritedHours(old, true, null));
        old.setInheritHours(true);
        assertTrue(PersonnelService.inheritedHours(old, false, old.getHours()));
        assertFalse(PersonnelService.inheritedHours(old, true, old.getHours()));
        assertFalse(PersonnelService.inheritedHours(old, true, BigDecimal.ZERO));
    }

    /** 只更新每人工时与合计，保留加班、人数、目标与备注，拒绝超时和手工来源。 */
    @Test
    void inheritancePreservesDailyAdjustmentsAndManualHours() {
        // 新标准为 7.5 小时，十人另加班 45 分钟。
        var team = new TeamEntity();
        team.setHours(new BigDecimal("7.50"));
        var old = new CapacityEntity();
        old.setPeople(8);
        old.setExtraPeople(2);
        old.setExtraHours(new BigDecimal("0.75"));
        old.setHours(new BigDecimal("8"));
        old.setTargetQty(21);
        old.setRemark("保留");
        assertThrows(BusinessException.class, () -> PersonnelService.inherit(old, team));
        old.setInheritHours(false);
        assertThrows(BusinessException.class, () -> PersonnelService.inherit(old, team));
        old.setInheritHours(true);
        var row = PersonnelService.inherit(old, team);
        assertEquals(new BigDecimal("82.50"), row.getPersonHours());
        assertEquals(new BigDecimal("8"), old.getHours());
        assertEquals(2, row.getExtraPeople());
        assertEquals(21, row.getTargetQty());
        assertEquals("保留", row.getRemark());
        team.setHours(new BigDecimal("24"));
        assertThrows(BusinessException.class, () -> PersonnelService.inherit(old, team));
    }

    /** 日人力和班组标准分别随本域字段授权，来源标记无独立默认权限。 */
    @Test
    void previewFieldsUseOriginalGrants() {
        // 验证正式字段目录在两种授权之间切换。
        var json = new ObjectMapper().registerModule(MvcConfig.fieldAccess().jacksonModule());
        var row = new CapacityPlanVO(1L, 1, 3, null, 8, BigDecimal.ONE, true, 0,
                BigDecimal.ZERO, BigDecimal.TEN, BigDecimal.TEN);
        var grants = new UserPermission();
        try {
            RequestUtil.setPermissionSource(() -> grants);
            grants.setFieldPermissions(List.of(new UserPermission.FieldGrant("personnelCapacity", "hours", true, false)));
            var first = json.valueToTree(row);
            assertTrue(first.has("hours") && first.has("inheritHours"));
            assertFalse(first.has("teamHours") || first.has("personHours"));
            grants.setFieldPermissions(List.of(new UserPermission.FieldGrant("personnelTeam", "hours", true, false)));
            var second = json.valueToTree(row);
            assertTrue(second.has("teamHours"));
            assertFalse(second.has("hours") || second.has("inheritHours"));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 范围、班组和版本变更任一失败都在写入前拒绝，排程读权不要求工时修改权。 */
    @Test
    void lockRevalidatesVersionAndTeam() {
        // 模拟已获授权的查询身份，不绑定任何真实数据。
        var fields = mock(FieldAccess.class);
        var user = mock(RequestUser.class);
        var teams = mock(TeamDao.class);
        var days = mock(CapacityDao.class);
        var resolver = mock(DataScopeResolver.class);
        var service = new PersonnelService(null, teams, days, null, resolver, fields, null, null, null, null, null);
        var key = new CapacityPlanDTO.Source(2L, 1);
        var selection = new CapacityPlanDTO.Apply(3L, 4, List.of(key));
        var team = new TeamEntity();
        team.setId(3L);
        team.setVersion(4);
        team.setDisabled(false);
        team.setScheduled(true);
        var day = new CapacityEntity();
        day.setId(2L);
        day.setWorkDate(LocalDate.of(2026, 12, 30));
        day.setTeamId(3L);
        day.setVersion(1);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        try {
            // 没有字段权时不得访问来源。
            assertThrows(BusinessException.class, () -> service.lockScheduleDays(selection));
            verifyNoInteractions(teams, days);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            assertThrows(BusinessException.class, () -> service.lockScheduleDays(new CapacityPlanDTO.Apply(3L, 4, List.of(key, key))));
            assertThrows(BusinessException.class, () -> service.lockScheduleDays(selection));
            when(days.lock(anyList(), any())).thenReturn(List.of(day));
            when(teams.lock(anyList(), any())).thenReturn(List.of(team));
            assertEquals(2L, service.lockScheduleDays(selection).getFirst().id());
            verify(fields, never()).requireEdit(anyString(), anyString());
            team.setScheduled(false);
            assertThrows(BusinessException.class, () -> service.lockScheduleDays(selection));
            team.setScheduled(true);
            team.setVersion(5);
            assertThrows(BusinessException.class, () -> service.lockScheduleDays(selection));
            team.setVersion(4);
            day.setVersion(2);
            assertThrows(BusinessException.class, () -> service.lockScheduleDays(selection));
            day.setVersion(1);
            day.setTeamId(9L);
            assertThrows(BusinessException.class, () -> service.lockScheduleDays(selection));
            day.setTeamId(3L);
            team.setDisabled(true);
            assertThrows(BusinessException.class, () -> service.lockScheduleDays(selection));
            when(fields.canView("personnelCapacity", "extraHours")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.applyStandards(selection));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 加载三张档案真实 XML -> 逐种范围生成参数化锁定语句，不连接数据库。 */
    @Test
    void scopedLocks() throws Exception {
        // 对三类记录的每个范围分支验证是否错误放宽查询。
        for (var name : List.of("Employee", "Team", "Capacity")) {
            // 隔离解析，避免其他模块的映射影响本测试。
            var config = new Configuration();
            var path = "mapper/business/personnel/" + name + "Dao.xml";
            try (var source = getClass().getClassLoader().getResourceAsStream(path)) {
                new XMLMapperBuilder(source, config, path, config.getSqlFragments()).parse();
            }
            // 主键、范围都必须经参数绑定。
            var lock = config.getMappedStatement("com.diluxue.diplus.boot.module.business.personnel.dao." + name + "Dao.lock");
            for (var kind : List.of(ResolvedDataScope.Kind.ALL, ResolvedDataScope.Kind.NONE,
                    ResolvedDataScope.Kind.SELF, ResolvedDataScope.Kind.DEPARTMENTS, ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS)) {
                // 混合范围中的 OR 必须位于 AND 括号内，防止本人记录绕开已删和主键条件。
                boolean departments = kind == ResolvedDataScope.Kind.DEPARTMENTS || kind == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS;
                var scope = new ResolvedDataScope(kind, 2L, departments ? List.of(3L) : List.of());
                var sql = lock.getBoundSql(Map.of("ids", List.of(1L), "dataScope", scope)).getSql().replaceAll("\\s+", " ");
                if ("Capacity".equals(name)) assertTrue(sql.contains("inherit_hours"));
                assertTrue(sql.contains("WHERE deleted = 0 AND id IN") && sql.endsWith("ORDER BY id FOR UPDATE"));
                assertEquals(departments, sql.contains("AND (department_id IN"));
                assertEquals(kind == ResolvedDataScope.Kind.NONE, sql.contains("1 = 0"));
                assertEquals(kind == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, sql.contains("OR create_by = ?"));
                assertEquals(kind == ResolvedDataScope.Kind.SELF, sql.contains("AND create_by = ?"));
            }
        }
    }

    /** 创建字段目录 -> 核实新增和修改隔离 -> 确认计算项只读。 */
    @Test
    void fieldCatalog() {
        // 注解缺漏、映射冲突应在这里触发失败。
        var fields = new FieldAccess(EmployeeVO.class, EmployeeVO.Creation.class, EmployeeAddDTO.class, EmployeeUpdateDTO.class,
                TeamVO.class, TeamVO.Creation.class, TeamAddDTO.class, TeamUpdateDTO.class,
                CapacityVO.class, CapacityVO.Creation.class, CapacityAddDTO.class, CapacityUpdateDTO.class).catalog();
        // 岗位在两套授权中独立，综合分和工时合计不可授写权。
        assertEquals(2, fields.stream().filter(d -> d.fieldCode().equals("positionName") && d.editable()).count());
        assertEquals(2, fields.stream().filter(d -> (d.fieldCode().equals("totalScore") || d.fieldCode().equals("personHours"))
                && !d.editable()).count());
        assertFalse(fields.stream().anyMatch(d -> d.fieldCode().equals("id")));
    }

    /** 设置入离职区间 -> 逐一检查边界以及历史人员离职后不可选。 */
    @Test
    void effectiveDates() {
        // 校验首日可用和离职当日不可新建关联。
        var day = LocalDate.of(2026, 12, 29);
        var employee = new EmployeeEntity();
        employee.setHireDate(day);
        assertFalse(PersonnelService.active(employee, day.minusDays(1)));
        assertTrue(PersonnelService.active(employee, day));
        employee.setLeaveDate(day.plusDays(1));
        assertTrue(PersonnelService.active(employee, day));
        assertFalse(PersonnelService.active(employee, day.plusDays(1)));
    }

    /** 保留零分 -> 评分齐全才有综合分。 */
    @Test
    void incompleteRating() {
        // 单项未填不等于零。
        var employee = new EmployeeEntity();
        employee.setQualityScore(90);
        employee.setSkillScore(0);
        assertNull(PersonnelService.score(employee));
        employee.setSpeedScore(80);
        assertEquals(170, PersonnelService.score(employee));
    }

    /** 增员和加时同时作用 -> 检查小数精度及 24 小时上限。 */
    @Test
    void adjustedCapacity() {
        // 8 人加 2 人，每人加 0.75 小时。
        var row = new CapacityEntity();
        row.setPeople(8);
        row.setExtraPeople(2);
        row.setHours(new BigDecimal("8.00"));
        row.setExtraHours(new BigDecimal("0.75"));
        assertEquals(new BigDecimal("87.50"), PersonnelService.personHours(row));
        // 一天不能超过 24 小时。
        row.setExtraHours(new BigDecimal("16.01"));
        assertThrows(BusinessException.class, () -> PersonnelService.personHours(row));
    }

    /** 单日兼容 -> 含闰日跨月 -> 拒绝倒序与超长范围。 */
    @Test
    void capacityCalendar() {
        // 跨月连续创建时，不能因闰日或月末少建记录。
        var start = LocalDate.of(2028, 2, 28);
        // 旧请求省略截止日期，显式传同日也只生成一条。
        assertEquals(List.of(start), PersonnelService.capacityDates(start, null, null));
        assertEquals(List.of(start), PersonnelService.capacityDates(start, start, null));
        // 含首尾的自然日按日期升序写入，31 日是允许的最大批次。
        assertEquals(List.of(start, LocalDate.of(2028, 2, 29), LocalDate.of(2028, 3, 1)),
                PersonnelService.capacityDates(start, LocalDate.of(2028, 3, 1), null));
        assertEquals(31, PersonnelService.capacityDates(start, start.plusDays(30), null).size());
        // 起日周一，筛选周二和周日。不因星期顺序或重复选项而重复建档。
        assertEquals(List.of(start.plusDays(1), start.plusDays(6)), PersonnelService.capacityDates(start, start.plusDays(6), List.of(7, 2, 2)));
        assertThrows(BusinessException.class, () -> PersonnelService.capacityDates(start, start, List.of(7)));
        // 越界在进入写事务的首条 SQL 之前拦截。
        assertThrows(BusinessException.class, () -> PersonnelService.capacityDates(start, start.plusDays(31), null));
        assertThrows(BusinessException.class, () -> PersonnelService.capacityDates(start, start.minusDays(1), null));
        assertThrows(BusinessException.class, () -> PersonnelService.capacityDates(start, LocalDate.MAX, null));
    }
}
