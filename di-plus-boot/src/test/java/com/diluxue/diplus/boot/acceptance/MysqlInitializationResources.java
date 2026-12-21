package com.diluxue.diplus.boot.acceptance;

import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

/** 正式 SQL 的受控验收入口；仅处理明确授权的空库或同一初始化样本。 @author Codex @since 2026/10/21 */
public final class MysqlInitializationResources {
    private MysqlInitializationResources() { }

    /** 读取专用进程参数并核对授权，不打开数据库连接。 @return 验收数据源 */
    public static org.springframework.jdbc.datasource.DriverManagerDataSource dataSource() {
        String url = required("HY_TEST_MYSQL_URL");
        if (!url.matches("^jdbc:mysql://[^/]+/di_plus(?:\\?.*)?$")) {
            throw new IllegalStateException("MySQL 验收目标必须为 di_plus");
        }
        if (!"di_plus".equals(required("HY_TEST_MYSQL_INITIALIZE"))) {
            throw new IllegalStateException("须明确确认初始化资源归属");
        }
        return new org.springframework.jdbc.datasource.DriverManagerDataSource(url,
                required("HY_TEST_MYSQL_USERNAME"), required("HY_TEST_MYSQL_PASSWORD"));
    }

    /** 建立受控会话并准备正式资源，失败时释放连接。 @return 会话 @throws Exception 配置或结构不符 */
    public static Connection open() throws Exception {
        Connection connection = dataSource().getConnection();
        try {
            prepare(connection);
            return connection;
        } catch (Exception | Error failure) {
            connection.close();
            throw failure;
        }
    }

    /** 空库执行正式脚本；已初始化的样本只核对归属和结构，不重放种子。 @param connection 会话 @throws Exception 资源不符 */
    public static void prepare(Connection connection) throws Exception {
        Set<String> tables = new HashSet<>();
        try (ResultSet result = connection.getMetaData().getTables(connection.getCatalog(), null, "%", new String[]{"TABLE"})) {
            while (result.next()) tables.add(result.getString("TABLE_NAME"));
        }
        if (tables.isEmpty()) {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("account-schema/schema.sql"));
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("account-schema/seed.sql"));
            return;
        }
        Set<String> expected = new HashSet<>();
        try (var stream = new ClassPathResource("account-schema/schema.sql").getInputStream()) {
            String schema = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            var matcher = java.util.regex.Pattern.compile("CREATE TABLE \u0060([^\u0060]+)\u0060").matcher(schema);
            while (matcher.find()) expected.add(matcher.group(1));
        }
        if (!tables.containsAll(expected) || tables.stream().anyMatch(table -> !expected.contains(table)
                && !table.matches("auth_t2_relation_[a-f0-9]{12}"))) {
            throw new IllegalStateException("当前结构不是完整正式初始化样本，停止验收");
        }
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(
                "SELECT COUNT(*) FROM user WHERE account_domain='ADMIN' AND username='admin' AND user_uid='heytemplateadmin' AND remark='工程模板初始化'")) {
            if (!result.next() || result.getInt(1) != 1) {
                throw new IllegalStateException("初始化归属标识不符，停止验收");
            }
        }
    }

    /** 配置只在进程内使用，不输出凭据。 @param name 配置名 @return 配置值 */
    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) throw new IllegalStateException("缺少 MySQL 验收配置：" + name);
        return value;
    }
}
