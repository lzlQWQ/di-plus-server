package com.diluxue.diplus.boot.module.business.personnel.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeDao;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeGradeDao;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeGradeDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeGradeEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeGradeVO;
import com.diluxue.diplus.boot.module.business.personnel.grade.domain.entity.PersonnelGradeEntity;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 员工等级独立档案和只追加变更，验证不触及旧文字与工资。 */
class EmployeeGradeServiceTest {
    private final EmployeeDao employees = mock(EmployeeDao.class);
    private final EmployeeGradeDao changes = mock(EmployeeGradeDao.class);
    private final PersonnelGradeService grades = mock(PersonnelGradeService.class);
    private final PersonnelService personnel = mock(PersonnelService.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final EmployeeGradeService service = new EmployeeGradeService(fields, employees, changes,
            new DataScopeOperations(resolver), resolver, personnel, grades);
    private final UserPermission permissions = new UserPermission();
    private final EmployeeEntity owner = new EmployeeEntity();
    private final PersonnelGradeEntity source = new PersonnelGradeEntity();
    private final EmployeeGradeDTO input = new EmployeeGradeDTO();

    /** 仅构造内存中的人员和等级，分别提供查询、操作和字段授权。 */
    @BeforeEach
    void init() {
        for (var type : List.of(EmployeeEntity.class, EmployeeGradeEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getName()), type);
            }
        }
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(8L);
        when(user.getDepartmentId()).thenReturn(4L);
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> permissions);
        permissions.setPermissionList(List.of("personnel:employee:query", "personnel:employee:update",
                "personnel:employee:gradeQuery", "personnel:employee:gradeAssign", "personnel:employee:gradeRelease",
                "personnel:employee:gradeExport"));
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 8L, List.of(), 4L));
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(grades.canReference()).thenReturn(true);
        owner.setId(19L);
        owner.setVersion(3);
        owner.setName("演示员工");
        owner.setGrade("原文字");
        owner.setHireDate(DateUtil.today().minusDays(30));
        when(employees.lock(any(), any())).thenReturn(List.of(owner));
        when(employees.selectOne(any())).thenReturn(owner);
        source.setId(21L);
        source.setCode("DEMO");
        source.setName("演示职级");
        source.setVersion(0);
        source.setEnabled(true);
        source.setSalary(BigDecimal.ZERO);
        when(grades.sources(Set.of(21L), 21L)).thenReturn(Map.of(21L, source));
        when(changes.selectList(any())).thenReturn(List.of());
        when(changes.insert(any(EmployeeGradeEntity.class))).thenReturn(1);
        input.setEmployeeId(19L);
        input.setVersion(3);
        input.setGradeId(21L);
        input.setGradeVersion(0);
        input.setGradeDate(DateUtil.today());
    }

    /** 不向其他用例泄露身份或字段权限。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 原职级已变更或停用时也必须原样保留旧关联。 */
    private EmployeeGradeEntity recorded() {
        var row = new EmployeeGradeEntity();
        row.setId(91L);
        row.setEmployeeId(19L);
        row.setEmployeeVersion(3);
        row.setEffectiveDate(DateUtil.today().minusDays(1));
        row.setAssigned(true);
        row.setGradeId(21L);
        row.setGradeVersion(0);
        row.setGradeCode("DEMO");
        row.setGradeName("原职级");
        row.setSalarySnapshot(BigDecimal.TEN);
        when(changes.selectList(any())).thenReturn(List.of(row));
        return row;
    }

    /** 本次写入只追加一条历史且员工版本只推进一次。 */
    private EmployeeGradeEntity appended() {
        var saved = ArgumentCaptor.forClass(EmployeeGradeEntity.class);
        verify(changes).insert(saved.capture());
        verify(personnel).commitGrade(owner);
        var row = saved.getValue();
        assertEquals(4, row.getEmployeeVersion());
        assertEquals("原文字", owner.getGrade());
        return row;
    }

    /** 允许维护人在不查看最低薪资的情况下关联，数值由服务端锁定原档后独立冻结。 */
    @Test
    void snapshotsZeroAndLeavesOldTextAlone() {
        service.assign(input);
        var row = appended();
        assertTrue(row.getAssigned());
        assertEquals("演示职级", row.getGradeName());
        assertEquals(BigDecimal.ZERO, row.getSalarySnapshot());
        assertEquals(0, row.getGradeVersion());
    }

    /** 停用只阻止新关联，解除用原版本且不再写入金额。 */
    @Test
    void releaseUsesOriginalEvenAfterDisable() {
        recorded();
        source.setEnabled(false);
        source.setVersion(5);
        when(grades.sources(Set.of(21L), null)).thenReturn(Map.of(21L, source));
        service.release(input);
        var row = appended();
        assertFalse(row.getAssigned());
        assertEquals("原职级", row.getGradeName());
        assertEquals(0, row.getGradeVersion());
        assertNull(row.getSalarySnapshot());
    }

    /** 重放、过期员工、过期原档、已停用、在职时间与生效时间冲突，均拒绝写入。 */
    @Test
    void rejectsStaleAndOutOfSequenceChanges() {
        recorded();
        assertThrows(BusinessException.class, () -> service.assign(input));
        input.setVersion(2);
        assertThrows(BusinessException.class, () -> service.release(input));
        input.setVersion(3);
        input.setGradeVersion(1);
        assertThrows(BusinessException.class, () -> service.release(input));
        assertThrows(BusinessException.class, () -> service.assign(input));
        source.setVersion(1);
        source.setEnabled(false);
        assertThrows(BusinessException.class, () -> service.assign(input));
        source.setEnabled(true);
        input.setGradeDate(DateUtil.today().minusDays(3));
        assertThrows(BusinessException.class, () -> service.assign(input));
        input.setGradeDate(DateUtil.today().plusDays(1));
        assertThrows(BusinessException.class, () -> service.assign(input));
        input.setGradeDate(DateUtil.today());
        owner.setLeaveDate(DateUtil.today());
        assertThrows(BusinessException.class, () -> service.assign(input));
        verify(changes, never()).insert(any(EmployeeGradeEntity.class));
        verifyNoInteractions(personnel);
    }

    /** 全历史必须复核员工和所有原档。隐藏薪资时导出同时移除列和值。 */
    @Test
    void exportAndQueryGuardBothSalaryFields() {
        recorded();
        var value = service.query(19L);
        verify(grades).sources(Set.of(21L), null);
        assertNull(value.getGradeAssignments().getFirst().getGradeSalary());
        assertFalse(service.export(19L).keys().contains("gradeSalary"));
        when(grades.canReadSalary()).thenReturn(true);
        assertEquals(BigDecimal.TEN, service.export(19L).rows().getFirst().getGradeSalary());
        when(fields.canView("personnelEmployee", "gradeSalary")).thenReturn(false);
        assertNull(service.query(19L).getGradeAssignments().getFirst().getGradeSalary());
        assertNull(service.export(19L).rows().getFirst().getGradeSalary());
    }

    /** 缺员工范围或任一必需权时不能继续查询、导出、更新。 */
    @Test
    void stopsBeforeHistoryWhenEmployeeOrSourceUnavailable() {
        when(employees.selectOne(any())).thenReturn(null);
        assertThrows(BusinessException.class, () -> service.query(19L));
        when(employees.lock(any(), any())).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> service.assign(input));
        when(grades.canReference()).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.export(19L));
        when(grades.canReference()).thenReturn(true);
        permissions.setPermissionList(List.of("personnel:employee:query", "personnel:employee:gradeQuery"));
        assertThrows(BusinessException.class, () -> service.assign(input));
        assertThrows(BusinessException.class, () -> service.release(input));
        assertThrows(BusinessException.class, () -> service.export(19L));
        verifyNoInteractions(changes, personnel);
    }

    /** 登记四项独立字段，不混入员工新建。撤销历史或金额授权后序列化也不泄漏。 */
    @Test
    void registryAndOutputDoNotLeakWages() {
        var registry = MvcConfig.fieldAccess();
        for (var field : List.of("gradeAssignments", "gradeId", "gradeDate")) {
            assertTrue(registry.definition("personnelEmployee", field).editable());
            assertNull(registry.definition("personnelEmployeeCreate", field));
        }
        assertFalse(registry.definition("personnelEmployee", "gradeSalary").editable());
        permissions.setFieldPermissions(List.of(new UserPermission.FieldGrant("personnelEmployee", "gradeAssignments", true, false)));
        var mapper = new ObjectMapper().registerModule(registry.jacksonModule());
        var result = new EmployeeGradeVO();
        var entry = new EmployeeGradeVO.Entry();
        entry.setAssigned(true);
        entry.setGradeSalary(BigDecimal.ZERO);
        entry.setGradeId(21L);
        result.setGradeAssignments(List.of(entry));
        var node = mapper.valueToTree(result).path("gradeAssignments").get(0);
        assertFalse(node.has("gradeId") || node.has("gradeSalary"));
        permissions.setFieldPermissions(List.of());
        assertFalse(mapper.valueToTree(result).has("gradeAssignments"));
    }
}
