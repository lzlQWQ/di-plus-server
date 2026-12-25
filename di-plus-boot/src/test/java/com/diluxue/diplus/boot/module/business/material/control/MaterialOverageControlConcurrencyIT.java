package com.diluxue.diplus.boot.module.business.material.control;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao;
import com.diluxue.diplus.boot.module.business.material.control.dao.MaterialOverageControlDao;
import com.diluxue.diplus.boot.module.business.material.control.domain.bo.MaterialOverageControlPreparedBO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlBatchSaveDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.dto.MaterialOverageControlRowDTO;
import com.diluxue.diplus.boot.module.business.material.control.domain.entity.MaterialOverageControlEntity;
import com.diluxue.diplus.boot.module.business.material.control.service.impl.MaterialOverageControlServiceImpl;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.partner.archive.dao.PartnerArchiveDao;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 物料超数控制真实 MySQL 8 双事务并发防重叠集成测试（覆盖 R05-A 全部 6 组并发场景）。
 *
 * <p>通过环境变量 {@code DIPLUS_IT_MYSQL_URL}（或回退 {@code HY_TEST_MYSQL_URL}）、
 * {@code DIPLUS_IT_MYSQL_USERNAME}（或 {@code HY_TEST_MYSQL_USERNAME}）、
 * {@code DIPLUS_IT_MYSQL_PASSWORD}（或 {@code HY_TEST_MYSQL_PASSWORD}）连接隔离 MySQL 8 测试库；
 * 未配置时优雅跳过以保证离线单测不误红。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Tag("integration")
class MaterialOverageControlConcurrencyIT {

    /** 测试数据专属供应商标识前缀，隔离同库其他记录。 */
    private static final long TEST_TAG_PROVIDER_BASE = 990_000_000L;

    private static HikariDataSource dataSource;
    private static DataSourceTransactionManager txManager;
    private static MaterialOverageControlDao controlDao;
    private static MaterialOverageControlServiceImpl service;

    @BeforeAll
    static void initMysql() throws Exception {
        String url = firstEnv("DIPLUS_IT_MYSQL_URL", "HY_TEST_MYSQL_URL");
        String username = firstEnv("DIPLUS_IT_MYSQL_USERNAME", "HY_TEST_MYSQL_USERNAME");
        String password = firstEnv("DIPLUS_IT_MYSQL_PASSWORD", "HY_TEST_MYSQL_PASSWORD");
        Assumptions.assumeTrue(url != null && !url.isBlank() && username != null && password != null,
                "未配置隔离 MySQL 8 测试库环境变量（DIPLUS_IT_MYSQL_URL），跳过真实双事务并发集成测试");

        HikariConfig hikari = new HikariConfig();
        hikari.setJdbcUrl(url);
        hikari.setUsername(username);
        hikari.setPassword(password);
        hikari.setMaximumPoolSize(6);
        hikari.setConnectionTimeout(5_000);
        dataSource = new HikariDataSource(hikari);

        // 确认目标隔离库存在 material_overage_control 表（不含删表语句）
        try (Connection conn = dataSource.getConnection(); Statement st = conn.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS `material_overage_control` (
                      `id` bigint(20) unsigned NOT NULL,
                      `bill_type` tinyint unsigned NOT NULL,
                      `provider_id` bigint(20) unsigned NOT NULL DEFAULT 0,
                      `mate_type` tinyint unsigned NOT NULL DEFAULT 1,
                      `material_id` bigint(20) unsigned NOT NULL DEFAULT 0,
                      `category_id` bigint(20) unsigned NOT NULL DEFAULT 0,
                      `data_type` tinyint unsigned NOT NULL,
                      `super_number_type` tinyint unsigned NOT NULL DEFAULT 1,
                      `sort_order` int unsigned NOT NULL DEFAULT 0,
                      `min_qty` decimal(14,4) unsigned DEFAULT NULL,
                      `max_qty` decimal(14,4) unsigned DEFAULT NULL,
                      `control_type` tinyint unsigned NOT NULL DEFAULT 1,
                      `over_rate` decimal(10,4) unsigned DEFAULT NULL,
                      `over_qty` decimal(14,4) unsigned DEFAULT NULL,
                      `over_limit` decimal(14,4) unsigned DEFAULT NULL,
                      `remark` varchar(500) NOT NULL DEFAULT '',
                      `check_state` tinyint unsigned NOT NULL DEFAULT 0,
                      `check_by` bigint(20) unsigned DEFAULT NULL,
                      `check_time` datetime DEFAULT NULL,
                      `active_exact_range_key` varchar(180) GENERATED ALWAYS AS (CASE WHEN deleted = 0 THEN CONCAT(bill_type, ':', provider_id, ':', mate_type, ':', material_id, ':', category_id, ':', data_type, ':', COALESCE(CAST(min_qty AS CHAR), 'NULL'), ':', COALESCE(CAST(max_qty AS CHAR), 'NULL')) ELSE NULL END) STORED,
                      `version` int unsigned NOT NULL DEFAULT 0,
                      `deleted` tinyint unsigned NOT NULL DEFAULT 0,
                      `create_by` bigint(20) unsigned NOT NULL DEFAULT 0,
                      `create_time` datetime NOT NULL,
                      `update_by` bigint(20) unsigned NOT NULL DEFAULT 0,
                      `update_time` datetime DEFAULT NULL,
                      PRIMARY KEY (`id`),
                      UNIQUE KEY `uk_active_exact_range` (`active_exact_range_key`),
                      KEY `idx_dimension` (`bill_type`, `provider_id`, `mate_type`, `material_id`, `category_id`, `data_type`, `deleted`),
                      KEY `idx_material_id` (`material_id`, `deleted`),
                      KEY `idx_category_id` (`category_id`, `deleted`),
                      KEY `idx_provider_id` (`provider_id`, `deleted`)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_cs
                    """);
        }

        txManager = new DataSourceTransactionManager(dataSource);
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        configuration.addInterceptor(interceptor);

        GlobalConfig globalConfig = new GlobalConfig();
        globalConfig.setDbConfig(new GlobalConfig.DbConfig()
                .setLogicDeleteField("deleted")
                .setLogicDeleteValue("1")
                .setLogicNotDeleteValue("0"));
        GlobalConfigUtils.setGlobalConfig(configuration, globalConfig);

        MybatisSqlSessionFactoryBean factoryBean = new MybatisSqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);
        factoryBean.setConfiguration(configuration);
        factoryBean.setGlobalConfig(globalConfig);
        factoryBean.setMapperLocations(new ClassPathResource("mapper/business/material/MaterialOverageControlDao.xml"));
        SqlSessionFactory sqlSessionFactory = factoryBean.getObject();
        sqlSessionFactory.getConfiguration().addMapper(MaterialOverageControlDao.class);

        SqlSessionTemplate sqlSessionTemplate = new SqlSessionTemplate(sqlSessionFactory);
        controlDao = sqlSessionTemplate.getMapper(MaterialOverageControlDao.class);

        FieldAccess fieldAccess = MvcConfig.fieldAccess();
        DataScopeResolver scopeResolver = mock(DataScopeResolver.class);
        when(scopeResolver.resolve(any()))
                .thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 1L, List.of(), null, List.of()));

        service = new MaterialOverageControlServiceImpl(
                fieldAccess, scopeResolver,
                mock(PartnerArchiveDao.class), mock(MaterialItemDao.class),
                mock(MaterialCategoryDao.class), mock(DictDataDao.class),
                mock(UserService.class), mock(DataChangeLogDao.class),
                mock(AuditEventPublisher.class));
        ReflectionTestUtils.setField(service, "pageFields", org.mockito.Mockito.mock(PageDesignService.class));
        ReflectionTestUtils.setField(service, "baseMapper", controlDao);
        ReflectionTestUtils.setField(service, "entityClass", MaterialOverageControlEntity.class);
    }

    @AfterAll
    static void closeMysql() {
        if (dataSource != null) {
            cleanTestRows();
            dataSource.close();
        }
    }

    @BeforeEach
    void cleanBeforeEach() {
        cleanTestRows();
    }

    /** 场景 1：空维度部分重叠 (0, 100] 与 (50, 150] 并发提交 -> 最多一成功且库内无重叠。 */
    @Test
    void scenario1EmptyDimensionPartialOverlapAllowsAtMostOneSuccess() throws Exception {
        ConcurrentOutcome outcome = runTwoInRepeatableRead(
                () -> service.saveBatch(materialBatch(1, new BigDecimal("0"), new BigDecimal("100"))),
                () -> service.saveBatch(materialBatch(1, new BigDecimal("50"), new BigDecimal("150")))
        );
        assertTrue(outcome.successCount() <= 1, "空维度重叠区间最多允许一个事务成功");
        assertEquals(1, outcome.successCount(), "应有一个事务成功提交");
        assertDimensionNonOverlapping(2, 0L, 1, 0L, 0L, 1);
    }

    /** 场景 2：同无界区间 (null, null] 与 (null, null] 并发提交 -> 最多一成功（uk_active_exact_range 兜底）。 */
    @Test
    void scenario2SameUnboundedIntervalAllowsAtMostOneSuccess() throws Exception {
        ConcurrentOutcome outcome = runTwoInRepeatableRead(
                () -> service.saveBatch(materialBatch(2, null, null)),
                () -> service.saveBatch(materialBatch(2, null, null))
        );
        assertEquals(1, outcome.successCount(), "同无界区间并发必须最多一成功");
        assertDimensionNonOverlapping(2, 0L, 1, 0L, 0L, 2);
    }

    /** 场景 3：同维度相邻不重叠 (0, 100] 与 (100, 200] 并发 -> 允许首次锁冲突，失败方刷新重提后双双共存。 */
    @Test
    void scenario3AdjacentNonOverlappingAllowsConflictThenRetrySucceeds() throws Exception {
        Runnable taskA = () -> service.saveBatch(materialBatch(3, new BigDecimal("0"), new BigDecimal("100")));
        Runnable taskB = () -> service.saveBatch(materialBatch(3, new BigDecimal("100"), new BigDecimal("200")));
        ConcurrentOutcome outcome = runTwoInRepeatableRead(taskA, taskB);
        assertTrue(outcome.successCount() >= 1, "至少一方应成功");
        if (outcome.firstError() != null) {
            assertConflictOrBusinessError(outcome.firstError());
            runInRepeatableRead(taskA);
        }
        if (outcome.secondError() != null) {
            assertConflictOrBusinessError(outcome.secondError());
            runInRepeatableRead(taskB);
        }
        assertEquals(2, countActiveRows(2, 0L, 1, 0L, 0L, 3));
        assertDimensionNonOverlapping(2, 0L, 1, 0L, 0L, 3);
    }

    /** 场景 4：不同维度同区间 (0, 100]（dataType=4 vs dataType=5）并发 -> 双方全部成功共存。 */
    @Test
    void scenario4DifferentDimensionsSameIntervalBothSucceed() throws Exception {
        ConcurrentOutcome outcome = runTwoInRepeatableRead(
                () -> service.saveBatch(materialBatch(4, new BigDecimal("0"), new BigDecimal("100"))),
                () -> service.saveBatch(materialBatch(5, new BigDecimal("0"), new BigDecimal("100")))
        );
        assertEquals(2, outcome.successCount(), "不同维度同区间互不阻塞，应双双成功");
        assertEquals(1, countActiveRows(2, 0L, 1, 0L, 0L, 4));
        assertEquals(1, countActiveRows(2, 0L, 1, 0L, 0L, 5));
    }

    /** 场景 5：保存与导入并发同维度重叠区间 -> 最多一成功且库内无重叠。 */
    @Test
    void scenario5SaveAndImportConcurrentOverlapAllowsAtMostOneSuccess() throws Exception {
        MaterialOverageControlPreparedBO bo = new MaterialOverageControlPreparedBO();
        bo.setRowNumber(2);
        bo.setBillType(2);
        bo.setProviderId(0L);
        bo.setMateType(1);
        bo.setMaterialId(0L);
        bo.setCategoryId(0L);
        bo.setDataType(6);
        bo.setSuperNumberType(1);
        bo.setSortOrder(0);
        bo.setMinQty(new BigDecimal("40"));
        bo.setMaxQty(new BigDecimal("120"));
        bo.setControlType(1);
        bo.setOverQty(new BigDecimal("5"));
        bo.setRemark("IT_CONCURRENCY");

        ConcurrentOutcome outcome = runTwoInRepeatableRead(
                () -> service.saveBatch(materialBatch(6, new BigDecimal("0"), new BigDecimal("100"))),
                () -> service.saveImported(List.of(bo))
        );
        assertEquals(1, outcome.successCount(), "保存与导入并发重叠区间最多一成功");
        assertDimensionNonOverlapping(2, 0L, 1, 0L, 0L, 6);
    }

    /** 场景 6：修改维度并发（两条既有记录分别从 dataType=7 与 dataType=8 同时改入 dataType=9 且区间重叠）-> 最终无重叠。 */
    @Test
    void scenario6ConcurrentDimensionChangeMaintainsNonOverlappingTarget() throws Exception {
        long id1 = insertSeedRow(7, new BigDecimal("0"), new BigDecimal("100"));
        long id2 = insertSeedRow(8, new BigDecimal("50"), new BigDecimal("150"));

        MaterialOverageControlBatchSaveDTO move1 = updateDataTypeBatch(id1, 0, 9);
        MaterialOverageControlBatchSaveDTO move2 = updateDataTypeBatch(id2, 0, 9);

        ConcurrentOutcome outcome = runTwoInRepeatableRead(
                () -> service.saveBatch(move1),
                () -> service.saveBatch(move2)
        );
        assertTrue(outcome.successCount() <= 1, "并发迁入同一目标维度且区间重叠，最多一成功");
        assertDimensionNonOverlapping(2, 0L, 1, 0L, 0L, 9);
    }

    private ConcurrentOutcome runTwoInRepeatableRead(Runnable first, Runnable second) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Throwable> f1 = pool.submit(() -> executeSynced(ready, start, first));
            Future<Throwable> f2 = pool.submit(() -> executeSynced(ready, start, second));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            Throwable e1 = f1.get(15, TimeUnit.SECONDS);
            Throwable e2 = f2.get(15, TimeUnit.SECONDS);
            int ok = (e1 == null ? 1 : 0) + (e2 == null ? 1 : 0);
            return new ConcurrentOutcome(ok, e1, e2);
        } finally {
            pool.shutdownNow();
        }
    }

    private Throwable executeSynced(CountDownLatch ready, CountDownLatch start, Runnable task) {
        bindAdminOnCurrentThread();
        try {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            runInRepeatableRead(task);
            return null;
        } catch (Throwable ex) {
            return ex;
        } finally {
            RequestUtil.remove();
        }
    }

    private void runInRepeatableRead(Runnable task) {
        TransactionTemplate template = new TransactionTemplate(txManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        template.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        template.executeWithoutResult(status -> task.run());
    }

    private long insertSeedRow(int dataType, BigDecimal minQty, BigDecimal maxQty) throws Exception {
        long id = System.nanoTime() & 0x7FFFFFFFFFFFFFFFL;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("""
                     INSERT INTO material_overage_control
                     (id, bill_type, provider_id, mate_type, material_id, category_id, data_type,
                      super_number_type, sort_order, min_qty, max_qty, control_type, over_qty,
                      remark, check_state, version, deleted, create_by, create_time, update_by)
                     VALUES (?, 2, 0, 1, 0, 0, ?, 1, 0, ?, ?, 1, 5.0000, 'IT_CONCURRENCY', 0, 0, 0, 1, NOW(), 1)
                     """)) {
            ps.setLong(1, id);
            ps.setInt(2, dataType);
            ps.setBigDecimal(3, minQty);
            ps.setBigDecimal(4, maxQty);
            ps.executeUpdate();
        }
        return id;
    }

    private void assertDimensionNonOverlapping(int billType, long providerId, int mateType,
                                               long materialId, long categoryId, int dataType) throws Exception {
        record Range(BigDecimal low, BigDecimal high) {}
        List<Range> ranges = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("""
                     SELECT min_qty, max_qty FROM material_overage_control
                     WHERE bill_type=? AND provider_id=? AND mate_type=? AND material_id=?
                       AND category_id=? AND data_type=? AND deleted=0 AND remark='IT_CONCURRENCY'
                     """)) {
            ps.setInt(1, billType);
            ps.setLong(2, providerId);
            ps.setInt(3, mateType);
            ps.setLong(4, materialId);
            ps.setLong(5, categoryId);
            ps.setInt(6, dataType);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BigDecimal min = rs.getBigDecimal(1);
                    BigDecimal max = rs.getBigDecimal(2);
                    ranges.add(new Range(min == null ? BigDecimal.valueOf(-1) : min, max));
                }
            }
        }
        ranges.sort((a, b) -> {
            int cmp = a.low().compareTo(b.low());
            if (cmp != 0) {
                return cmp;
            }
            if (a.high() == null && b.high() == null) {
                return 0;
            }
            if (a.high() == null) {
                return 1;
            }
            if (b.high() == null) {
                return -1;
            }
            return a.high().compareTo(b.high());
        });
        for (int i = 0; i < ranges.size() - 1; i++) {
            Range cur = ranges.get(i);
            Range next = ranges.get(i + 1);
            assertTrue(cur.high() != null && cur.high().compareTo(next.low()) <= 0,
                    "数据库最终结果不得存在重叠区间");
        }
    }

    private int countActiveRows(int billType, long providerId, int mateType,
                                long materialId, long categoryId, int dataType) throws Exception {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("""
                     SELECT COUNT(*) FROM material_overage_control
                     WHERE bill_type=? AND provider_id=? AND mate_type=? AND material_id=?
                       AND category_id=? AND data_type=? AND deleted=0 AND remark='IT_CONCURRENCY'
                     """)) {
            ps.setInt(1, billType);
            ps.setLong(2, providerId);
            ps.setInt(3, mateType);
            ps.setLong(4, materialId);
            ps.setLong(5, categoryId);
            ps.setInt(6, dataType);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private void assertConflictOrBusinessError(Throwable error) {
        assertTrue(error instanceof BusinessException, "并发冲突必须转译为 BusinessException 而非裸 SQL 异常: " + error);
        BusinessException be = (BusinessException) error;
        assertTrue(be.getErrorCode() == UserErrorCode.AUTHORIZATION_CONFLICT
                        || be.getErrorCode() == UserErrorCode.PARAM_ERROR,
                "应返回并发冲突(30038)或区间重叠提示: " + be.getErrorCode());
    }

    private static MaterialOverageControlBatchSaveDTO materialBatch(int dataType, BigDecimal minQty, BigDecimal maxQty) {
        MaterialOverageControlRowDTO row = new MaterialOverageControlRowDTO();
        row.setDataType(dataType);
        row.setControlType(1);
        row.setMinQty(minQty);
        row.setMaxQty(maxQty);
        row.setOverQty(new BigDecimal("5"));
        row.setRemark("IT_CONCURRENCY");

        MaterialOverageControlBatchSaveDTO dto = new MaterialOverageControlBatchSaveDTO();
        dto.setBillType(2);
        dto.setMateType(1);
        dto.setProviderId(0L);
        dto.setRows(List.of(row));
        return dto;
    }

    private static MaterialOverageControlBatchSaveDTO updateDataTypeBatch(long id, int version, int targetDataType) {
        MaterialOverageControlRowDTO row = new MaterialOverageControlRowDTO();
        row.setId(id);
        row.setVersion(version);
        row.setDataType(targetDataType);

        MaterialOverageControlBatchSaveDTO dto = new MaterialOverageControlBatchSaveDTO();
        dto.setBillType(2);
        dto.setMateType(1);
        dto.setProviderId(0L);
        dto.setRows(List.of(row));
        return dto;
    }

    private static void bindAdminOnCurrentThread() {
        RequestUtil.setRequestUser(new RequestUser() {
            @Override
            public Long getId() {
                return 1L;
            }

            @Override
            public UserTypeEnum getUserType() {
                return UserTypeEnum.ADMIN_USER;
            }

            @Override
            public String getUserName() {
                return "admin";
            }

            @Override
            public Boolean getAdministratorFlag() {
                return true;
            }

            @Override
            public String getIp() {
                return "127.0.0.1";
            }

            @Override
            public String getUserAgent() {
                return "JUnit";
            }
        });
        UserPermission permission = new UserPermission();
        permission.setPermissionList(List.of());
        permission.setFieldPermissions(List.of());
        RequestUtil.setPermissionSource(() -> permission);
        RequestUtil.setSessionVerifier(() -> { });
    }

    private static void cleanTestRows() {
        if (dataSource == null) {
            return;
        }
        try (Connection conn = dataSource.getConnection(); Statement st = conn.createStatement()) {
            st.executeUpdate("DELETE FROM material_overage_control WHERE remark = 'IT_CONCURRENCY' OR provider_id >= " + TEST_TAG_PROVIDER_BASE);
        } catch (Exception ignored) {
            // 忽略测试清理中的环境异常
        }
    }

    private static String firstEnv(String primary, String fallback) {
        String val = System.getenv(primary);
        return (val != null && !val.isBlank()) ? val : System.getenv(fallback);
    }

    private record ConcurrentOutcome(int successCount, Throwable firstError, Throwable secondError) {
    }
}
