package com.diluxue.diplus.boot.module.business.personnel.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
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

/** 员工授权、来源时点、排名与产能边界。 */
class PersonnelServiceTest {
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
