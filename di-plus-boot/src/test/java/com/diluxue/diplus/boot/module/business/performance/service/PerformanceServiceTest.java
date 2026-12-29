package com.diluxue.diplus.boot.module.business.performance.service;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.PageParam;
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
        var xml = "mapper/business/performance/PerformanceAccountDao.xml";
        try (var stream = Resources.getResourceAsStream(xml)) {
            new XMLMapperBuilder(stream, cfg, xml, cfg.getSqlFragments()).parse();
        }
        // 部门与本人取并集，订单状态和调整条件不能被 OR 绕开。
        var scope = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 4L, List.of(8L, 12L));
        var statement = cfg.getMappedStatement(PerformanceAccountDao.class.getName() + ".lockOrder");
        var sql = statement.getBoundSql(Map.of("id", 3L, "scope", scope, "active", true)).getSql();
        assertTrue(sql.contains("department_id IN") && sql.contains("OR create_by") && sql.contains("adjustment_status"));
        assertTrue(sql.contains("FOR UPDATE"));
        // 缺少范围时拒绝锁取款号。
        var item = cfg.getMappedStatement(PerformanceAccountDao.class.getName() + ".lockMinutes");
        var denied = item.getBoundSql(Map.of("id", 7L)).getSql();
        assertTrue(denied.contains("1 = 0") && denied.contains("FOR SHARE"));
    }
}
