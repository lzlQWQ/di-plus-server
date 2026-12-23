package com.diluxue.diplus.boot.config;

import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.migration.StartupMigration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.util.FileSystemUtils;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;

/**
 * 在业务容器刷新前同步开发主库。测试和生产沿用独立迁移。
 * @author Codex
 * @date 2026-12-23
 */
@Slf4j
public final class DevelopmentMigration implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    /** 只使用主数据源，禁止通过 URL 携带不同的账号或更换实际主机。 */
    private static final String PREFIX = "di-plus.migration.";

    /** 执行流程：限定环境 -> 读取最终数据源配置 -> 提取脚本 -> 写前备份、验证迁移。 */
    @Override
    public void initialize(ConfigurableApplicationContext context) {
        Environment env = context.getEnvironment();
        if (!Arrays.equals(env.getActiveProfiles(), new String[]{"dev"})
                || !env.getProperty(PREFIX + "enabled", Boolean.class, true)) return;
        try {
            String url = env.getRequiredProperty("spring.datasource.url").replaceFirst("^jdbc:p6spy:mysql:", "jdbc:mysql:");
            URI target = endpoint(url);
            int port = target.getPort() < 0 ? 3306 : target.getPort();
            String host = target.getHost();
            boolean local = Set.of("127.0.0.1", "localhost", "[::1]").contains(host);
            if (!local && !(host + ":" + port).equalsIgnoreCase(env.getProperty(PREFIX + "remote-target", ""))) {
                log.warn("开发库迁移 - 远端实例未显式绑定，跳过自动升级");
                return;
            }
            String user = env.getRequiredProperty("spring.datasource.username");
            String password = env.getRequiredProperty("spring.datasource.password");
            var backup = new MigrationBackup(host, port, local, user, password,
                    Path.of(env.getRequiredProperty(PREFIX + "backup-dir")), env.getProperty(PREFIX + "dump-executable", ""));
            Path root = Files.createTempDirectory("di-plus-startup-");
            try {
                extract(root);
                var result = StartupMigration.upgrade(root, url, user, password, backup::create);
                // 即使另一位开发者已执行 SQL，也必须让本机旧会话按校验后的版本重新加载菜单和权限。
                context.getBeanFactory().registerSingleton("verifiedLoginSchema", new RedisService.VerifiedSchema(result.version()));
                log.info("开发库迁移 - 校验完成, 版本: {}, 执行数: {}, 首次接管: {}",
                        result.version(), result.executed(), result.adopted());
            } finally {
                FileSystemUtils.deleteRecursively(root);
            }
        } catch (Exception failure) {
            // 数据源及外部进程异常可能含敏感配置，日志仅报告安全的定位信息。
            String reason = failure instanceof IllegalArgumentException || failure instanceof IllegalStateException
                    ? failure.getMessage() : failure.getClass().getSimpleName();
            if (failure instanceof org.flywaydb.core.api.FlywayException) reason = "Flyway 校验或执行失败，请核对历史表、脚本和备份";
            log.error("开发库迁移 - 中止启动, 原因: {}", reason);
            throw new IllegalStateException("开发库升级未完成，请核对迁移日志和备份");
        }
    }

    /** 执行流程：解析单实例 MySQL URL，拒绝其他库、多主机和 URL 身份覆盖。 */
    static URI endpoint(String url) {
        if (!url.startsWith("jdbc:mysql://")) throw new IllegalArgumentException("只支持单实例 MySQL 主库");
        URI uri = URI.create(url.substring(5));
        String query = uri.getQuery();
        if (uri.getHost() == null || uri.getUserInfo() != null || uri.getFragment() != null
                || !"/di_plus".equals(uri.getRawPath()) || uri.getPort() == 0 || uri.getPort() > 65535
                || (query != null && query.matches("(?i)(.*&)?(user|password|host|port|dbname|socketFactory|dnsSrv)=.*"))) {
            throw new IllegalArgumentException("仅允许单实例 di_plus 主库，凭据请通过数据源配置");
        }
        return uri;
    }

    /** 执行流程：从 IDE 或可执行 JAR 提取白名单 SQL，不扫描外部工作目录。 */
    static void extract(Path root) throws Exception {
        var resources = new PathMatchingResourcePatternResolver();
        for (String file : StartupMigration.legacyFiles()) {
            copy(resources.getResource("classpath:diplus-mysql/" + file), root.resolve(file));
        }
        Path versions = Files.createDirectories(root.resolve("migration/versions"));
        for (Resource file : resources.getResources("classpath*:diplus-mysql/migration/versions/*.sql")) {
            String name = file.getFilename();
            if (name == null || !name.matches("V[0-9]{8}[.][0-9]{2}__[a-z][a-z0-9_]*[.]sql")) {
                throw new IllegalArgumentException("启动包中的迁移文件名无效");
            }
            copy(file, versions.resolve(name));
        }
    }

    /** 只创建新文件，防止同名资源覆盖。 */
    private static void copy(Resource resource, Path target) throws Exception {
        try (var input = resource.getInputStream()) {
            Files.copy(input, target);
        }
    }
}
