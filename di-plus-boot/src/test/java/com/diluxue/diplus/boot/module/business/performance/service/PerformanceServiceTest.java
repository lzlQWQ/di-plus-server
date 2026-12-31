package com.diluxue.diplus.boot.module.business.performance.service;

import org.springframework.test.util.ReflectionTestUtils;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.performance.dao.PerformanceAccountDao;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.performance.domain.dto.PerformanceAccountDTO;
import com.diluxue.diplus.boot.module.business.performance.domain.dto.PerformanceActionDTO;
import com.diluxue.diplus.boot.module.business.performance.domain.entity.PerformanceAccountEntity;
import com.diluxue.diplus.boot.module.business.performance.domain.entity.PerformanceRuleEntity;
import com.diluxue.diplus.boot.module.business.performance.domain.vo.PerformanceAccountExcelVO;
import com.diluxue.diplus.boot.module.business.performance.domain.vo.PerformanceAccountVO;
import com.diluxue.diplus.boot.module.business.performance.domain.vo.PerformanceRuleExcelVO;
import com.diluxue.diplus.boot.module.business.performance.domain.vo.PerformanceRuleVO;
import com.diluxue.diplus.boot.module.business.task.dao.OrderTaskDao;
import com.diluxue.diplus.boot.module.business.task.domain.entity.OrderTaskEntity;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.Mockito;
import java.util.ArrayList;
import java.math.BigDecimal;
import java.util.List;
import java.util.Collections;
import jakarta.validation.Validation;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 绩效核算的精度、权限和版本回归。
 * @author DiPlus
 * @since 2026/12/29
 */
class PerformanceServiceTest {

    /** 先计算订单比例 -> 验证末位舍入和零比例。 */
    @Test
    void roundsAdjustmentAfterOrderRate() {
        // 第一段 123.45 × 66.66%，第二段 90%。
        assertEquals(new BigDecimal("74.06"), PerformanceService.actual(new BigDecimal("123.45"),
                new BigDecimal("66.66"), new BigDecimal("90")));
        assertEquals(new BigDecimal("0.00"), PerformanceService.actual(BigDecimal.TEN, BigDecimal.TEN, BigDecimal.ZERO));
        assertEquals(new BigDecimal("0.01"), PerformanceService.actual(new BigDecimal("0.01"),
                new BigDecimal("100"), new BigDecimal("50")));
    }

    /** 按整年计算 -> 未满一年、首年和后续增量分开验证。 */
    @Test
    void tenureOnlyAddsCompletedYears() {
        // 本岗位每年新增五元。
        var rule = new PerformanceRuleEntity();
        rule.setFirstMoney(BigDecimal.TEN);
        rule.setNextMoney(BigDecimal.valueOf(5));
        assertEquals(BigDecimal.ZERO, PerformanceService.tenure(rule, 0));
        assertEquals(BigDecimal.TEN, PerformanceService.tenure(rule, 1));
        assertEquals(BigDecimal.valueOf(25), PerformanceService.tenure(rule, 4));
    }

    /** 额外奖励只计入明确金额 -> 测试净扣款与餐次不折算。 */
    @Test
    void netBonusCanBeNegative() {
        // 餐次和培训天数均不是金额。
        var row = new PerformanceAccountEntity();
        row.setMealOrders(7);
        row.setTrainingBonusDays(20);
        row.setTenureAmount(BigDecimal.TEN);
        row.setPerformanceBonus(new BigDecimal("12.34"));
        row.setSocialSecurity(new BigDecimal("22.35"));
        assertEquals(new BigDecimal("-0.01"), PerformanceService.bonus(row));
    }

    /** 检查区间顺序 -> 交叉填写两种规则必须拒绝。 */
    @Test
    void validateIntervalAndRuleType() {
        // 两端相等仍是可以命中的闭区间。
        var rule = new PerformanceRuleEntity();
        rule.setPosition(" 组长 ");
        rule.setKind("POSITION");
        rule.setEnabled(true);
        rule.setGrade("A");
        rule.setBaseAmount(BigDecimal.TEN);
        rule.setMinHours(BigDecimal.ONE);
        rule.setMaxHours(BigDecimal.ONE);
        assertDoesNotThrow(() -> PerformanceService.validateRule(rule));
        assertEquals("组长", rule.getPosition());
        rule.setMaxHours(BigDecimal.ZERO);
        assertThrows(BusinessException.class, () -> PerformanceService.validateRule(rule));
        rule.setMaxHours(BigDecimal.ONE);
        rule.setFirstMoney(BigDecimal.ONE);
        assertThrows(BusinessException.class, () -> PerformanceService.validateRule(rule));
    }

    /** 核算前先比对来源 -> 换版本即使金额相同也必须重算。 */
    @Test
    void approvalRejectsStaleRuleVersion() {
        // 金额尾数零不触发无意义的变更。
        var before = new PerformanceAccountEntity();
        var after = new PerformanceAccountEntity();
        before.setActualAmount(new BigDecimal("4.00"));
        after.setActualAmount(new BigDecimal("4"));
        assertTrue(PerformanceService.sameCalculation(before, after));
        after.setRuleVersion(1);
        assertFalse(PerformanceService.sameCalculation(before, after));
    }

    /** 提交空值 -> 标记主动清除，未提交字段不入补丁。 */
    @Test
    void omissionIsNotExplicitNull() {
        // 零金额和清除操作均须鉴权。
        var dto = new PerformanceAccountDTO();
        dto.setRemark(null);
        dto.setTechnicalAward(BigDecimal.ZERO);
        assertEquals(Set.of("remark", "technicalAward"), dto.supplied());
    }

    /** 倒序提交 -> 依主键排序并逐单执行 -> 按原顺序返回主键。 */
    @Test
    void batchKeepsInputOrderAndVersions() {
        // 不同的原单版本不能因内部排序错配。
        var rows = List.of(new PerformanceActionDTO(9L, 3), new PerformanceActionDTO(2L, 1));
        // 记录各笔执行时实际取得的版本。
        var calls = new ArrayList<Integer>();
        // 模拟单笔生成，返回区别于来源编号的新主键。
        var result = PerformanceService.submitBatch(rows, PerformanceActionDTO::id, row -> {
            // 按提交行取版本，避免误用首行版本。
            calls.add(row.version());
            return row.id() + 100;
        });
        // 写入按主键升序，返回按提交顺序。
        assertEquals(List.of(1, 3), calls);
        // 即使主键小于前端安全整数上限也必须返回字符串。
        assertEquals(List.of("109", "102"), result);
    }

    /** 缺来源时拒绝所有行 -> 其他单笔异常不得在批量处理中吞掉。 */
    @Test
    void invalidBatchDoesNotSilentlySkipRows() {
        // 首行有员工，第二行缺少员工时禁止任何提交。
        var first = new PerformanceAccountDTO();
        first.setEmployeeId(8L);
        first.setBonusTerm(2);
        // 期次与月份独立赋权，不能沿用旧版按月唯一忽略期次。
        assertEquals(Set.of("employeeId", "bonusTerm"), first.supplied());
        assertThrows(BusinessException.class, () -> PerformanceService.submitBatch(
                List.of(first, new PerformanceAccountDTO()), PerformanceAccountDTO::getEmployeeId, row -> fail()));
        // 单笔异常必须向外抛出，由原本的回滚事务处理。
        assertThrows(IllegalStateException.class, () -> PerformanceService.submitBatch(
                List.of(first), PerformanceAccountDTO::getEmployeeId, row -> { throw new IllegalStateException(); }));
    }

    /** 校验期次、批量上限和行内版本 -> 旧调用省略期次仍可绑定。 */
    @Test
    void batchValidatesEachRowAndTerm() {
        // 使用接口相同的 Jakarta 校验器验证嵌套列表。
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            // 对比旧版请求和本期新增的有效范围。
            var validator = factory.getValidator();
            // 旧版奖励请求省略期次，保持有效。
            var input = new PerformanceAccountDTO();
            // 清单中每一行仍需应用原校验约束。
            var batch = new PerformanceAccountDTO.Batch(List.of(input));
            assertTrue(validator.validate(batch).isEmpty());
            // 非正期次和空行集不能进入核算。
            input.setBonusTerm(0);
            assertFalse(validator.validate(batch).isEmpty());
            input.setBonusTerm(2);
            assertTrue(validator.validate(batch).isEmpty());
            assertFalse(validator.validate(new PerformanceAccountDTO.Batch(List.of())).isEmpty());
            // 审批逐笔要求版本，且单次最多一百笔。
            assertFalse(validator.validate(new PerformanceActionDTO.Batch(List.of(new PerformanceActionDTO(6L, null)))).isEmpty());
            assertFalse(validator.validate(new PerformanceActionDTO.Batch(
                    Collections.nCopies(101, new PerformanceActionDTO(6L, 1)))).isEmpty());
        }
    }

    /** 旧请求按第一期检查 -> 第二期使用独立占用 -> 撤销期次授权后拒绝夹带。 */
    @Test
    void bonusOccupancyUsesAuthorizedTermAndDefaultsToFirst() {
        // 仅解析真实查询条件，不连接数据库。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "bonus");
        assistant.setCurrentNamespace(PerformanceAccountDao.class.getName());
        TableInfoHelper.initTableInfo(assistant, PerformanceAccountEntity.class);
        // 假设第一、二期均被占用，捕获交给 DAO 的期次并阻止发号与写入。
        var terms = new ArrayList<Integer>();
        var accounts = Mockito.mock(PerformanceAccountDao.class, call -> {
            // 唯一性检查须在员工锁内按员工、月份和期次同时过滤。
            if (!"exists".equals(call.getMethod().getName())) return call.callRealMethod();
            // 检查同一期作废重建及不同期次均可独立判定。
            LambdaQueryWrapper<PerformanceAccountEntity> query = call.getArgument(0);
            var sql = query.getSqlSegment();
            assertTrue(sql.contains("employee_id") && sql.contains("period") && sql.contains("bonus_term") && sql.contains("status"));
            query.getParamNameValuePairs().values().stream().filter(Integer.class::isInstance)
                    .map(Integer.class::cast).forEach(terms::add);
            return true;
        });
        // 仅授权本员工，模拟在职档案锁。
        var staff = Mockito.mock(PersonnelService.class);
        Mockito.when(staff.employeeNames(List.of(7L), true)).thenReturn(Map.of(7L, "示例员工"));
        // 固定全部门范围，单列授予查看和新增。
        var resolver = Mockito.mock(DataScopeResolver.class);
        Mockito.when(resolver.resolve(DataScopeTypeEnum.PERFORMANCE_ACCOUNT))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 8L, List.of()));
        var fields = Mockito.mock(FieldAccess.class);
        Mockito.when(fields.canView(Mockito.anyString(), Mockito.anyString())).thenReturn(true);
        Mockito.when(fields.canEdit(Mockito.anyString(), Mockito.anyString())).thenReturn(true);
        // 测试上下文提供业务操作权限，字段仍须逐个验证。
        var user = Mockito.mock(RequestUser.class);
        Mockito.when(user.getAdministratorFlag()).thenReturn(true);
        Mockito.when(user.getDepartmentId()).thenReturn(3L);
        var service = new PerformanceService(null, accounts, null, null, null, staff, null,
                null, null, resolver, fields, null, null, null, null);
        try {
            // 同一份旧版请求先不填期次，再填第二期，依次核对实际占用条件。
            RequestUtil.setRequestUser(user);
            var input = new PerformanceAccountDTO();
            input.setEmployeeId(7L);
            input.setPeriod("2026-12");
            assertThrows(BusinessException.class, () -> service.createAccount(input));
            input.setBonusTerm(2);
            assertThrows(BusinessException.class, () -> service.createAccount(input));
            assertEquals(List.of(1, 2), terms);
            // 失去新增权之后，即使拥有业务操作权也不得查询指定期次的占用情况。
            Mockito.when(fields.canEdit("performanceAccountCreate", "bonusTerm")).thenReturn(false);
            assertThrows(BusinessException.class, () -> service.createAccount(input));
            assertEquals(List.of(1, 2), terms);
        } finally {
            // 释放测试登录上下文，避免污染其他授权用例。
            RequestUtil.remove();
        }
    }

    /** 注册查看、新增与导出 -> 验证映射完整，定位字段不会生成写权。 */
    @Test
    void permissionCatalogIsComplete() {
        // 独立初始化权限目录，不能遗漏导出或人员别名。
        assertDoesNotThrow(() -> new FieldAccess(PerformanceAccountVO.class, PerformanceAccountVO.Create.class,
                PerformanceRuleVO.class, PerformanceRuleVO.Create.class, PerformanceRuleExcelVO.class, PerformanceAccountExcelVO.class));
    }

    /** 无会话时不得进入数据库 -> 外部服务取数也不例外。 */
    @Test
    void unauthenticatedCommandsFailBeforeDataAccess() {
        // 所有依赖留空用于证明没有未经授权的查询或落库。
        var service = new PerformanceService(null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null);
        var command = new PerformanceActionDTO(12L, 1);
        // 新入口同样必须先检查批量授权。
        assertThrows(BusinessException.class, () -> service.approveBatch(new PerformanceActionDTO.Batch(List.of(command))));
        assertThrows(BusinessException.class, () -> service.createBonusBatch(new PerformanceAccountDTO.Batch(List.of())));
        assertThrows(BusinessException.class, () -> service.generateBatch(new PerformanceAccountDTO.Batch(List.of())));
        assertThrows(BusinessException.class, () -> service.approveAccount(command));
        assertThrows(BusinessException.class, () -> service.unapproveAccount(command));
        assertThrows(BusinessException.class, () -> service.reopenAccount(command));
        assertThrows(BusinessException.class, () -> service.removeAccount(command));
        assertThrows(BusinessException.class, () -> service.rewardTotal(12L, "2026-12", true));
        assertTrue(service.rewardVisible(List.of(1L), "2026-12").isEmpty());
    }

    /** 生成与释放走同一占用列 -> 订单反向检查不得改变原有在办任务的正常结案流程。 */
    @Test
    void reversalChecksTheOccupiedTaskOnly() {
        // 仅生成 SQL 条件，不访问数据库。
        var assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "performance");
        assistant.setCurrentNamespace(OrderTaskDao.class.getName());
        TableInfoHelper.initTableInfo(assistant, OrderTaskEntity.class);
        var conditions = new ArrayList<String>();
        var task = Mockito.mock(OrderTaskDao.class, invocation -> {
            // 拦截查询，同时保留真实的反向保护方法。
            if (invocation.getMethod().getName().equals("selectList")) {
                Wrapper<OrderTaskEntity> wrapper = invocation.getArgument(0);
                conditions.add(wrapper.getSqlSegment());
                return List.of(new OrderTaskEntity());
            }
            return invocation.callRealMethod();
        });
        // 普通结案只检查在办任务，不要求先冲销已核算工资。
        assertTrue(task.references(8L, false));
        assertFalse(conditions.getFirst().contains("performance_account"));
        assertTrue(task.performanceOccupied(8L));
        assertTrue(conditions.getLast().contains("pa.occupied_task=trade_order_task.id"));
        assertTrue(conditions.getLast().contains("production_id"));
    }

    /** 拒绝负数页长和未授权旧排序，不能通过列表绕过工资字段。 */
    @Test
    void listRejectsRawSortAndUnboundedPage() {
        // 页长小于零可能关闭分页。
        var query = new PageParam();
        query.setPageNum(1L);
        query.setPageSize(-1L);
        assertThrows(BusinessException.class, () -> PerformanceService.page(query));
        query.setPageSize(20L);
        assertEquals(20L, PerformanceService.page(query).getSize());
        // 受控金额只能从表头白名单进入。
        var sort = new PageParam.SortItem();
        sort.setColumn("actual_amount");
        sort.setIsAsc(false);
        query.setSortItemList(List.of(sort));
        assertThrows(BusinessException.class, () -> PerformanceService.page(query));
    }

    /** 只解析映射文件，不连接数据库 -> 验证加锁只允许已授权来源。 */
    @Test
    void sourceLockSqlEnforcesScopeAndStatus() throws Exception {
        // 使用与业务一致的 MyBatis 解析器获取最终 SQL。
        var cfg = new MybatisConfiguration();
        // 只读取生产映射及其公用款号片段，其他领域语句无需解析。
        for (String xml : List.of("mapper/system/design/PageRecordDao.xml", "mapper/business/product/item/ProductItemDao.xml",
                "mapper/business/performance/PerformanceAccountDao.xml")) {
            try (var stream = Resources.getResourceAsStream(xml)) {
                new XMLMapperBuilder(stream, cfg, xml, cfg.getSqlFragments()).parse();
            }
        }
        // 部门与本人取并集，订单状态和调整条件不能被 OR 绕开。
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 4L, List.of(8L, 12L));
        var statement = cfg.getMappedStatement(PerformanceAccountDao.class.getName() + ".lockOrder", false);
        var sql = statement.getBoundSql(Map.of("id", 3L, "scope", scope, "active", true)).getSql();
        assertTrue(sql.contains("department_id IN") && sql.contains("OR create_by") && sql.contains("adjustment_status"));
        assertTrue(sql.contains("FOR UPDATE"));
        // 缺少范围时拒绝锁取款号。
        var item = cfg.getMappedStatement(PerformanceAccountDao.class.getName() + ".lockMinutes", false);
        var denied = item.getBoundSql(Map.of("id", 7L)).getSql();
        assertTrue(denied.contains("1 = 0") && denied.contains("FOR SHARE"));
        assertFalse(sql.contains("design_flag"));
        // 只授正式款时仍按归属与款类交集锁工时，订单锁不应带出款号列。
        var formal = scope.withProductStage(ResolvedDataScope.ProductStage.FORMAL);
        var locked = item.getBoundSql(Map.of("id", 7L, "scope", formal)).getSql();
        assertTrue(locked.contains("OR create_by") && locked.contains("product_item.design_flag = 0"));
        var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 4L, List.of());
        assertTrue(item.getBoundSql(Map.of("id", 7L, "scope", all)).getSql().contains("AND 1 = 0"));
    }

    /** 解析列表来源过滤条件 -> 对照全部门、本人兼部门和无阶段三种范围。 */
    @Test
    void performanceItemStageRestrictsEveryOwnershipBranch() {
        var resolver = Mockito.mock(DataScopeResolver.class);
        var service = new PerformanceService(null, null, null, null, null, null, null,
                null, null, resolver, null, null, null, null, null);
        var all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 4L, List.of());
        var union = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 4L, List.of(5L));
        // 同一请求的不同读取独立取授权，禁用后不能沿用旧阶段。
        Mockito.when(resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM)).thenReturn(
                all.withProductStage(ResolvedDataScope.ProductStage.DESIGN),
                union.withProductStage(ResolvedDataScope.ProductStage.BOTH),
                all.withProductStage(ResolvedDataScope.ProductStage.NONE));
        var args = new ArrayList<Long>();
        String design = ReflectionTestUtils.invokeMethod(service, "scopeCondition", DataScopeTypeEnum.PRODUCT_ITEM, "i", args);
        assertEquals("i.design_flag = 1", design);
        String both = ReflectionTestUtils.invokeMethod(service, "scopeCondition", DataScopeTypeEnum.PRODUCT_ITEM, "i", args);
        assertEquals("(i.create_by={0} OR i.department_id IN ({1})) AND i.design_flag IN (0, 1)", both);
        assertEquals(List.of(4L, 5L), args);
        String denied = ReflectionTestUtils.invokeMethod(service, "scopeCondition", DataScopeTypeEnum.PRODUCT_ITEM, "i", args);
        assertEquals("0 = 1", denied);
    }
}
