package com.diluxue.diplus.boot.module.business.cutting.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cutting.dao.CuttingCrewDao;
import com.diluxue.diplus.boot.module.business.cutting.domain.dto.CuttingDTO;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingCrewEntity;
import com.diluxue.diplus.boot.module.business.cutting.domain.entity.CuttingEntity;
import com.diluxue.diplus.boot.module.business.cutting.domain.vo.CuttingVO;
import com.diluxue.diplus.boot.module.business.personnel.dao.EmployeeDao;
import com.diluxue.diplus.boot.module.business.personnel.domain.entity.EmployeeEntity;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.LongStream;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 按真实岗位和裁剪日验证登记、清空、范围及反向兼容，不访问数据库。 */
class CuttingCrewServiceTest {
    private final CuttingCrewDao links = mock(CuttingCrewDao.class);
    private final EmployeeDao employees = mock(EmployeeDao.class);
    private final PersonnelService people = mock(PersonnelService.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    private final UserPermission permissions = new UserPermission();
    private final CuttingCrewService service = new CuttingCrewService(links, employees, people, fields, resolver);
    private final ResolvedDataScope scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 7L, List.of(), 3L);
    private final LocalDate day = DateUtil.today();

    /** 主单和业务员工按独立资源核验，假设只有本人范围。 */
    @BeforeEach void before() {
        if (TableInfoHelper.getTableInfo(CuttingCrewEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "cutting"), CuttingCrewEntity.class);
        }
        RequestUtil.setRequestUser(mock(RequestUser.class));
        permissions.setPermissionList(List.of("personnel:employee:query"));
        RequestUtil.setPermissionSource(() -> permissions);
        TransactionSynchronizationManager.setActualTransactionActive(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(resolver.resolve(DataScopeTypeEnum.PERSONNEL_EMPLOYEE)).thenReturn(scope);
    }

    /** 防止跨用例沿用原操作身份。 */
    @AfterEach void after() {
        TransactionSynchronizationManager.setActualTransactionActive(false);
        RequestUtil.remove();
    }

    /** 只携带测试涉及的岗位，其余均视为省略。 */
    private CuttingDTO input(List<String> cut, List<String> bind) {
        return new CuttingDTO(null, null, null, null, null, null, null, day, 4, null, null, null, null, null,
                null, null, null, cut, bind, null);
    }

    /** 生成指定日期的草稿。 */
    private CuttingEntity plan(LocalDate date) {
        var row = new CuttingEntity();
        row.setId(8L);
        row.setCutDate(date);
        row.setStatus("DRAFT");
        return row;
    }

    /** 在职来源采用与业务员工档案相同的日期口径。 */
    private EmployeeEntity person(long id) {
        var row = new EmployeeEntity();
        row.setId(id);
        row.setHireDate(day.minusDays(2));
        return row;
    }

    /** 模拟已登记的裁剪责任人。 */
    private CuttingCrewEntity entry(int seq, long employeeId) {
        var row = new CuttingCrewEntity();
        row.setPlanId(8L);
        row.setDuty("CUT");
        row.setSeq(seq);
        row.setEmployeeId(employeeId);
        return row;
    }

    /** 旧单没有责任人时不推定资料，不因员工路径或查看权缺失中止原流程。 */
    @Test void ordinaryPlanHasNoPersonnelDependency() {
        permissions.setPermissionList(List.of());
        RequestUtil.setOpenAccount(33L);
        var draft = plan(day);
        var empty = input(null, null);
        CuttingCrewService.checkSource(empty);
        assertTrue(service.prepare(draft, null, empty).isEmpty());
        assertTrue(service.prepare(draft, plan(day), empty).isEmpty());
        verifyNoInteractions(links);
        assertTrue(service.prepare(draft, plan(day.minusDays(1)), empty).isEmpty());
        assertTrue(service.prepare(draft, draft, null).isEmpty());
        verifyNoInteractions(employees, people);
        assertFalse(CuttingCrewService.projection(false));
        assertThrows(BusinessException.class, () -> CuttingCrewService.projection(true));
        assertThrows(BusinessException.class, () -> CuttingCrewService.checkSource(input(List.of("11"), null)));
    }

    /** 一人可跨岗，同岗按选择顺序落库且只按主键升序锁一次。 */
    @Test void orderedPerRoleWithSharedEmployeeAndLongId() {
        long large = 9007199254740997L;
        when(employees.shareForCutting(List.of(7L, large), scope)).thenReturn(List.of(person(7), person(large)));
        when(links.insert(any(CuttingCrewEntity.class))).thenReturn(1);
        var row = plan(day);
        var changes = service.prepare(row, null, input(List.of(Long.toString(large), "7"), List.of("7")));
        assertEquals(List.of(Long.toString(large), "7"), row.getCutEmployeeIds());
        assertEquals(List.of("7"), row.getBindEmployeeIds());
        verify(employees).shareForCutting(List.of(7L, large), scope);
        verify(fields).canEdit("cuttingPlanCreate", "cutEmployeeIds");
        service.save(row.getId(), changes);
        var saved = ArgumentCaptor.forClass(CuttingCrewEntity.class);
        verify(links, times(3)).insert(saved.capture());
        var values = saved.getAllValues();
        assertEquals(List.of("CUT", "CUT", "BIND"), values.stream().map(CuttingCrewEntity::getDuty).toList());
        assertEquals(List.of(1, 2, 1), values.stream().map(CuttingCrewEntity::getSeq).toList());
        assertEquals(List.of(large, 7L, 7L), values.stream().map(CuttingCrewEntity::getEmployeeId).toList());
        assertTrue(values.stream().allMatch(item -> item.getPlanId().equals(8L)));
    }

    /** 严格校验主键，创建和编辑权分别收窄。 */
    @Test void rejectMalformedOrUnauthorizedIdsBeforePersonLookup() {
        for (String raw : List.of("01", "-3", " 3", "3.0", "0", "1e4", "9223372036854775808")) {
            assertThrows(BusinessException.class, () -> CuttingCrewService.parse(List.of(raw)));
        }
        assertThrows(BusinessException.class, () -> CuttingCrewService.parse(List.of("20", "20")));
        var dto = input(List.of("12"), null);
        when(fields.canEdit("cuttingPlanCreate", "cutEmployeeIds")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.prepare(plan(day), null, dto));
        when(fields.canEdit("cuttingPlan", "cutEmployeeIds")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.prepare(plan(day), plan(day), dto));
        when(fields.canEdit("cuttingPlan", "cutEmployeeIds")).thenReturn(true);
        when(fields.canView("personnelEmployee", "name")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.prepare(plan(day), plan(day), dto));
        verifyNoInteractions(employees);
    }

    /** 缺少组内任何一人的查看范围，不得清空、换人或批准。 */
    @Test void hiddenPersonPreventsPartialReplacement() {
        when(links.selectList(any())).thenReturn(List.of(entry(1, 11), entry(2, 12)));
        when(employees.shareForCutting(any(), eq(scope))).thenReturn(List.of(person(11)));
        assertThrows(BusinessException.class, () -> service.prepare(plan(day), plan(day), input(List.of("11"), null)));
        assertThrows(BusinessException.class, () -> service.prepare(plan(day), plan(day), input(List.of(), null)));
        assertThrows(BusinessException.class, () -> service.prepare(plan(day), plan(day), null));
        verify(links, never()).delete(any());
        verify(links, never()).insert(any(CuttingCrewEntity.class));
    }


    /** 新登记必须当前在职。已存历史按计划日期核实，离职当日不能再开裁。 */
    @Test void recheckCrewAtApprovalAndDateChangeAllowHistoricalRelease() {
        var person = person(11);
        person.setLeaveDate(day);
        when(links.selectList(any())).thenReturn(List.of(entry(1, 11)));
        when(employees.shareForCutting(List.of(11L), scope)).thenReturn(List.of(person));
        var date = day.minusDays(1);
        assertThrows(BusinessException.class, () -> service.prepare(plan(date), null, input(List.of("11"), null)));
        assertTrue(service.prepare(plan(date), plan(date), null).isEmpty());
        assertThrows(BusinessException.class, () -> service.prepare(plan(day), plan(date), input(null, null)));
        assertThrows(BusinessException.class, () -> service.prepare(plan(day), plan(day), null));
        assertThrows(BusinessException.class, () -> service.prepare(plan(day.minusDays(3)), plan(date), input(null, null)));
        var before = plan(day);
        var row = plan(day);
        var clear = service.prepare(row, before, input(List.of(), null));
        assertEquals(List.of("11"), before.getCutEmployeeIds());
        assertEquals(List.of(), row.getCutEmployeeIds());
        assertNull(row.getBindEmployeeIds());
        when(links.delete(any())).thenReturn(0, 1);
        assertThrows(BusinessException.class, () -> service.save(8L, clear));
        service.save(8L, clear);
        verify(links, times(2)).delete(any());
        verify(links, never()).insert(any(CuttingCrewEntity.class));
    }

    /** 修改顺序必须推进版本，重复提交同一顺序没有实际变更。 */
    @Test void orderOnlyChangeIsRealAndNeedsParentTransaction() {
        when(links.selectList(any())).thenReturn(List.of(entry(1, 11), entry(2, 12)));
        when(employees.shareForCutting(List.of(11L, 12L), scope)).thenReturn(List.of(person(11), person(12)));
        assertTrue(service.prepare(plan(day), plan(day), input(List.of("11", "12"), null)).isEmpty());
        var changes = service.prepare(plan(day), plan(day), input(List.of("12", "11"), null));
        assertEquals(1, changes.size());
        assertEquals(List.of(12L, 11L), changes.getFirst().desired());
        when(links.delete(any())).thenReturn(2);
        when(links.insert(any(CuttingCrewEntity.class))).thenReturn(1, 0);
        assertThrows(BusinessException.class, () -> service.save(8L, changes));
        TransactionSynchronizationManager.setActualTransactionActive(false);
        assertThrows(BusinessException.class, () -> service.save(8L, changes));
        assertThrows(BusinessException.class, () -> service.prepare(plan(day), plan(day), input(List.of(), null)));
    }

    /** 显示空岗与隐藏岗必须可区分，避免部分员工失权后原值被覆盖。 */
    @Test void projectionHidesEntireRestrictedDuty() {
        when(links.selectList(any())).thenReturn(List.of(entry(1, 12), entry(2, 11)));
        when(people.employeeNames(List.of(11L, 12L), false)).thenReturn(Map.of(12L, "示例乙"), Map.of(12L, "示例乙", 11L, "示例甲"));
        when(fields.canView("cuttingPlan", "loosenEmployeeIds")).thenReturn(false);
        var item = new CuttingVO();
        item.setId(8L);
        service.attach(List.of(item));
        assertNull(item.getCutEmployeeIds());
        assertNull(item.getCutEmployeeNames());
        assertNull(item.getLoosenEmployeeIds());
        assertEquals(List.of(), item.getBindEmployeeIds());
        assertEquals(List.of(), item.getBindEmployeeNames());
        service.attach(List.of(item));
        assertEquals(List.of("12", "11"), item.getCutEmployeeIds());
        assertEquals(List.of("示例乙", "示例甲"), item.getCutEmployeeNames());
    }

    /** 分段取数不能提前截断所属员工，锁顺序与展示顺序分开。 */
    @Test void laterChunkMustRemainVisibleAndValidated() {
        var ids = LongStream.rangeClosed(1L, 501L).boxed().toList();
        when(employees.shareForCutting(any(), eq(scope))).thenAnswer(call ->
                call.<List<Long>>getArgument(0).stream().map(this::person).toList());
        var changes = service.prepare(plan(day), null, input(ids.stream().map(String::valueOf).toList(), null));
        assertEquals(ids, changes.getFirst().desired());
        verify(employees).shareForCutting(List.of(501L), scope);
        var rows = ids.stream().map(id -> entry(id.intValue(), id)).toList();
        when(links.selectList(any())).thenReturn(rows);
        when(people.employeeNames(any(), eq(false))).thenAnswer(call -> call.<List<Long>>getArgument(0).stream()
                .collect(Collectors.toMap(value -> value, value -> "员工" + value)));
        var item = new CuttingVO();
        item.setId(8L);
        service.attach(List.of(item));
        assertEquals(501, item.getCutEmployeeIds().size());
        assertEquals("员工501", item.getCutEmployeeNames().getLast());
    }

    /** 只生成有界 SQL，核对共享锁和原独占锁范围相同，空输入不得扩大查询。 */
    @Test void staffLocksShareTheSameScope() throws Exception {
        String xml = "mapper/business/personnel/EmployeeDao.xml";
        var config = new MybatisConfiguration();
        try (var stream = getClass().getClassLoader().getResourceAsStream(xml)) {
            assertNotNull(stream);
            new XMLMapperBuilder(stream, config, xml, config.getSqlFragments()).parse();
        }
        var params = Map.of("ids", List.of(4L, 3L), "dataScope", scope);
        var shared = config.getMappedStatement(EmployeeDao.class.getName() + ".shareForCutting");
        var legacy = config.getMappedStatement(EmployeeDao.class.getName() + ".lock");
        String lookup = shared.getBoundSql(params).getSql().replaceAll("\\s+", " ").trim();
        String original = legacy.getBoundSql(params).getSql().replaceAll("\\s+", " ").trim();
        assertEquals(original.substring(original.indexOf("FROM personnel_employee")).replace("FOR UPDATE", "FOR SHARE"),
                lookup.substring(lookup.indexOf("FROM personnel_employee")));
        assertTrue(lookup.contains("AND create_by = ?") && lookup.endsWith("ORDER BY id FOR SHARE"));
        assertTrue(shared.getBoundSql(Map.of("ids", List.of(), "dataScope", scope)).getSql().contains("AND 1 = 0"));
        assertTrue(shared.getBoundSql(Map.of("ids", List.of(4L))).getSql().contains("AND 1 = 0"));
    }
}