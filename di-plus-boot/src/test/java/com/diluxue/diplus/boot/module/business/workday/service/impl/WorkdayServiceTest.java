package com.diluxue.diplus.boot.module.business.workday.service.impl;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.workday.dao.WorkdayDao;
import com.diluxue.diplus.boot.module.business.workday.controller.admin.WorkdayController;
import com.diluxue.diplus.boot.module.business.workday.domain.dto.WorkdayDTO;
import com.diluxue.diplus.boot.module.business.workday.domain.entity.WorkdayEntity;
import com.diluxue.diplus.boot.module.business.workday.domain.vo.WorkdayExcelVO;
import com.diluxue.diplus.boot.module.business.workday.domain.vo.WorkdayVO;
import com.diluxue.diplus.boot.module.business.workday.service.WorkdayService.Period;
import com.diluxue.diplus.boot.module.business.workday.service.WorkdayWriter;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 日历计算、例外保留、跨年和受限写入。数据库与会话按请求隔离。
 * @author Codex
 * @since 2026/12/28
 */
class WorkdayServiceTest {
    private final WorkdayDao dao = mock(WorkdayDao.class);
    private final WorkdayWriter writer = mock(WorkdayWriter.class);
    private final FieldAccess access = mock(FieldAccess.class);
    private final PageDesignService design = mock(PageDesignService.class);
    private final WorkdayServiceImpl service = new WorkdayServiceImpl(dao, writer, access, design, mock(UserService.class));

    /** 为脱离 Spring 的 Lambda 查询建立工作日历列映射。 */
    @BeforeAll
    static void metadata() {
        var assistant = new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), "workday");
        assistant.setCurrentNamespace(WorkdayDao.class.getName());
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(assistant, WorkdayEntity.class);
    }

    /** 模拟日历操作入口，上层鉴权通过后仍逐列校验。 */
    @BeforeEach
    void login() {
        var user = mock(RequestUser.class);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(access.canView("workday", "day")).thenReturn(true);
        when(access.canView("workday", "kind")).thenReturn(true);
    }

    /** 避免同一测试线程污染其他权限用例。 */
    @AfterEach
    void logout() {
        RequestUtil.remove();
    }

    /** 产能日历只读指定区间，末日是休假时不需要继续查找下一工作日。 */
    @Test
    void closedDatesRespectStorageBoundary() {
        var end = LocalDate.of(9999, 12, 31);
        when(dao.selectList(any())).thenReturn(List.of(row("9999-12-31", "REST")));
        assertEquals(java.util.Set.of(end), service.closedDates(end, end));
        verify(dao).selectList(any());
        assertThrows(BusinessException.class, () -> service.closedDates(end, end.plusDays(1)));
        when(access.canView("workday", "kind")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.closedDates(end, end));
        verifyNoMoreInteractions(dao);
    }

    /** 构造具有版本号的单日记录。 */
    private WorkdayEntity row(String day, String kind) {
        var row = new WorkdayEntity();
        row.setId(1L);
        row.setDay(LocalDate.parse(day));
        row.setKind(kind);
        row.setVersion(2);
        return row;
    }

    /** 按登记的资源验证主键和计算字段不可写、新增与编辑相互独立。 */
    @Test
    void directory() {
        var fields = new FieldAccess(WorkdayVO.class, WorkdayVO.Create.class, WorkdayExcelVO.class);
        assertTrue(fields.canEdit("workdayCreate", "day"));
        assertFalse(fields.canEdit("workday", "day"));
        assertTrue(fields.canEdit("workday", "kind"));
        assertFalse(fields.canEdit("workdayCreate", "remark"));
        assertFalse(fields.canEdit("workday", "weekNo"));
    }

    /** 2027 元旦和 2026 年末同处 ISO 第 53 周，但月内周各自切分。 */
    @Test
    void boundaryWeeks() {
        var december = WorkdayServiceImpl.project(LocalDate.parse("2026-12-31"), null);
        var january = WorkdayServiceImpl.project(LocalDate.parse("2027-01-01"), null);
        assertEquals(2026, january.getWeekYear());
        assertEquals(53, january.getWeekNo());
        assertEquals(december.getWeekNo(), january.getWeekNo());
        assertEquals(1, january.getMonthWeek());
        assertEquals(january.getDay(), january.getBeginDate());
        assertEquals(december.getDay(), december.getEndDate());
        assertEquals(LocalDate.parse("2027-01-03"), january.getEndDate());
    }

    /** 兼容闰月、仅一天的首周及每月最多六个自然周。 */
    @Test
    void monthProjection() {
        for (int year = 2024; year <= 2032; year++) {
            for (int month = 1; month <= 12; month++) {
                var ym = YearMonth.of(year, month);
                for (int i = 1; i <= ym.lengthOfMonth(); i++) {
                    var date = ym.atDay(i);
                    var row = WorkdayServiceImpl.project(date, null);
                    assertTrue(row.getMonthWeek() >= 1 && row.getMonthWeek() <= 6);
                    assertEquals(ym, YearMonth.from(row.getBeginDate()));
                    assertEquals(ym, YearMonth.from(row.getEndDate()));
                    assertFalse(date.isBefore(row.getBeginDate()) || date.isAfter(row.getEndDate()));
                }
            }
        }
    }

    /** 已配置的节假日不允许被重新生成覆盖。 */
    @Test
    void generationPreservesException() {
        when(access.canEdit(eq("workdayCreate"), anyString())).thenReturn(true);
        when(dao.selectList(any())).thenReturn(List.of(row("2028-02-29", "HOLIDAY")));
        var input = new WorkdayDTO.Generate("2028-02", List.of(1, 2, 3, 4, 5), null);
        assertEquals(28, service.generate(input));
        var captor = ArgumentCaptor.forClass(WorkdayEntity.class);
        verify(writer, times(28)).create(captor.capture(), isNull());
        assertEquals(8, captor.getAllValues().stream().filter(r -> "REST".equals(r.getKind())).count());
        assertTrue(captor.getAllValues().stream().noneMatch(r -> r.getDay().getDayOfMonth() == 29));
    }

    /** 编辑权限不能充当批量新增权限。 */
    @Test
    void generateRequiresCreatePermission() {
        when(access.canEdit(eq("workday"), anyString())).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.generate(new WorkdayDTO.Generate("2028-02", List.of(1), null)));
        verifyNoInteractions(dao, writer);
    }

    /** 普通用户具备查询和字段授权但缺业务操作权时，生成、修改、导出仍被拦截。 */
    @Test
    void queryDoesNotAuthorizeMutationsOrExport() {
        var permissions = new com.diluxue.diplus.base.common.domain.UserPermission();
        permissions.setPermissionList(List.of("basic:workday:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> permissions);
        when(access.canEdit(anyString(), anyString())).thenReturn(true);
        var selected = new WorkdayDTO.Update(List.of(new WorkdayDTO.Patch(1L, 0, "REST", null, null)));
        assertThrows(BusinessException.class, () -> service.update(selected));
        assertThrows(BusinessException.class, () -> service.generate(new WorkdayDTO.Generate("2027-01", List.of(7), null)));
        assertThrows(BusinessException.class, () -> service.exportRows(new WorkdayDTO("2027-01", null, null)));
        verifyNoInteractions(dao, writer);
    }

    /** 旧版本、重复变更行和无权列在执行真实写入前拒绝。 */
    @Test
    void staleAndUnauthorizedPatch() {
        var patch = new WorkdayDTO.Patch(1L, 1, "EXTRA", null, null);
        var input = new WorkdayDTO.Update(List.of(patch));
        assertThrows(BusinessException.class, () -> service.update(input));
        when(access.canEdit("workday", "kind")).thenReturn(true);
        when(dao.selectOne(any())).thenReturn(row("2028-02-29", "HOLIDAY"));
        assertThrows(BusinessException.class, () -> service.update(input));
        assertThrows(BusinessException.class, () -> service.update(new WorkdayDTO.Update(List.of(patch, patch))));
        verifyNoInteractions(writer);
    }

    /** 工作簿逐日重验版本，冲突时不能提前更新动态值。 */
    @Test
    void workbookVerifiesBeforeAuditedWrite() {
        when(dao.selectOne(any())).thenReturn(row("2027-02-03", "EXTRA"));
        var values = Map.of("extra", List.of("A"));
        assertThrows(BusinessException.class, () -> service.updateExtensions(1L, 1, values));
        verifyNoInteractions(writer);
        when(writer.updateExtensions(1L, 2, values)).thenReturn(true);
        assertTrue(service.updateExtensions(1L, 2, values));
        verify(writer).updateExtensions(1L, 2, values);
    }

    /** 扩展值不变不动版本；变更时只推进主记录版本，保持原日期性质和备注。 */
    @Test
    void workbookOnlyTouchesChangedDays() {
        var actual = new WorkdayWriter(dao, design);
        var values = Map.of("extra", List.of("A"));
        when(design.save("workday", 1L, values, false)).thenReturn(false, true, true);
        when(dao.updateById(any(WorkdayEntity.class))).thenReturn(1, 0);
        assertFalse(actual.updateExtensions(1L, 2, values));
        verifyNoInteractions(dao);
        assertTrue(actual.updateExtensions(1L, 2, values));
        verify(dao).updateById(argThat((WorkdayEntity patch) -> patch.getId().equals(1L)
                && patch.getVersion().equals(2) && patch.getKind() == null && patch.getRemark() == null));
        assertThrows(BusinessException.class, () -> actual.updateExtensions(1L, 2, values));
    }

    /** 独立编辑扩展值不清空无修改权的日期性质和备注。 */
    @Test
    void dynamicOnly() {
        var patch = new WorkdayDTO.Patch(1L, 2, null, null, Map.of("extra", List.of("A")));
        when(dao.selectOne(any())).thenReturn(row("2028-02-29", "HOLIDAY"));
        assertEquals(1, service.update(new WorkdayDTO.Update(List.of(patch))));
        verify(writer).update(argThat(r -> r.getKind() == null && r.getRemark() == null), eq(patch.extensions()));
    }

    /** 休假后第一个工作日为首日，跨年连续排期，工序间不重复占日。 */
    @Test
    void skipClosedAcrossYear() {
        when(dao.selectList(any())).thenReturn(List.of(row("2026-12-31", "REST"), row("2027-01-01", "HOLIDAY")));
        var periods = service.plan(LocalDate.parse("2026-12-31"), List.of(1, 2));
        assertEquals(new Period(LocalDate.parse("2027-01-02"), LocalDate.parse("2027-01-02")), periods.getFirst());
        assertEquals(new Period(LocalDate.parse("2027-01-03"), LocalDate.parse("2027-01-04")), periods.getLast());
        verify(dao).selectList(any());
    }

    /** 仅改性质时保留历史备注参与规则校验，显式清空必填备注必须阻断写入。 */
    @Test
    void validatesMergedValues() {
        var old = row("2026-12-31", "REST");
        old.setRemark("原计划");
        when(dao.selectOne(any())).thenReturn(old);
        when(access.canView("workday", "remark")).thenReturn(true);
        when(access.canEdit(eq("workday"), anyString())).thenReturn(true);
        var patch = new WorkdayDTO.Patch(1L, 2, "EXTRA", null, null);
        service.update(new WorkdayDTO.Update(List.of(patch)));
        verify(design).validateRequired(eq("workday"), argThat((WorkdayEntity merged) ->
                "原计划".equals(merged.getRemark()) && "EXTRA".equals(merged.getKind())), same(old));
        doThrow(BusinessException.class).when(design).validateRequired(eq("workday"),
                argThat((WorkdayEntity merged) -> "".equals(merged.getRemark())), same(old));
        var clear = new WorkdayDTO.Patch(1L, 2, null, "  ", null);
        assertThrows(BusinessException.class, () -> service.update(new WorkdayDTO.Update(List.of(clear))));
        verify(writer, times(1)).update(any(), any());
    }

    /** 月份筛选仅返回传入日期，禁止跨月绕过查看范围。 */
    @Test
    void selectedDaysAndDateScope() {
        var date = LocalDate.parse("2026-12-31");
        when(dao.selectList(any())).thenReturn(List.of(row("2026-12-31", "WORK")));
        var selected = service.query(new WorkdayDTO("2026-12", List.of(date), null));
        assertEquals(1, selected.size());
        assertEquals("WORK", selected.getFirst().getKind());
        assertThrows(BusinessException.class, () -> service.query(new WorkdayDTO("2026-12", List.of(date.plusDays(1)), null)));
    }

    /** 未生成日历时仍按自然日，且不得越过数据库日期上界。 */
    @Test
    void naturalDaysAndLimit() {
        var day = LocalDate.parse("2028-02-28");
        assertEquals(new Period(day, day.plusDays(2)), service.plan(day, List.of(3)).getFirst());
        assertThrows(BusinessException.class, () -> service.plan(LocalDate.parse("9999-12-31"), List.of(2)));
    }

    /** 工作日来源权限不足时，不能从试排日期反推例外。 */
    @Test
    void estimationRequiresKind() {
        when(access.canView("workday", "kind")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.plan(LocalDate.parse("2028-02-28"), List.of(1)));
        verifyNoInteractions(dao);
    }

    /** 浏览器导出按逗号拼接可见日期，试排输入使用固定公历日期格式。 */
    @Test
    void dateQueryParameters() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new WorkdayController(service)).build();
        mvc.perform(get("/admin/workday").param("yearMonth", "2027-01")
                .param("days", "2027-01-01,2027-01-03")).andExpect(status().isOk());
        mvc.perform(get("/admin/workday/estimates").param("startDate", "2027-01-01")
                .param("days", "1")).andExpect(status().isOk());
    }

    /** 生产排产接受未配置和调班上班，拒绝休息和节假日。 */
    @Test
    void productionValidation() {
        var day = LocalDate.parse("2027-01-02");
        assertDoesNotThrow(() -> service.validateProductionDate(day));
        when(dao.selectOne(any())).thenReturn(row(day.toString(), "EXTRA"), row(day.toString(), "REST"),
                row(day.toString(), "HOLIDAY"));
        assertDoesNotThrow(() -> service.validateProductionDate(day));
        assertThrows(BusinessException.class, () -> service.validateProductionDate(day));
        assertThrows(BusinessException.class, () -> service.validateProductionDate(day));
    }
}
