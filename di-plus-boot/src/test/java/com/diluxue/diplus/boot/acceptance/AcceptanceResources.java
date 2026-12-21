package com.diluxue.diplus.boot.acceptance;
import org.yaml.snakeyaml.Yaml;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import java.io.InputStream;
import java.util.Map;
/** 从现有配置内存读取验收连接，禁止打印配置或凭据。 @author Codex @since 2026/10/21 */
public final class AcceptanceResources {
    /** 原配置映射只保留在当前测试进程。 */
    private static final Map<String,Object> CONFIG = load();
    /** 加载原 YAML。执行流程：读取 classpath 正式配置 -> 解析键值。 @return 配置 */
    private static Map<String,Object> load() {
        try (InputStream stream = AcceptanceResources.class.getResourceAsStream("/application.yaml")) { return new Yaml().load(stream); }
        catch (Exception failure) { throw new IllegalStateException("无法读取验收配置"); }
    }
    /** 读取最小配置字段。执行流程：逐层访问指定键 -> 返回标量。 @param keys 可信配置路径 @return 值 */
    public static Object value(String... keys) {
        Object result = CONFIG;
        for (String key : keys) result = ((Map<?,?>)result).get(key);
        return result;
    }
    /** 使用显式授权的进程配置建立数据源，不在构造阶段连接。 @return 数据源 */
    public static DriverManagerDataSource mysql() {
        return MysqlInitializationResources.dataSource();
    }
    /** 从同一正式结构和种子准备账号验收资源。 @param jdbc 已授权数据源 */
    public static void prepareAccountSchema(JdbcTemplate jdbc) {
        try (var connection = jdbc.getDataSource().getConnection()) {
            MysqlInitializationResources.prepare(connection);
        } catch (Exception failure) {
            throw new IllegalStateException("正式验收资源准备失败", failure);
        }
    }
}
