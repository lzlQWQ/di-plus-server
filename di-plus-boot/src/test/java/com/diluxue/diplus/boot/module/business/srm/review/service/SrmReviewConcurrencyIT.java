package com.diluxue.diplus.boot.module.business.srm.review.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.MybatisPlusFillHandler;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageSendDTO;
import com.diluxue.diplus.base.module.support.message.service.BusinessMessageService;
import com.diluxue.diplus.boot.module.business.srm.review.dao.SrmReviewDao;
import com.diluxue.diplus.boot.module.business.srm.review.dao.SrmReviewResultDao;
import com.diluxue.diplus.boot.module.business.srm.review.domain.dto.SrmReviewUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.review.domain.entity.SrmReviewEntity;
import com.diluxue.diplus.boot.module.business.srm.review.domain.vo.SrmReviewVO;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 供应商评估真实 MySQL 8 事务回归。仅接受本机一次性 srm_review_it 空库，结束后由启动方移除容器。
 * 设置 DIPLUS_SRM_IT_PORT 和 DIPLUS_SRM_IT_PASSWORD 后显式运行，普通单元测试不需要数据库。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Tag("integration")
class SrmReviewConcurrencyIT {

    /** 首个自然半年边界，模拟正式合作后的首个复评期。 */
    private static final LocalDate JULY = LocalDate.of(2026, 7, 1);
    /** 第二个边界，跨年未结任务需先完成原期。 */
    private static final LocalDate JANUARY = JULY.plusMonths(6);
    /** 调度配置只在测试实例生效。 */
    private final SrmRuleService rules = mock(SrmRuleService.class);
    /** 截获站内信，不产生外部投递。 */
    private final BusinessMessageService messages = mock(BusinessMessageService.class);
    /** 通过同一个连接源开启独立保持事务。 */
    private TransactionTemplate transaction;
    /** 真实 Mapper 用于校验数据库提交状态。 */
    private SrmReviewDao tasks;
    /** 真实完成凭据 Mapper，验证唯一键及回滚。 */
    private SrmReviewResultDao results;
    /** 原有调度入口与手工处理实现。 */
    private SrmReviewService service;

    /** 限定回环空库 -> 加载正式评估增量与精简关联数据 -> 建立真实事务与 Mapper。 */
    @BeforeEach
    void start() throws Exception {
        // 端口必须为显式指定的临时端口，不能回退到项目数据源。
        String port = System.getenv("DIPLUS_SRM_IT_PORT");
        // 一次性测试账号只访问本容器中的专用库。
        String password = System.getenv("DIPLUS_SRM_IT_PASSWORD");
        // 未配置独占环境的普通单测不访问数据库。
        Assumptions.assumeTrue(port != null && password != null);
        // 拒绝主机、路径和额外 JDBC 参数。
        assertTrue(port.matches("[1-9][0-9]{3,4}") && Integer.parseInt(port) <= 65535);
        // 固定本机、库名和专用测试用户名，所有工作线程使用独立连接。
        var db = new DriverManagerDataSource("jdbc:mysql://127.0.0.1:" + port
                + "/srm_review_it?connectionTimeZone=Asia/Shanghai&connectTimeout=5000&socketTimeout=15000",
                "srm_review_it", password);
        // 重跑须重新准备空容器，避免清理已有记录或误用开发库。
        assertEquals(0, new JdbcTemplate(db).queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()", Integer.class));
        // 同时兼容模块和仓库根目录下的 JUnit 执行方式。
        Path root = Files.isDirectory(Path.of("sql/mysql")) ? Path.of(".") : Path.of("..");
        // 直接使用正式评估表及唯一键，关联数据只使用当前场景的最少来源。
        var schema = new ResourceDatabasePopulator(
                new FileSystemResource(root.resolve("sql/mysql/migration/versions/V20261229.121__srm_review.sql")),
                new FileSystemResource(root.resolve("sql/mysql/migration/versions/V20261229.133__srm_review_scan.sql")),
                new ClassPathResource("srm/review-it.sql"));
        // 中文分类和名称按 UTF-8 建立。
        schema.setSqlScriptEncoding("UTF-8");
        schema.execute(db);
        // 注册真实乐观锁，确保状态变更与生产使用相同的版本递增规则。
        var config = new MybatisConfiguration();
        var plugins = new MybatisPlusInterceptor();
        plugins.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        config.addInterceptor(plugins);
        // 注册统一的审计字段填充，定时任务没有人工身份。
        var global = new GlobalConfig().setDbConfig(new GlobalConfig.DbConfig())
                .setMetaObjectHandler(new MybatisPlusFillHandler());
        // 使用应用的组合锁、任务查询和通知认领 SQL。
        var factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(db);
        factory.setConfiguration(config);
        factory.setGlobalConfig(global);
        factory.setMapperLocations(new ClassPathResource("mapper/business/srm/review/SrmReviewDao.xml"));
        // 完成凭据仅调用标准 MP 方法。
        var sql = factory.getObject();
        sql.getConfiguration().addMapper(SrmReviewResultDao.class);
        // Spring 按线程复用事务中的真实连接。
        var session = new SqlSessionTemplate(sql);
        tasks = session.getMapper(SrmReviewDao.class);
        results = session.getMapper(SrmReviewResultDao.class);
        // 手工保持模拟原服务的独立读已提交事务。
        var manager = new DataSourceTransactionManager(db);
        transaction = new TransactionTemplate(manager);
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        // 员工身份与公司配置仅在当前用例中生效，保留真实字段授权及持久化。
        service = new SrmReviewService(tasks, results, rules,
                new FieldAccess(SrmReviewVO.class, SrmReviewUpdateDTO.class), mock(PageDesignService.class),
                mock(UserService.class), messages, manager, null, null);
        // 固定自然半年，截止日为期初后两天。提醒与保持允许，日扫初始关闭。
        when(rules.reviewMode()).thenReturn("HALF_YEAR");
        when(rules.reviewDueDays()).thenReturn(2);
        when(rules.enabled("REVIEW_REMINDER")).thenReturn(true);
        when(rules.enabled("REVIEW_KEEP")).thenReturn(true);
        // 维护人负责双中心，另一名评分员仅负责开发。
        when(rules.canScore(anyString(), eq(3L))).thenReturn(true);
        when(rules.canScore("DEV", 4L)).thenReturn(true);
    }

    /** 结束用例 -> 清除线程身份及权限回调。 */
    @AfterEach
    void clearIdentity() {
        // 不把模拟员工身份带入后续测试。
        RequestUtil.remove();
    }

    /** 并行执行相同操作 -> 两个工作线程独立固定业务日期并同时起跑 -> 等待全部事务结束。 */
    private List<Integer> race(LocalDate day, Callable<Integer> operation) throws Exception {
        // 两个线程必须均已就绪，才能开始争用同一条供货组合。
        var barrier = new CyclicBarrier(2);
        // 使用两个独立事务线程，超时或断言失败均传递到调用方。
        Callable<Integer> work = () -> {
            // 只固定当前工作线程的业务日期，不调整数据库或操作系统时间。
            try (var clock = mockStatic(DateUtil.class, CALLS_REAL_METHODS)) {
                // 保持和补扫均使用本次模拟日期。
                clock.when(DateUtil::today).thenReturn(day);
                // 先等待另一线程就绪，再发起真实数据库事务。
                barrier.await(10, TimeUnit.SECONDS);
                return operation.call();
            } finally {
                // 工作线程退出前清理本次身份。
                RequestUtil.remove();
            }
        };
        // 发起同一组合的两份请求，等待双方分别给出结果。
        var pool = Executors.newFixedThreadPool(2);
        try {
            // 两次提交先后进入不同的池线程。
            var first = pool.submit(work);
            var second = pool.submit(work);
            // 任意一项失败都不能静默算作并发通过。
            return List.of(first.get(35, TimeUnit.SECONDS), second.get(35, TimeUnit.SECONDS));
        } finally {
            // 避免测试失败后残留线程占用连接。
            pool.shutdownNow();
        }
    }

    /** 模拟普通员工请求 -> 分配指定权限 -> 按中心及关系单独检验授权。 */
    private void actor(long id, boolean editable) {
        // 同一线程切换员工时不复用上一个请求的权限。
        RequestUtil.remove();
        // 绑定非管理员身份。
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(id);
        RequestUtil.setRequestUser(user);
        // 权限不含主档和分类查询，以便验证来源投影。
        var grants = new UserPermission();
        grants.setPermissionList(List.of("srm:review:query", "srm:review:keep"));
        // 保持说明修改权单独控制，其他字段只提供必要查看权。
        grants.setFieldPermissions(List.of("kind", "center", "status", "inApproval", "reason", "archiveName", "categoryPath")
                .stream().map(field -> new UserPermission.FieldGrant("srmReview", field, true,
                        editable && "reason".equals(field))).toList());
        RequestUtil.setPermissionSource(() -> grants);
    }

    /** 仅提交允许的定位键、版本和说明 -> 按手工保持原分的事务边界提交。 */
    private void keep(SrmReviewEntity row, String reason) {
        // 使用原始版本，重放时不得读取最新版本代替请求值。
        var input = new SrmReviewUpdateDTO();
        input.setId(row.getId());
        input.setVersion(row.getVersion());
        input.setReason(reason);
        // 直接进入事务内部方法，跳过 Web 层但保留数据库锁和业务授权。
        transaction.executeWithoutResult(status -> service.keepOne(input, false));
    }

    /** 按中心读取指定起日对应的唯一任务 -> 校验日期和状态。 */
    private SrmReviewEntity row(LocalDate period, String center) {
        // 使用真实数据库主键和状态，防止误读上周期。
        return tasks.selectOne(Wrappers.lambdaQuery(SrmReviewEntity.class)
                .eq(SrmReviewEntity::getPeriodStart, period).eq(SrmReviewEntity::getCenter, center));
    }

    /** 复评边界前不开单 -> 同期并发只派两中心各一张 -> 逾期和跨年不重复 -> 授权保持后才建下一期。 */
    @Test
    void dailyAcrossHalfYearsWithConcurrentReplayAndRoleChanges() throws Exception {
        // 核对真实入口的调度表达式与业务时区，业务日期由测试线程固定。
        var scheduled = SrmReviewService.class.getMethod("daily").getAnnotation(Scheduled.class);
        assertEquals(DateUtil.TIME_ZONE_ID, scheduled.zone());
        assertEquals("0 10 0 * * *", scheduled.cron());
        // 开关关闭时即使到了复评期也不能生成任务。
        try (var clock = mockStatic(DateUtil.class, CALLS_REAL_METHODS)) {
            // 确认开关和日期两项条件独立生效。
            clock.when(DateUtil::today).thenReturn(JULY);
            service.daily();
            assertEquals(0L, tasks.selectCount(null));
            // 正式合作当期已完成人工评分，无需首评。
            when(rules.enabled("REVIEW_SCAN")).thenReturn(true);
            clock.when(DateUtil::today).thenReturn(JULY.minusDays(1));
            service.daily();
            assertEquals(0L, tasks.selectCount(null));
        }
        // 真实双事务争抢同一组合，不允许依靠吞掉重复键异常表现为成功。
        var counts = race(JULY, () -> {
            // 补扫进入与 daily 相同的扫描方法，额外核对成功和失败计数。
            var report = service.scan();
            assertEquals(1, report.processed());
            assertEquals(0, report.failed());
            return report.sent();
        });
        // 两个中心共两份通知，即使两个线程交替领取也不重复。
        assertEquals(2, counts.stream().mapToInt(Integer::intValue).sum());
        assertEquals(2L, tasks.selectCount(null));
        // 读取刚生成的两个中心，确认起日、截止日和接收人。
        var dev = row(JULY, "DEV");
        var supply = row(JULY, "SUPPLY");
        assertEquals(JULY.plusDays(2), dev.getDueDate());
        assertEquals(6L, dev.getReceiverId());
        assertEquals(3L, dev.getOwnerId());
        assertEquals(1, supply.getNoticeStage());
        // 截止日还未逾期，次日补扫只推进一次提醒阶段。
        try (var clock = mockStatic(DateUtil.class, CALLS_REAL_METHODS)) {
            // 多次执行日扫，确认逾期日与年界均不导致重复建单。
            clock.when(DateUtil::today).thenReturn(JULY.plusDays(2));
            service.daily();
            verify(messages, times(2)).sendMessage(any(BusinessMessageSendDTO.class));
            // 次日开始逾期，已发送的普通通知不会阻止逾期提醒。
            clock.when(DateUtil::today).thenReturn(JULY.plusDays(3));
            service.daily();
            assertEquals(2, row(JULY, "DEV").getNoticeStage());
            // 跨年仍保留旧任务，不能省略未办的中心。
            clock.when(DateUtil::today).thenReturn(JANUARY);
            service.daily();
            assertEquals(2L, tasks.selectCount(null));
            verify(messages, times(4)).sendMessage(any(BusinessMessageSendDTO.class));
        }
        // 无关联员工即使持有查询及保持操作权，也不能读取这两张任务。
        actor(5L, true);
        assertThrows(BusinessException.class, () -> service.queryDetail(dev.getId()));
        // 仅开发评分员可查本中心，无供方与分类来源权限时不展示原始值。
        actor(4L, true);
        var view = service.queryDetail(dev.getId());
        assertNull(view.getArchiveName());
        assertNull(view.getCategoryPath());
        assertFalse(view.getCanKeep());
        assertThrows(BusinessException.class, () -> service.queryDetail(supply.getId()));
        assertThrows(BusinessException.class, () -> keep(dev, "非维护人"));
        // 引入人能接到提醒，不能替代当前维护人确认原分。
        actor(6L, true);
        assertFalse(service.queryDetail(supply.getId()).getCanKeep());
        assertThrows(BusinessException.class, () -> keep(supply, "接收人代办"));
        // 当前维护人缺少说明修改权时，保持按钮和直接调用同时拒绝。
        actor(3L, false);
        assertFalse(service.queryDetail(dev.getId()).getCanKeep());
        assertThrows(BusinessException.class, () -> keep(dev, "字段只读"));
        assertEquals(0L, results.selectCount(null));
        // 同一维护人在两个终端重复提交完全一致的请求。
        race(JANUARY, () -> {
            // 双中心授权与保持说明授权均满足。
            actor(3L, true);
            keep(dev, "开发中心已复核");
            return 1;
        });
        // 状态、版本和完成凭据只推进一次，供应链中心仍未完成。
        assertEquals("KEPT", row(JULY, "DEV").getStatus());
        assertEquals(1, row(JULY, "DEV").getVersion());
        assertEquals("PENDING", row(JULY, "SUPPLY").getStatus());
        assertEquals(1L, results.selectCount(null));
        assertEquals(2L, tasks.selectCount(null));
        // 原请求版本改写说明不属于幂等重试，应被拒绝。
        actor(3L, true);
        assertThrows(BusinessException.class, () -> keep(dev, "替换原说明"));
        assertEquals("开发中心已复核", results.selectOne(null).getReason());
        // 跨年补办最后一方，重复请求也只建两张次年任务。
        race(JANUARY, () -> {
            // 复核同一版本下的两次有效保持。
            actor(3L, true);
            keep(supply, "供应链已复核");
            return 1;
        });
        // 跨年新任务不得继承已结状态或上期提醒阶段。
        assertEquals(2L, results.selectCount(null));
        assertEquals(4L, tasks.selectCount(null));
        assertEquals("PENDING", row(JANUARY, "DEV").getStatus());
        assertEquals(1, row(JANUARY, "SUPPLY").getNoticeStage());
        verify(messages, times(6)).sendMessage(any(BusinessMessageSendDTO.class));
    }
}
