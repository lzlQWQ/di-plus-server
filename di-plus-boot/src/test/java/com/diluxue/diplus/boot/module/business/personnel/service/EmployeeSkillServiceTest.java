package com.diluxue.diplus.boot.module.business.personnel.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeDao;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeOperationDao;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.EmployeeSkillDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeOperationEntity;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeSkillVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import static org.mockito.ArgumentMatchers.anyBoolean;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 验证技能行、字段授权和开放应用范围。不连接数据库或使用真实员工。 */
class EmployeeSkillServiceTest {

    /** 超出 JavaScript 安全整数范围的模拟主键。 */
    private static final long EMPLOYEE = 9007199254740993L;
    /** 操作与来源双方均有权时的只读基线。 */
    private static final List<String> READ = List.of("personnel:employee:query", "personnel:employee:skillQuery", "process:operation:query");

    /** 仅初始化 Lambda 列映射，不建立数据源。 */
    @BeforeAll
    static void columns() {
        // 使用独立配置，便于单独运行。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "employee-skills-test");
        TableInfoHelper.initTableInfo(assistant, EmployeeOperationEntity.class);
    }

    /** 不让本次测试的开放来源和模拟授权流入其他用例。 */
    @AfterEach
    void clearRequest() {
        RequestUtil.remove();
    }

    /** 模拟普通用户，用同一授权容器验证操作与字段组合。 */
    private UserPermission identity(List<String> rights) {
        // 每次测试独立授权快照。
        var grants = new UserPermission();
        grants.setPermissionList(rights);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        RequestUtil.setSessionVerifier(() -> {});
        return grants;
    }

    /** 构造单行变更，不以行号作为业务身份。 */
    private static EmployeeSkillDTO.Line input(Long id, Long operation, Integer level) {
        // 新行没有旧版本。
        var row = new EmployeeSkillDTO.Line();
        row.setId(id);
        row.setVersion(id == null ? null : 2);
        row.setSkillOperationId(operation);
        row.setOperationLevel(level);
        return row;
    }

    /** 构造一条员工已有的工序。 */
    private static EmployeeOperationEntity saved() {
        // 工序记录和工序主键不同，避免混用。
        var row = new EmployeeOperationEntity();
        row.setId(90L);
        row.setEmployeeId(EMPLOYEE);
        row.setOperationId(81L);
        row.setVersion(2);
        row.setOperationLevel(0);
        return row;
    }

    /** 两份旧端均为六档，特别检查 E 0 不能作为缺席行或删除。 */
    @Test
    void acceptsAllAndOnlySixLevels() {
        for (int level : List.of(0, 13, 38, 63, 88, 100)) {
            assertTrue(EmployeeSkillService.validate(List.of(), List.of(input(null, 81L, level)), true).isEmpty());
        }
        for (int level : List.of(-1, 1, 12, 37, 62, 87, 99, 101)) {
            assertThrows(BusinessException.class, () -> EmployeeSkillService.validate(List.of(),
                    List.of(input(null, 81L, level)), true));
        }
        assertThrows(BusinessException.class, () -> EmployeeSkillService.validate(List.of(),
                List.of(input(null, 81L, null)), true));
    }

    /** 同一员工有效工序唯一，新增不能借用原行号。 */
    @Test
    void rejectsDuplicatesAndClientAssignedKey() {
        assertThrows(BusinessException.class, () -> EmployeeSkillService.validate(List.of(saved()),
                List.of(input(null, 81L, 13)), true));
        assertThrows(BusinessException.class, () -> EmployeeSkillService.validate(List.of(),
                List.of(input(null, 81L, 13), input(null, 81L, 0)), true));
        assertThrows(BusinessException.class, () -> EmployeeSkillService.validate(List.of(),
                List.of(input(90L, 81L, 13)), true));
        assertThrows(BusinessException.class, () -> EmployeeSkillService.validate(List.of(), List.of(), true));
    }

    /** 原行必须归属当前员工、保持旧工序且版本一致。 */
    @Test
    void rejectsRebindCrossOwnerAndStaleRows() {
        // 单员工的原始集合。
        var rows = List.of(saved());
        assertThrows(BusinessException.class, () -> EmployeeSkillService.validate(rows, List.of(input(90L, 82L, 13)), false));
        assertThrows(BusinessException.class, () -> EmployeeSkillService.validate(rows, List.of(input(91L, 81L, 13)), false));
        assertThrows(BusinessException.class, () -> EmployeeSkillService.validate(rows, List.of(input(null, 81L, 13)), false));
        // 旧版本即使工序和主键都匹配也不能写。
        var stale = input(90L, 81L, 13);
        stale.setVersion(1);
        assertThrows(BusinessException.class, () -> EmployeeSkillService.validate(rows, List.of(stale), false));
        assertEquals(0, EmployeeSkillService.validate(rows, List.of(input(90L, 81L, 88)), false).get(90L).getOperationLevel());
        assertThrows(BusinessException.class, () -> EmployeeSkillService.find(rows, 90L, 1));
        assertThrows(BusinessException.class, () -> EmployeeSkillService.find(rows, 91L, 2));
        assertEquals(rows.getFirst(), EmployeeSkillService.find(rows, 90L, 2));
    }

    /** 原有员工查询或修改权都不足以读取新增评定。 */
    @Test
    void separatesEmployeeSourceAndSkillActions() {
        // 先让所有字段可见，以便只检查操作权限。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        // 逐个撤销员工、工序和技能查询权。
        var grants = identity(READ);
        assertTrue(EmployeeSkillAccess.visible(fields));
        for (String removed : READ) {
            grants.setPermissionList(READ.stream().filter(key -> !key.equals(removed)).toList());
            assertFalse(EmployeeSkillAccess.visible(fields));
        }
        // 仅授权新增评定不能借道修改、移除或导出。
        var actions = new ArrayList<>(READ);
        actions.addAll(List.of("personnel:employee:update", "personnel:employee:skillAdd"));
        grants.setPermissionList(actions);
        assertTrue(EmployeeSkillAccess.rowWritable(fields, true));
        assertFalse(EmployeeSkillAccess.rowWritable(fields, false));
        // 无需访问数据源即可拒绝。
        var access = new EmployeeSkillAccess(fields, null, null, null, null, null);
        assertThrows(BusinessException.class, () -> access.write("skillDelete"));
        assertThrows(BusinessException.class, () -> access.require("export"));
        assertThrows(BusinessException.class, () -> access.require("import"));
    }

    /** 字段或来源失权时不得由同一页的动态筛选重新推出技能。 */
    @Test
    void deniesMissingFieldsAndOpenSourceRoutes() {
        identity(READ);
        for (String key : List.of("operationSkills", "skillOperationId", "operationLevel", "name")) {
            // 先建立可读模型，再撤销单个员工字段。
            var fields = mock(FieldAccess.class);
            when(fields.canView(anyString(), anyString())).thenReturn(true);
            when(fields.canView("personnelEmployee", key)).thenReturn(false);
            assertFalse(EmployeeSkillAccess.visible(fields));
        }
        // 开放应用须明确获授来源接口。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("processOperation", "name")).thenReturn(false);
        assertFalse(EmployeeSkillAccess.visible(fields));
        when(fields.canView("processOperation", "name")).thenReturn(true);
        RequestUtil.setOpenAccount(91L);
        assertFalse(EmployeeSkillAccess.visible(fields));
        RequestUtil.setOpenRouteVerifier(key -> {
            if (key.endsWith("/operation/options")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
        });
        assertFalse(EmployeeSkillAccess.visible(fields));
        RequestUtil.setOpenRouteVerifier(key -> {});
        assertTrue(EmployeeSkillAccess.visible(fields));
    }

    /** 员工部门范围为空时不能借下级行访问工序。 */
    @Test
    void deniesEmployeeOutsideScopeBeforeAccessingLines() {
        identity(READ);
        // 部门或本人范围由原员工 DAO 负责。
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        // 原员工加锁返回空列表表示当前范围内不存在。
        var employees = mock(EmployeeDao.class);
        var rows = mock(EmployeeOperationDao.class);
        var scope = mock(DataScopeResolver.class);
        var access = new EmployeeSkillAccess(fields, employees, rows, null, null, scope);
        when(employees.lock(eq(List.of(EMPLOYEE)), any())).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> access.employee(EMPLOYEE, true, false));
        verify(scope).resolve(DataScopeTypeEnum.PERSONNEL_EMPLOYEE);
        verifyNoInteractions(rows);
    }

    /** 主档先被修改时拒绝写入，不能继续读取动态列或工序。 */
    @Test
    void rejectsStaleEmployeeBeforeSavingAnyRows() {
        // 主档版本已经比技能草稿高一版。
        var owner = new EmployeeEntity();
        owner.setId(EMPLOYEE);
        owner.setVersion(3);
        // 先核对并发条件的受限写入口。
        var access = mock(EmployeeSkillAccess.class);
        when(access.employee(EMPLOYEE, true, true)).thenReturn(owner);
        var design = mock(PageDesignService.class);
        var rows = mock(EmployeeOperationDao.class);
        var personnel = mock(PersonnelService.class);
        var service = new EmployeeSkillService(access, rows, design, personnel);
        var input = new EmployeeSkillDTO();
        input.setEmployeeId(EMPLOYEE);
        input.setVersion(2);
        assertThrows(BusinessException.class, () -> service.save(EMPLOYEE, input, false));
        verify(access).write("skillUpdate");
        verifyNoInteractions(rows, design, personnel);
    }

    /** 仅更新动态值仍推进员工版本，原有职业技能、评分和工资不进入本次更新。 */
    @Test
    void extensionOnlySaveUsesStableKeys() {
        identity(READ);
        // 仅更新一项明细扩展，E 级保持不变。
        var input = new EmployeeSkillDTO();
        input.setEmployeeId(EMPLOYEE);
        input.setVersion(3);
        input.setRevision(5);
        var line = input(90L, 81L, 0);
        line.setRowExtensions(Map.of("ext_test", List.of("已核对")));
        input.setOperationSkills(List.of(line));
        // 复用父员工锁和原始工序。
        var owner = new EmployeeEntity();
        owner.setId(EMPLOYEE);
        owner.setVersion(3);
        var access = mock(EmployeeSkillAccess.class);
        when(access.employee(EMPLOYEE, true, true)).thenReturn(owner);
        when(access.rows(eq(owner), anyBoolean())).thenReturn(List.of(saved()));
        var design = mock(PageDesignService.class);
        when(design.saveRowChanges("personnelEmployee", EMPLOYEE, "operationSkills", input.getOperationSkills(),
                List.of(90L), List.of(90L), Set.of())).thenReturn(true);
        var rows = mock(EmployeeOperationDao.class);
        var personnel = mock(PersonnelService.class);
        // 模拟持久层成功，验证不借用一般改分权限。
        when(rows.update(any(EmployeeOperationEntity.class), any())).thenReturn(1);
        new EmployeeSkillService(access, rows, design, personnel).save(EMPLOYEE, input, false);
        verify(design).verifyRevision("personnelEmployee", 5);
        verify(access, never()).grade();
        verify(personnel).commitSkills(owner);
    }

    /** 主档查询、建档输入不增加新的可写入口；分项字段和工作簿映射必须通过全局启动校验。 */
    @Test
    void registersFieldsAndMasksUnpermittedOutput() {
        // 显式授予分组查看权，等级和工序未授权。
        var grants = identity(READ);
        grants.setFieldPermissions(List.of(new UserPermission.FieldGrant("personnelEmployee", "operationSkills", true, false)));
        // 使用项目全局字段注册，检查相同字段没有被重复定义。
        var fields = MvcConfig.fieldAccess();
        assertEquals(Map.of("operationSkills", "工序技能"), DetailColumn.sections("personnelEmployee"));
        for (String key : List.of("operationSkills", "skillOperationId", "operationLevel")) {
            assertTrue(fields.definition("personnelEmployee", key).editable());
            assertNull(fields.definition("personnelEmployeeCreate", key));
        }
        // 原始长主键序列化为字符串，未授权的名称和等级应省略键。
        var mapper = new ObjectMapper().registerModule(fields.jacksonModule());
        var doc = new EmployeeSkillVO();
        doc.setId(EMPLOYEE);
        var row = new EmployeeSkillVO.Line();
        row.setId(90L);
        row.setSkillOperationId(81L);
        row.setOperationName("示例工序");
        row.setOperationLevel(0);
        doc.setOperationSkills(List.of(row));
        var node = mapper.valueToTree(doc);
        assertEquals("9007199254740993", node.path("id").asText());
        assertTrue(node.path("operationSkills").isArray());
        var muted = node.path("operationSkills").get(0);
        assertFalse(muted.has("operationLevel") || muted.has("skillOperationId") || muted.has("operationName"));
        grants.setFieldPermissions(List.of());
        assertFalse(mapper.valueToTree(doc).has("operationSkills"));
    }
}
