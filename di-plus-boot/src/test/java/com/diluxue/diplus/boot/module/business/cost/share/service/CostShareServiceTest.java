package com.diluxue.diplus.boot.module.business.cost.share.service;

import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayService;
import com.diluxue.diplus.boot.module.business.cost.share.domain.dto.CostShareQueryDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.boot.module.business.cost.share.dao.CostShareDao;
import com.diluxue.diplus.boot.module.business.cost.share.domain.dto.CostShareUpdateDTO;
import com.diluxue.diplus.boot.module.business.cost.share.service.CostShareService.Action;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareEntity.Status;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareEntity;
import com.diluxue.diplus.boot.module.business.cost.share.domain.entity.CostShareProjectEntity;
import com.diluxue.diplus.boot.module.business.cost.share.domain.vo.CostShareVO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

/** 验证分摊到分、调账及授权目录。 */
class CostShareServiceTest {

    /** 管理端分页只补完整且已复核的原单键和单号，重复工资的过期快照及失效分摊不可借用结果。 */
    @Test
    void wageLinksRequireMatchingSnapshotsAndNeverExposeAmounts() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var payroll = mock(WorkpayService.class);
        var service = new CostShareService(null, null, null, fields, null, null, payroll, null, null, null, null, null);
        var amount = new BigDecimal("86.00");
        var current = new WorkpayService.Wage(90L, "2026-12", amount, 3);
        var stale = new WorkpayService.Wage(90L, "2026-12", amount, 2);
        var selected = Map.of(10L, current, 11L, stale);
        when(payroll.wageNumbers(selected)).thenReturn(Map.of(10L, "W90"));
        // 所有行指向同一工资，已冲销及作废使用独立版本以复核请求子集。
        var docs = IntStream.range(0, 4).mapToObj(i -> {
            var doc = new CostShareEntity();
            doc.setId(10L + i);
            doc.setStatus(List.of("POSTED", "DRAFT", "CANCELLED", "REVERSED").get(i));
            doc.setDate(LocalDate.of(2026, 12, 1));
            doc.setWageId(90L);
            doc.setWageAmount(amount);
            doc.setWageVersion(3 - i);
            doc.setAmount(amount);
            return doc;
        }).toList();
        var rows = docs.stream().map(doc -> ReflectionTestUtils.<CostShareVO>invokeMethod(service, "header", doc)).toList();
        try {
            // 开放代办与管理端身份混用时也不得调用工资域。
            RequestUtil.setInterfaceEntry(ApiEntryEnum.OPEN_API);
            ReflectionTestUtils.invokeMethod(service, "attachWageNumbers", docs, rows);
            RequestUtil.setInterfaceEntry(ApiEntryEnum.ADMIN);
            RequestUtil.setOpenAccount(11L);
            ReflectionTestUtils.invokeMethod(service, "attachWageNumbers", docs, rows);
            RequestUtil.setOpenAccount(null);
            when(fields.canView("costShare", "wageAmount")).thenReturn(false);
            ReflectionTestUtils.invokeMethod(service, "attachWageNumbers", docs, rows);
            verifyNoInteractions(payroll);
            // 复核通过后只补真实键和单号，原总额仍保持脱敏。
            when(fields.canView("costShare", "wageAmount")).thenReturn(true);
            ReflectionTestUtils.invokeMethod(service, "attachWageNumbers", docs, rows);
            verify(payroll).wageNumbers(selected);
            assertEquals(90L, rows.getFirst().getWageId());
            assertEquals("W90", rows.getFirst().getWageNumber());
            assertTrue(rows.stream().allMatch(row -> row.getWageAmount() == null && row.getAmount() == null));
            assertTrue(rows.stream().skip(1).allMatch(row -> row.getWageId() == null && row.getWageNumber() == null));
        } finally {
            // 避免遗留模拟代办身份影响同一线程后续测试。
            RequestUtil.remove();
        }
    }

    /**
     * 引用只从正式范围取分摊单头。执行流程：验证拒绝与空请求 -> 一次查询多个键 ->
     * 断言本人和指定部门条件、最小投影及结果子集 -> 撤销应用原单路由再拒绝。
     */
    @Test
    void referenceUsesOnlyNormalCostScopeAndNeverLoadsAmounts() {
        // 只登记本地实体列，复核真实查询包装器，无需连接数据库。
        if (TableInfoHelper.getTableInfo(CostShareEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "shareRefs"), CostShareEntity.class);
        }
        // 部门和本人授权并集，不能切换为附加人员查看。
        var resolver = mock(DataScopeResolver.class);
        when(resolver.resolve(DataScopeTypeEnum.COST_SHARE)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 12L, List.of(25L)));
        // 不提供工资、制单、项目或页面设计依赖，引用不应读取这些数据。
        var service = new CostShareService(null, new DataScopeOperations(resolver), resolver, null, null, null,
                null, null, null, null, null, null);
        // 以分摊主表 DAO 拦截实际投影及绑定条件。
        var dao = mock(CostShareDao.class);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        // 仅一个可见单头，其他主键视为越界或已失效。
        var row = new CostShareEntity();
        row.setId(8L);
        when(dao.selectList(any())).thenAnswer(call -> {
            // 主键集合与权限条件均须进入同一条 SQL，禁止读取金额或来源列。
            LambdaQueryWrapper<CostShareEntity> query = call.getArgument(0);
            var sql = query.getSqlSegment();
            assertEquals("id", query.getSqlSelect());
            assertTrue(sql.contains("id IN") && sql.contains("create_by =") && sql.contains(" OR ")
                    && sql.contains("department_id IN"), sql);
            assertTrue(query.getParamNameValuePairs().values().containsAll(List.of(8L, 9L, 12L, 25L)));
            return List.of(row);
        });
        // 普通角色最初没有分摊查询权限，空筛选同样拒绝。
        var grants = new UserPermission();
        grants.setPermissionList(List.of());
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        try {
            // 固定资源和授权缺一不可，空集合不能触发数据范围查询。
            assertEquals(Set.of(PageModule.costShare), service.referenceModules());
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.costShare, List.of()));
            grants.setPermissionList(List.of("cost:share:query"));
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.financeVoucher, List.of(8L)));
            assertTrue(service.referenceIds(PageModule.costShare, List.of()).isEmpty());
            verifyNoInteractions(dao, resolver);
            // 多条仅查一次，原样返回授权交集，应用无原单详情路由时不得继续。
            assertEquals(List.of(8L), service.referenceIds(PageModule.costShare, List.of(8L, 9L)));
            RequestUtil.setOpenAccount(43L);
            assertThrows(BusinessException.class, () -> service.referenceIds(PageModule.costShare, List.of(8L)));
            verify(dao).selectList(any());
            verify(resolver).resolve(DataScopeTypeEnum.COST_SHARE);
        } finally {
            // 每个测试独立清理会话和应用授权。
            RequestUtil.remove();
        }
    }

    /** 建立不同制造数及成本的受摊项目。 */
    private CostShareProjectEntity row(String quantity, String cost) {
        var row = new CostShareProjectEntity();
        row.setQuantity(new BigDecimal(quantity));
        row.setCost(new BigDecimal(cost));
        return row;
    }

    /** 数量分摊 -> 改为金额 -> 比较重算结果及零权重。 */
    @Test
    void recalculatesUsingDifferentBases() {
        var rows = List.of(row("1", "0"), row("2", "9000.00000001"));
        CostShareService.allocate(rows, new BigDecimal("100.00"), true);
        assertEquals(new BigDecimal("33.33"), rows.getFirst().getAllocated());
        assertEquals(new BigDecimal("66.67"), rows.getLast().getAllocated());
        CostShareService.allocate(rows, new BigDecimal("100.00"), false);
        assertEquals(new BigDecimal("0.00"), rows.getFirst().getAllocated());
        assertEquals(new BigDecimal("100.00"), rows.getLast().getAllocated());
        assertThrows(BusinessException.class, () -> CostShareService.allocate(List.of(rows.getFirst()), BigDecimal.ONE, false));
    }

    /** 审核与结转的可修正错误使用参数错误码，不能被识别为系统异常。 */
    @Test
    void incompleteAllocationsReturnParameterError() {
        var doc = new CostShareEntity();
        doc.setAmount(BigDecimal.TEN);
        var missing = assertThrows(BusinessException.class, () -> CostShareService.validateAllocation(doc, List.of()));
        assertEquals(UserErrorCode.PARAM_ERROR, missing.getErrorCode());
        assertEquals("请先补齐分摊项目并核实金额", missing.getMessage());
        var project = row("1", "1");
        project.setAllocated(new BigDecimal("9.99"));
        var difference = assertThrows(BusinessException.class, () -> CostShareService.validateAllocation(doc, List.of(project)));
        assertEquals(UserErrorCode.PARAM_ERROR, difference.getErrorCode());
        project.setAllocated(new BigDecimal("10.00"));
        assertDoesNotThrow(() -> CostShareService.validateAllocation(doc, List.of(project)));
    }

    /** 检查多行小额尾差 -> 无负数且守恒。 */
    @Test
    void tinyAmountsConserveEveryCent() {
        var rows = IntStream.rangeClosed(1, 100).mapToObj(i -> row("1","1")).toList();
        for (int cents : List.of(1, 5, 50, 99, 12345)) {
            var total = BigDecimal.valueOf(cents, 2);
            CostShareService.allocate(rows, total, true);
            assertTrue(rows.stream().allMatch(row -> row.getAllocated().signum() >= 0));
            assertEquals(total, rows.stream().map(CostShareProjectEntity::getAllocated).reduce(BigDecimal.ZERO, BigDecimal::add));
        }
    }

    /** 调账金额按最终值重算 -> 重复调用不会重复扣减，非正金额拒绝。 */
    @Test
    void wagesAndAdjustmentAreIncludedOnce() {
        var doc = new CostShareEntity();
        doc.setWageAmount(new BigDecimal("235.20"));
        doc.setExpense(new BigDecimal("17.50"));
        doc.setAdjustment(new BigDecimal("-1.60"));
        CostShareService.total(doc);
        CostShareService.total(doc);
        assertEquals(new BigDecimal("251.10"), doc.getAmount());
        doc.setAdjustment(new BigDecimal("-252.70"));
        assertThrows(BusinessException.class, () -> CostShareService.total(doc));
    }

    /** 构造真实授权目录 -> 关键字段只读，录入与修改分开。 */
    @Test
    void permissionsAreSeparate() {
        var access = new FieldAccess(CostShareVO.class, CostShareVO.Create.class,
                CostShareVO.Project.class, CostShareVO.ProjectCreate.class);
        assertFalse(access.definition("costShare", "amount").editable());
        assertFalse(access.definition("costShareProject", "allocated").editable());
        for (var key : List.of("monthAllocated", "cumulativeAllocated", "cumulativeUnitCost")) {
            assertFalse(access.definition("costShareProject", key).editable());
            assertFalse(access.canView("costShareProject", key));
        }
        assertTrue(access.definition("costShareCreate", "expense").editable());
        assertFalse(access.definition("costShare", "expense").editable());
        assertFalse(access.canView("costShare", "wageAmount"));
    }

    /** 无工资及明细查看授权 -> 序列化不能带出数字、原单和嵌套来源。 */
    @Test
    void anonymousResponseCannotRevealPayroll() {
        var access = new FieldAccess(CostShareVO.class, CostShareVO.Create.class,
                CostShareVO.Project.class, CostShareVO.ProjectCreate.class);
        var mapper = new ObjectMapper().registerModule(access.jacksonModule());
        var vo = new CostShareVO();
        vo.setId(9007199254740993L);
        vo.setWageId(10L);
        vo.setWageAmount(BigDecimal.TEN);
        vo.setAmount(BigDecimal.TEN);
        vo.setProjects(List.of(new CostShareVO.Project()));
        var node = mapper.valueToTree(vo);
        assertEquals("9007199254740993", node.get("id").asText());
        for (var key : List.of("wageId", "wageAmount", "amount", "projects")) assertFalse(node.has(key));
    }

    /** 归集只认本制单和本次修订，不能用匹配到的第一行、单头总额或同名项目代替。 */
    @Test
    void closureUsesOnlyOwnRevisionAndRejectsDuplicateAndStaleProject() {
        var previous = round(7, 1, "50.00");
        var own = round(8, 2, "11.00");
        var other = round(9, 2, "39.00");
        other.setMpsId(78L);
        var manual = row("3", "100.00000001");
        var rows = List.of(previous, other, manual, own);
        assertSame(own, CostShareService.collectionProject(rows, 77L, 2, "3", "100.00000001"));
        assertThrows(BusinessException.class, () -> CostShareService.collectionProject(rows, 77L, 3, "3", "100.00000001"));
        assertThrows(BusinessException.class, () -> CostShareService.collectionProject(rows, 77L, 2, "4", "100.00000001"));
        assertThrows(BusinessException.class, () -> CostShareService.collectionProject(rows, 77L, 2, "3", "100.00000002"));
        assertThrows(BusinessException.class, () ->
                CostShareService.collectionProject(List.of(own, own), 77L, 2, "3", "100.00000001"));
    }

    /** 审核增额、撤审与冲销减额须先解结，已审转结转不会重复计入。 */
    @Test
    void onlyTransitionsAffectingEffectiveAllocationsRequireReleasedClosure() {
        var transitions = Set.of(CostShareService.Action.APPROVE, CostShareService.Action.REVOKE, CostShareService.Action.REVERSE);
        for (var action : CostShareService.Action.values()) {
            assertEquals(transitions.contains(action), CostShareService.changesClosure(action));
        }
    }

    /** 建立同一制单的多轮分摊，金额与核算成本分开保存。 */
    private CostShareProjectEntity round(long id, int revision, String amount) {
        // 每轮引用相同核算快照，归集时只能取一次原始成本。
        var item = row("3", "100.00000001");
        item.setId(id + 100);
        item.setShareId(id);
        item.setMpsId(77L);
        item.setRevision(revision);
        item.setAllocated(new BigDecimal(amount));
        return item;
    }

    /** 跨年已结转费用 -> 排除异版、跨月、非授权和独立项目 -> 原成本只加一次。 */
    @Test
    void monthlyAccumulationUsesOnlyCurrentRevisionAndAuthorizedRounds() {
        // 包含一个闰年二月末和次月首日。
        var month = YearMonth.of(2028, 2);
        var dates = Map.of(1L, LocalDate.of(2027, 12, 31), 2L, month.atDay(1), 3L, month.atEndOfMonth(),
                4L, LocalDate.of(2028, 3, 1), 5L, month.atDay(2));
        // 独立项目没有跨单业务键，同名不能视为制单。
        var independent = round(2, 1, "500.00");
        independent.setMpsId(null);
        independent.setProject("独立项目");
        // 同轮另一个制单的分摊额也不能混入。
        var unrelated = round(3, 1, "800.00");
        unrelated.setMpsId(78L);
        var rows = List.of(round(1, 1, "3.00"), round(2, 1, "4.00"), round(3, 1, "2.00"),
                round(4, 1, "91.00"), round(5, 2, "12.00"), round(6, 1, "21.00"), independent, unrelated);
        // 当前单在月初，月末另一笔已结转费用也应入账。
        var result = CostShareService.summarize(2L, month, dates, rows);
        assertEquals(1, result.size());
        var item = result.getFirst();
        assertEquals(102L, item.getId());
        assertEquals(new BigDecimal("4.00"), item.getAllocated());
        assertEquals(new BigDecimal("6.00"), item.getMonthAllocated());
        assertEquals(new BigDecimal("9.00"), item.getCumulativeAllocated());
        assertEquals(new BigDecimal("36.33333334"), item.getCumulativeUnitCost());
        assertEquals(new BigDecimal("4.00"), rows.get(1).getAllocated());
    }

    /** 解析真实映射 -> 检查跨单归集过滤了非结转轮次、异版及未授权部门。 */
    @Test
    void postedRoundsApplyDataScopeBeforeReturningHeaders() throws Exception {
        // 使用真实映射，不连接数据库。
        var path = "mapper/business/cost/share/CostShareDao.xml";
        var configuration = new Configuration();
        try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(stream);
            new XMLMapperBuilder(stream, configuration, path, configuration.getSqlFragments()).parse();
        }
        // 核算采集必须枚举同版所有应复核原单，包括普通范围外的键，不能先截取有权部分。
        var all = configuration.getMappedStatement(CostShareDao.class.getName() + ".allocationIds")
                .getBoundSql(Map.of("mpsId", 77L, "revision", 2)).getSql();
        assertTrue(all.contains("p.mps_id=? AND p.revision=? AND d.status IN ('APPROVED','POSTED')"));
        assertTrue(all.contains("ORDER BY d.id"));
        assertFalse(all.contains("LIMIT") || all.contains("FOR UPDATE") || all.contains("FOR SHARE"));
        // 本人或部门仅在明确授权时可用。
        var statement = configuration.getMappedStatement(CostShareDao.class.getName() + ".postedRounds");
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 2L, List.of(8L));
        var sql = statement.getBoundSql(Map.of("id", 1L, "through", LocalDate.of(2026, 12, 31), "dataScope", scope)).getSql();
        assertTrue(sql.contains("d.department_id IN"));
        assertTrue(sql.contains("OR d.create_by = ?"));
        assertTrue(sql.contains("p.revision = src.revision"));
        assertTrue(sql.contains("d.status = 'POSTED' AND d.date <= ?"));
        // 范围缺失时不放行。
        assertTrue(statement.getBoundSql(Map.of("id", 1L, "through", LocalDate.of(2026, 12, 31))).getSql().contains("1 = 0"));
    }

    /** 同版基础金额不匹配 -> 不输出可能混用的单价。 */
    @Test
    void inconsistentCostSnapshotsFailClosed() {
        // 同版基础成本被错误改动。
        var second = round(2, 1, "5.00");
        second.setCost(BigDecimal.ONE);
        var month = YearMonth.of(2026, 12);
        var periods = Map.of(1L, month.atDay(1), 2L, month.atDay(2));
        assertThrows(BusinessException.class, () -> CostShareService.summarize(1L, month, periods,
                List.of(round(1, 1, "5.00"), second)));
    }

    /** 无分摊派生字段查看授权 -> 在读取单头前拒绝。 */
    @Test
    void missingAggregateFieldsPreventSourceReads() {
        // 主单查询操作本身不授予月末累计字段。
        var permissions = new UserPermission();
        permissions.setPermissionList(List.of("cost:share:query"));
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("costShareProject", "monthAllocated")).thenReturn(false);
        when(fields.canView("costShareProject", "cumulativeAllocated")).thenReturn(false);
        var dao = mock(CostShareDao.class);
        var service = new CostShareService(null, null, null, fields, null, null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        try {
            RequestUtil.setPermissionSource(() -> permissions);
            assertThrows(BusinessException.class, () -> service.queryAllocations(1L));
            verifyNoInteractions(dao);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 有跨单归集动作不代表可绕过分摊金额或工资字段受控模型。 */
    @Test
    void closureFieldsAndOpenRouteMustPassBeforeReadingAnySourceKey() {
        var permissions = new UserPermission();
        permissions.setPermissionList(List.of("cost:share:query", "mps:cost:allocation"));
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canView("costShareProject", "allocated")).thenReturn(false);
        var dao = mock(CostShareDao.class);
        var service = new CostShareService(null, null, null, fields, null, null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        try {
            RequestUtil.setPermissionSource(() -> permissions);
            assertThrows(BusinessException.class, () -> service.collectForCost(77L, 2, "3", "100"));
            when(fields.canView("costShareProject", "allocated")).thenReturn(true);
            RequestUtil.setOpenAccount(43L);
            assertThrows(BusinessException.class, () -> service.collectForCost(77L, 2, "3", "100"));
            verifyNoInteractions(dao);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 已审工资失去查看权限、存档版本过期时，不得使用新的工资金额回填。 */
    @Test
    void wageVersionAndAmountRemainBoundToOriginalShare() {
        var fields = mock(FieldAccess.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        var payroll = mock(WorkpayService.class);
        var service = new CostShareService(null, null, null, fields, null, null, payroll, null, null, null, null, null);
        var doc = new CostShareEntity();
        doc.setDate(LocalDate.of(2026, 12, 1));
        doc.setWageId(61L);
        doc.setWageVersion(8);
        doc.setWageAmount(new BigDecimal("21.00"));
        when(payroll.wage(61L, false)).thenReturn(new WorkpayService.Wage(61L, "2026-12", new BigDecimal("21"), 9),
                new WorkpayService.Wage(61L, "2026-12", new BigDecimal("22"), 8));
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "wage", doc, false));
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "wage", doc, false));
        when(fields.canView("costShare", "wageAmount")).thenReturn(false);
        assertThrows(BusinessException.class, () -> ReflectionTestUtils.invokeMethod(service, "wage", doc, false));
        verify(payroll, times(2)).wage(61L, false);
        assertEquals(8, doc.getWageVersion());
        assertEquals(new BigDecimal("21.00"), doc.getWageAmount());
    }

    /** 原单已持锁时存在有效分摊 -> 工资与制单均不可撤销。 */
    @Test
    void referencesBlockBothReversals() {
        var dao = mock(CostShareDao.class);
        var service = new CostShareService(null, null, null, null, null, null, null, null, null, null, null, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        when(dao.wageUsed(1L)).thenReturn(true);
        when(dao.mpsUsed(2L)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.assertWageFree(1L));
        assertThrows(BusinessException.class, () -> service.assertMpsFree(2L));
        assertDoesNotThrow(() -> service.assertWageFree(3L));
        assertDoesNotThrow(() -> service.assertMpsFree(4L));
    }

    /** 仅查询用户尝试各独立动作 -> 进入持久化前拒绝。 */
    @Test
    void queryGrantCannotWriteOrIssueVoucher() {
        var permissions = new UserPermission();
        permissions.setPermissionList(List.of("cost:share:query"));
        RequestUtil.setRequestUser(mock(RequestUser.class));
        try {
            RequestUtil.setPermissionSource(() -> permissions);
            var service = new CostShareService(null, null, null, null, null, null, null, null, null, null, null, null);
            for (var action : Action.values()) {
                assertThrows(BusinessException.class, () -> service.change(new CostShareUpdateDTO(), action));
            }
            assertThrows(BusinessException.class, () -> service.create(new CostShareUpdateDTO.Add()));
            assertThrows(BusinessException.class, () -> service.voucher(1L, true));
            assertThrows(BusinessException.class, () -> service.workbook(1L, false));
            assertThrows(BusinessException.class, () -> service.workbook(1L, true));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 审核后才能结转，作废或冲销不再允许任何写操作。 */
    @Test
    void transitionsHaveNoTerminalReplay() {
        assertTrue(CostShareService.voucherEligible("REVERSED", false));
        assertFalse(CostShareService.voucherEligible("REVERSED", true));
        assertFalse(CostShareService.voucherEligible("DRAFT", false));
        assertTrue(CostShareService.voucherEligible("POSTED", true));
        assertEquals(Status.APPROVED, Action.POST.from);
        assertEquals(Status.POSTED, Action.REVERSE.from);
        assertEquals(Status.REVERSED, Action.REVERSE.to);
        for (var action : Action.values()) {
            assertNotEquals(Status.REVERSED, action.from);
            assertNotEquals(Status.CANCELLED, action.from);
        }
    }

    /** 仅其他部门或无范围时先拒绝 -> 工资服务不可触达。 */
    @Test
    void outsideDepartmentCannotReserveWage() {
        var actor = mock(RequestUser.class);
        when(actor.getDepartmentId()).thenReturn(1L);
        var rights = new UserPermission();
        rights.setPermissionList(List.of("cost:share:query", "cost:share:add"));
        var scope = mock(DataScopeResolver.class);
        var fields = mock(FieldAccess.class);
        var payroll = mock(WorkpayService.class);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(scope.resolve(DataScopeTypeEnum.COST_SHARE)).thenReturn(
                new ResolvedDataScope(ResolvedDataScope.Kind.NONE, 9L, List.of()),
                new ResolvedDataScope(ResolvedDataScope.Kind.DEPARTMENTS, 9L, List.of(2L)));
        var service = new CostShareService(null, null, scope, fields, null, null, payroll, null, null, null, null, null);
        RequestUtil.setRequestUser(actor);
        try {
            RequestUtil.setPermissionSource(() -> rights);
            var draft = new CostShareUpdateDTO.Add();
            draft.setWageId(4L);
            assertThrows(BusinessException.class, () -> service.create(draft));
            assertThrows(BusinessException.class, () -> service.create(draft));
            verify(scope, times(2)).resolve(DataScopeTypeEnum.COST_SHARE);
            verifyNoInteractions(payroll);
        } finally {
            RequestUtil.remove();
        }
    }

    /** 选单金额先屏蔽工资快照，再进入全量筛选和排序。撤销组成项权限时必须在数据库前拒绝。 */
    @Test
    @SuppressWarnings("unchecked")
    void amountHeadersUseOnlyVisibleTotalsBeforePaging() {
        // 注册真实映射以验证分页边界处的 SQL，保持已有元信息不变。
        if (TableInfoHelper.getTableInfo(CostShareEntity.class) == null) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "costShare"), CostShareEntity.class);
        }
        // 使用真实字段定义和普通角色，金额可见并不自动授予工资资料。
        var access = new FieldAccess(CostShareVO.class, CostShareVO.Create.class,
                CostShareVO.Project.class, CostShareVO.ProjectCreate.class);
        var grants = new UserPermission();
        grants.setPermissionList(List.of("cost:share:query"));
        grants.setFieldPermissions(List.of("amount", "expense", "adjustment", "status").stream()
                .map(k -> new UserPermission.FieldGrant("costShare", k, true, false)).toList());
        // 保留实际查询对象，仅替代数据范围外部依赖和分页执行。
        var scopes = mock(DataScopeOperations.class);
        when(scopes.read(any(LambdaQueryWrapper.class), eq(DataScopeTypeEnum.COST_SHARE), any())).thenAnswer(call -> call.getArgument(0));
        var dao = mock(CostShareDao.class);
        when(dao.selectPage(any(Page.class), any())).thenAnswer(call -> {
            // 筛选与排序都使用脱敏表达式，绝不能按已隐藏的工资原值排序。
            var wrapper = call.getArgument(1, LambdaQueryWrapper.class);
            var sql = wrapper.getSqlSegment();
            var visible = "(CASE WHEN mps_cost_share.wage_id IS NULL THEN mps_cost_share.amount END)";
            assertTrue(sql.contains(visible + " LIKE") && sql.contains("ORDER BY " + visible + " DESC"), sql);
            assertTrue(sql.contains("status =") && sql.contains("create_time DESC") && sql.contains("id DESC"), sql);
            assertTrue(wrapper.getParamNameValuePairs().containsValue("%75.50%"));
            return new Page<CostShareEntity>();
        });
        // 只校验只读分页，不访问实际工资和业务库。
        var service = new CostShareService(null, scopes, null, access, mock(PageDesignService.class), null,
                null, null, null, null, null, null);
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        RequestUtil.setRequestUser(mock(RequestUser.class));
        RequestUtil.setPermissionSource(() -> grants);
        try (var ignored = access.activate()) {
            // 以已结转分摊单为固定来源条件。
            var input = new CostShareQueryDTO();
            input.setPageNum(1L);
            input.setPageSize(10L);
            input.setStatus(Status.POSTED);
            // 授权金额采用绑定值进行包含查询。
            var filter = new PageParam.HeaderFilter();
            filter.setField("amount");
            filter.setValue("75.50");
            input.setHeaderFilters(List.of(filter));
            // 单据排序不能暴露被遮挡的金额。
            var sort = new PageParam.HeaderSort();
            sort.setField("amount");
            sort.setAsc(false);
            input.setHeaderSort(sort);
            service.queryPage(input);
            // 撤销调账额查看，筛选、排序任一都不允许。
            grants.setFieldPermissions(grants.getFieldPermissions().stream().filter(g -> !"adjustment".equals(g.getFieldCode())).toList());
            input.setHeaderFilters(null);
            assertThrows(BusinessException.class, () -> service.queryPage(input));
            input.setHeaderSort(null);
            input.setHeaderFilters(List.of(filter));
            assertThrows(BusinessException.class, () -> service.queryPage(input));
            verify(dao, times(1)).selectPage(any(Page.class), any());
        } finally {
            // 恢复线程上下文。
            RequestUtil.remove();
        }
    }

    /** 逐一提交无查看权的表头排序 -> 统一白名单拒绝。 */
    @Test
    void controlledHeadersBlockUnseenColumns() {
        var access = new FieldAccess(CostShareVO.class, CostShareVO.Create.class,
                CostShareVO.Project.class, CostShareVO.ProjectCreate.class);
        try (var ignored = access.activate()) {
            for (var key : List.of("number", "date", "subject", "remark", "amount", "wageAmount")) {
                var query = new CostShareQueryDTO();
                var order = new PageParam.HeaderSort();
                order.setField(key);
                order.setAsc(true);
                query.setHeaderSort(order);
                assertThrows(BusinessException.class, () -> PageUtil.validateHeaders(query));
            }
        }
    }
}
