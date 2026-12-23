package com.diluxue.diplus.migration;

import org.flywaydb.core.api.MigrationVersion;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.List;

/**
 * 启动升级，与命令行共享版本目录和实例锁。
 * @author Codex
 * @since 2026/12/23
 */
public final class StartupMigration {
    /** 主库迁移锁由独立连接持有，不受 DDL 隐式提交影响。 */
    private static final String LOCK = "di_plus:schema:migrate";

    private StartupMigration() {}

    /** 备份异常会阻断后续操作。 */
    @FunctionalInterface
    public interface Backup {
        void create(Connection db, String from, String to) throws Exception;
    }

    /** 已验证的最终版本及执行数。 */
    public record Result(String version, int executed, boolean adopted) {}

    /** 返回启动包中需要精确提取的旧脚本。 */
    public static List<String> legacyFiles() {
        return Migrate.FILES;
    }

    /** 执行流程：检查脚本清单及内容 -> 取最高版本。 */
    public static String prepare(Path root, Path staged) throws Exception {
        Migrate.stage(root, staged);
        try (var files = Files.list(staged)) {
            return files.map(file -> file.getFileName().toString().substring(1, 12))
                    .max(String::compareTo).orElseThrow();
        }
    }

    /** 执行流程：打开物理连接 -> 等待独占锁 -> 调用方关闭连接时释放。 */
    static Connection acquire(String url, String user, String password) throws Exception {
        Connection db = DriverManager.getConnection(url, user, password);
        try (var stmt = db.prepareStatement("SELECT GET_LOCK(?,120), DATABASE()")) {
            stmt.setString(1, LOCK);
            try (var rs = stmt.executeQuery()) {
                if (!rs.next() || rs.getInt(1) != 1 || !"di_plus".equals(rs.getString(2))) {
                    throw new IllegalStateException("目标库不符或迁移锁等待超时");
                }
            }
            return db;
        } catch (Exception ex) {
            db.close();
            throw ex;
        }
    }

    /** 执行流程：锁内复核历史 -> 识别旧库 -> 写前备份 -> 接管升级 -> 校验终态。 */
    public static Result upgrade(Path root, String url, String user, String password, Backup backup) throws Exception {
        Path staged = Files.createDirectory(root.resolve("staged"));
        String target = prepare(root, staged);
        try (Connection db = acquire(url, user, password)) {
            Migrate.selectSupplierHistory(staged, db);
            var flyway = Migrate.configure(staged, url, user, password, "");
            var info = flyway.info();
            var current = info.current();
            boolean adopting = current == null;
            String from;
            if (adopting) {
                // 不将残留失败记录或空历史表误判为手工安装。
                try (var stmt = db.createStatement();
                     var rs = stmt.executeQuery("SHOW TABLES LIKE 'flyway_schema_history'")) {
                    if (rs.next()) throw new IllegalStateException("迁移历史为空或异常，请核对历史表");
                }
                from = LegacySchema.detect(db, root, Migrate.FILES);
                flyway = Migrate.configure(staged, url, user, password, from);
            } else {
                from = current.getVersion().getVersion();
                if (current.getVersion().compareTo(MigrationVersion.fromVersion(target)) > 0) {
                    throw new IllegalStateException("数据库版本超前 " + from + "，请先同步代码");
                }
                // 拒绝脚本缺失、内容漂移、失败及乱序重放。
                flyway.validate();
                if (current.getVersion().compareTo(MigrationVersion.fromVersion(Migrate.SNAPSHOT)) < 0
                        && !current.getVersion().equals(MigrationVersion.fromVersion(LegacySchema.detect(db, root, Migrate.FILES)))) {
                    throw new IllegalStateException("迁移历史与结构不一致");
                }
                if (info.pending().length == 0) return new Result(from, 0, false);
            }
            // 即使只有登记历史也须先完成备份。
            backup.create(db, from, target);
            try (var stmt = db.prepareStatement("SELECT IS_USED_LOCK(?) = CONNECTION_ID()")) {
                stmt.setString(1, LOCK);
                try (var rs = stmt.executeQuery()) {
                    if (!rs.next() || rs.getInt(1) != 1) throw new IllegalStateException("备份期间迁移锁已丢失");
                }
            }
            if (adopting) flyway.baseline();
            flyway.validate();
            int count = flyway.migrate().migrationsExecuted;
            flyway.validate();
            var after = flyway.info();
            if (after.pending().length != 0 || after.current() == null
                    || !after.current().getVersion().equals(MigrationVersion.fromVersion(target))) {
                throw new IllegalStateException("升级后版本未达到目标 " + target);
            }
            return new Result(target, count, adopting);
        }
    }
}
