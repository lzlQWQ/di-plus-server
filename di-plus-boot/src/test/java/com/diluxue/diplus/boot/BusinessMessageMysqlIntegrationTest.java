package com.diluxue.diplus.boot;
import com.diluxue.diplus.boot.acceptance.MysqlInitializationResources;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.diluxue.diplus.base.module.support.message.dao.BusinessMessageDao;
import com.diluxue.diplus.base.module.support.message.service.impl.BusinessMessageServiceImpl;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import org.springframework.test.util.ReflectionTestUtils;
import org.apache.ibatis.session.SqlSession;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import static org.junit.jupiter.api.Assertions.*;

/** 正式 SQL 的消息事务、收件人隔离与菜单关联验收；当前阶段保留源码。 @author Codex @since 2026/10/21 */
@Tag("integration")
class BusinessMessageMysqlIntegrationTest {
    /** 每次运行独占消息和接收者标识，合成结果默认保留。 */
    private final long firstId = System.currentTimeMillis() * 1000;
    private final long secondId = firstId + 1;
    private final long rollbackId = firstId + 2;
    private final long firstReceiver = firstId + 10;
    private final long secondReceiver = firstId + 11;

    /** 读取正式初始化后验证消息原子回滚、本人隔离和菜单父子关系，保留合成消息供复核。 */
    @Test
    void formalSqlSupportsMessageTransactionsAndRecipientIsolation() throws Exception {
        try (Connection connection = MysqlInitializationResources.open(); Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO business_message (id,message_channel,business_type,receiver_user_type,receiver_user_id,title,content,read_flag) VALUES (" + firstId + ",1,0,1," + firstReceiver + ",'合成消息甲','正文甲',0),(" + secondId + ",1,0,1," + secondReceiver + ",'合成消息乙','正文乙',1)");
            verifyMessageRollback(connection, statement);
            verifyMappers(connection, statement);
            assertEquals(1, scalar(statement, "SELECT COUNT(*) FROM menu q JOIN menu p ON q.parent_id=p.id AND p.deleted=0 JOIN menu d ON p.parent_id=d.id AND d.deleted=0 WHERE q.deleted=0 AND q.api_perms='system:message:query' AND q.web_perms=q.api_perms AND q.context_menu_id=p.id AND p.path='/message/list' AND d.path='/support' AND d.parent_id=0"));
        }
    }

    /**
     * 验证消息事务。执行流程：
     * 首条消息写入后制造第二条主键冲突 -> 回滚并确认没有部分消息留下。
     * @param connection 测试库连接
     * @param statement 测试会话
     * @throws SQLException SQL 执行失败
     */
    private void verifyMessageRollback(Connection connection, Statement statement) throws SQLException {
        // 两条接收人消息使用同一事务，故障时不能部分成功。
        connection.setAutoCommit(false);
        statement.execute("INSERT INTO business_message (id,message_channel,business_type,receiver_user_type,"
                + "receiver_user_id,title,content) VALUES (" + rollbackId + ",1,0,1," + firstReceiver + ",'合成通知','合成消息')");
        assertThrows(SQLException.class, () -> statement.execute("INSERT INTO business_message "
                + "(id,message_channel,receiver_user_type,receiver_user_id,title,content) "
                + "VALUES (" + rollbackId + ",1,1," + secondReceiver + ",'合成通知','第二位接收人')"));
        // 回滚后只剩两条独占合成消息。
        connection.rollback();
        connection.setAutoCommit(true);
        assertEquals(2, scalar(statement, "SELECT COUNT(*) FROM business_message WHERE id IN (" + firstId + "," + secondId + "," + rollbackId + ")"));
    }

    /**
     * 验证真实 Mapper。执行流程：加载交付的消息实体和 XML ->
     * 检查其他用户不能更新已读 -> 本人更新后未读数减少。
     * @param connection 隔离测试库连接
     * @param statement 当前测试会话
     * @throws Exception Mapper 初始化或 SQL 执行失败
     */
    private void verifyMappers(Connection connection, Statement statement) throws Exception {
        // 独占连接禁止被 SqlSession 提前关闭，最终由测试统一清理。
        SingleConnectionDataSource dataSource = new SingleConnectionDataSource(connection, true);
        // 显式注册消息 Mapper，避免扫描其他业务并意外访问共享资源。
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        // 与项目全局配置保持一致，由框架自动追加 deleted 条件。
        GlobalConfig globalConfig = new GlobalConfig();
        globalConfig.setDbConfig(new GlobalConfig.DbConfig()
                .setLogicDeleteField("deleted").setLogicDeleteValue("1").setLogicNotDeleteValue("0"));
        // Mapper 注册时会初始化 TableInfo，必须先安装逻辑删除配置。
        GlobalConfigUtils.setGlobalConfig(configuration, globalConfig);
        configuration.addMapper(BusinessMessageDao.class);
        // 使用交付的 XML，不另写一份模拟查询。
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(dataSource);
        factory.setGlobalConfig(globalConfig);
        factory.setConfiguration(configuration);
        factory.setMapperLocations(new ClassPathResource("mapper/support/BusinessMessageDao.xml"));
        // 自动提交会话用于验证实际数据库可见结果。
        try (SqlSession session = factory.getObject().openSession(true)) {
            // 合成消息可通过新 Mapper 正常统计与标记。
            BusinessMessageDao messageDao = session.getMapper(BusinessMessageDao.class);
            // 使用交付的服务 Lambda 查询和受控更新，不复制业务 SQL。
            BusinessMessageServiceImpl messageService = new BusinessMessageServiceImpl();
            ReflectionTestUtils.setField(messageService, "baseMapper", messageDao);
            assertEquals(1L, messageService.getUnreadCount(UserTypeEnum.ADMIN_USER, firstReceiver));
            assertThrows(BusinessException.class, () -> messageService.updateReadFlag(firstId, UserTypeEnum.ADMIN_USER, secondReceiver));
            assertEquals(1L, messageService.getUnreadCount(UserTypeEnum.ADMIN_USER, firstReceiver));
            messageService.updateReadFlag(firstId, UserTypeEnum.ADMIN_USER, firstReceiver);
            assertEquals(0L, messageService.getUnreadCount(UserTypeEnum.ADMIN_USER, firstReceiver));
        }
    }

    /**
     * 读取单值。执行流程：执行计数 -> 取第一行整数。
     * @param statement 测试会话
     * @param sql 固定计数 SQL
     * @return 计数值
     * @throws SQLException 查询失败
     */
    private int scalar(Statement statement, String sql) throws SQLException {
        // 关闭结果集后复用同一测试会话。
        try (ResultSet result = statement.executeQuery(sql)) {
            // 固定聚合查询始终返回一行。
            assertTrue(result.next());
            return result.getInt(1);
        }
    }

}
