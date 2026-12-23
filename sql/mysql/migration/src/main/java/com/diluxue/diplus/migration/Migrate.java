package com.diluxue.diplus.migration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationVersion;
import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.Connection;
import java.util.HashMap;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 手工执行的 MySQL 迁移入口。与业务进程隔离，默认只显示状态。
 * @author Codex
 * @since 2026/12/22
 */
public final class Migrate {
    /** 仅由迁移进程维护的历史表。 */
    private static final String HISTORY = "flyway_schema_history";
    /** 旧脚本按既有依赖顺序登记，保持原始路径及内容。 */
    static final List<String> FILES = List.of(
            "261221_字段级权限.sql", "261221_字段级权限_菜单.sql",
            "261222_款号管理.sql", "261222_款号管理_字典.sql", "261222_款号管理_菜单.sql");
    /** 首项是底座，历史版本对应 FILES，后续可接管版本对应 versions 中的迁移。 */
    static final List<String> VERSIONS = List.of("0", "20261221.01", "20261221.02", "20261222.01", "20261222.02", "20261222.03",
            "20261222.04", "20261222.05", "20261222.06", "20261223.01", "20261223.02", "20261223.03", "20261223.04", "20261223.05", "20261223.06", "20261223.07");

    /** 既有全量脚本最后包含的增量，后续版本必须更高。 */
    static final String SNAPSHOT = VERSIONS.get(VERSIONS.size() - 1);

    /** 仅提供命令入口。执行流程：禁止外部实例化。 */
    private Migrate() {}

    /**
     * 执行流程：核对连接和脚本 -> 探测已有结构或读取版本历史 -> 首次接管时只登记基线，
     * 已接管时先校验，只有 up 执行增量 -> 释放驱动资源并清理本次脚本副本。
     * @param args Maven 传入 SQL 目录、命令和可选基线版本
     * @throws Exception 识别异常、校验失败或迁移中断均向 Maven 返回失败
     */
    public static void main(String[] args) throws Exception {
        // 从独立工具的 POM 定位 MySQL 根目录，避免受终端当前目录影响。
        Path root = Path.of(args[0]).toRealPath();
        // 默认采用只读 status，不隐式执行变更。
        String action = args[1];
        // 仅首次登记使用，兼容 Maven 将空参数传为 null。
        String version = args.length > 2 && args[2] != null ? args[2] : "";
        // 拒绝未知操作或误传的基线版本。
        if (!Set.of("status", "validate", "baseline", "up").contains(action)
                || ("baseline".equals(action) ? !VERSIONS.contains(version) : !version.isEmpty())) {
            throw new IllegalArgumentException("命令为 status、validate、baseline 或 up。仅 baseline 必须指定 migration.version");
        }
        // 本次连接地址与业务服务配置相互独立。
        String url = require("DIPLUS_MIGRATION_URL");
        // 当前迁移账号仅用于此进程。
        String user = require("DIPLUS_MIGRATION_USER");
        // 账号口令不进入命令行或版本历史。
        String password = require("DIPLUS_MIGRATION_PASSWORD");
        // 限制主库名称，避免误选调度库。
        if (!url.matches("jdbc:mysql://[^/?@]+/di_plus(\\?.*)?")) {
            throw new IllegalArgumentException("仅允许 jdbc:mysql://主机:端口/di_plus，账号和密码请单独设置");
        }
        // 已交付脚本保留原路径。临时目录只放白名单增量，永不扫描包含 DROP 的全量初始化文件。
        Path staged = Files.createTempDirectory("di-plus-migration-");
        try (Connection guard = Set.of("baseline", "up").contains(action)
                ? StartupMigration.acquire(url, user, password) : DriverManager.getConnection(url, user, password)) {
            stage(root, staged);
            selectSupplierHistory(staged, guard);
            Flyway flyway = configure(staged, url, user, password, version);
            // 仅读取本次脚本集合与数据库历史，尚未接管时不创建历史表。
            var info = flyway.info();
            // 最后一个执行版本或人工登记的基线。
            MigrationInfo current = info.current();
            // 没有历史记录时保持未接管状态。
            String applied = current == null ? null : current.getVersion().getVersion();
            // 只输出版本信息供操作人核对。
            System.out.println("当前版本 " + (applied == null ? "未接管" : applied));
            // 只有尚未接管或仍需执行旧增量的库依赖旧结构。后续版本允许合法改变表结构。
            boolean adopting = applied == null;
            // 冻结基线以后的结构由各自迁移管理。
            if (adopting || MigrationVersion.fromVersion(applied).compareTo(MigrationVersion.fromVersion(SNAPSHOT)) < 0) {
                // 独立只读连接用于存量探测。
                try (var db = DriverManager.getConnection(url, user, password)) {
                    // 探测过程中禁止业务数据写入。
                    db.setReadOnly(true);
                    // 由旧脚本实际落地情况推导最高连续版本。
                    String detected = LegacySchema.detect(db, root, FILES);
                    // 给出应核对的基线，避免把目标版本当作当前版本。
                    System.out.println("存量结构对应版本 " + detected);
                    // 未登记时仅展示预估差异，跳过执行步骤。
                    if (adopting && "status".equals(action)) {
                        // 区分结构探测和已登记历史。
                        System.out.println("未登记基线。以下按检测结果预览，未执行 SQL 变更。");
                        // 按 Flyway 解析顺序展示版本及文件名。
                        for (MigrationInfo entry : info.all()) {
                            // 不将手工安装过的版本误报为待升级。
                            String state = entry.getVersion().compareTo(MigrationVersion.fromVersion(detected)) <= 0
                                    ? "已具备" : "待升级";
                            // 打印当前文件的版本及状态，不展示 SQL 内容。
                            System.out.printf("%-14s %-8s %s%n", entry.getVersion(), state, entry.getScript());
                        }
                        return;
                    }
                    // 接管时要求人工指定版本与探测结果一致。
                    if (adopting && (!"baseline".equals(action) || !detected.equals(version))) {
                        throw new IllegalStateException("必须先核实备份并显式 baseline，指定 migration.version=" + detected);
                    }
                    // 手工变更与历史冲突时禁止重放。
                    if (!adopting && !MigrationVersion.fromVersion(detected).equals(current.getVersion())) {
                        throw new IllegalStateException("迁移历史与存量结构不符，请核对中断位置，禁止重放");
                    }
                }
            }
            // 接管只登记版本，不自动串联升级。
            if ("baseline".equals(action)) {
                if (!adopting) throw new IllegalStateException("已有版本历史，禁止重新登记基线");
                // 基线写入成功后即可单独审阅待执行版本。
                flyway.baseline();
                // 返回已经持久化的基线。
                System.out.println("已登记基线 " + version);
                return;
            }
            // 按 Flyway 解析顺序展示版本及文件名。
            for (MigrationInfo entry : info.all()) {
                // 打印当前文件的版本及状态，不展示 SQL 内容。
                System.out.printf("%-14s %-18s %s%n", entry.getVersion(), entry.getState(), entry.getScript());
            }
            // 升级前核对已执行脚本的校验值。
            flyway.validate();
            // 只有明确指定升级命令才能写入增量。
            if ("up".equals(action)) {
                // 由 Flyway 串行执行待升级脚本并写入历史。
                var result = flyway.migrate();
                // 重复执行无新版本时显示零条。
                System.out.println("本次执行版本数 " + result.migrationsExecuted);
            }
        } finally {
            // 终止当前 Maven 插件类加载器的 JDBC 清理线程。
            AbandonedConnectionCleanupThread.checkedShutdown();
            // 仅清理本次创建的平面临时目录。
            try (var files = Files.list(staged)) {
                // 逐一删除本次复制的文件。
                for (Path file : files.toList()) Files.delete(file);
            }
            // 文件均已回收后删除空目录。
            Files.delete(staged);
        }
    }

    /** 仅为已成功执行旧版 .11 的开发库提供原件校验，不向其他库发布旧版。 */
    static void selectSupplierHistory(Path staged, Connection db) throws Exception {
        String original = "V20261223.11__material_supplier_reference.sql";
        String published = "V20261223.11__remove_partner_supplier_inline_edit_menu.sql";
        try (var statement = db.createStatement()) {
            try (var tables = statement.executeQuery("SELECT 1 FROM information_schema.tables "
                    + "WHERE table_schema=DATABASE() AND table_name='flyway_schema_history'")) {
                if (!tables.next()) {
                    return;
                }
            }
            try (var rows = statement.executeQuery("SELECT script, checksum, success FROM " + HISTORY
                    + " WHERE version='20261223.11' AND type='SQL'")) {
                if (!rows.next()) {
                    return;
                }
                String applied = rows.getString("script");
                if (published.equals(applied)) {
                    return;
                }
                if (!original.equals(applied) || !rows.getBoolean("success")
                        || rows.getInt("checksum") != 1264952937 || rows.next()) {
                    throw new IllegalStateException("20261223.11 历史不匹配，请核对脚本及备份");
                }
            }
        }
        // 仅替换本次 Flyway 临时目录中的校验来源，后续仍按原校验和验证全部历史。
        try (var input = Migrate.class.getResourceAsStream("/diplus-mysql/migration/compatibility/" + original)) {
            if (input == null) {
                throw new IllegalStateException("缺少已执行的 20261223.11 历史脚本");
            }
            Files.delete(staged.resolve(published));
            Files.copy(input, staged.resolve(original));
        }
    }

    /** 准备命令行与启动检查共同使用的脚本。执行流程：登记历史 -> 校验新增版本。 */
    static void stage(Path root, Path staged) throws Exception {
        // 序号从底座之后开始，保持建表、字典、菜单的依赖顺序。
        for (int i = 0; i < FILES.size(); i++) {
            // 按发布清单定位已交付的原始文件。
            String file = FILES.get(i);
            // 只替换日期前缀，保留 SQL 内容作为 Flyway 校验依据。
            Files.copy(root.resolve(file), staged.resolve("V" + VERSIONS.get(i + 1) + "__" + file.substring(file.indexOf('_') + 1)));
        }
        // 合并新版本并拒绝不符合约定的脚本。
        stageVersions(root.resolve("migration/versions"), staged);
        // 合并分支时防止换号重放整份脚本，保留字面量中的空格与大小写。
        var seen = new HashMap<String, String>();
        var present = new HashSet<String>();
        try (var files = Files.list(staged)) {
            for (Path file : files.sorted().toList()) {
                String name = file.getFileName().toString();
                String sql = Files.readString(file).replace("\r\n", "\n").strip();
                if (sql.isEmpty()) throw new IllegalArgumentException("空迁移文件 " + name);
                String other = seen.putIfAbsent(sql, name);
                if (other != null) throw new IllegalArgumentException("迁移内容重复 " + other + " / " + name);
                present.add(name.substring(1, 12));
            }
        }
        // 不能让新环境跳过漏打包的历史版本。
        for (String version : VERSIONS.subList(1, VERSIONS.size())) {
            if (!present.contains(version)) throw new IllegalArgumentException("缺少历史迁移 " + version);
        }
    }

    /** 执行流程：隔离脚本目录 -> 固定历史表及校验策略 -> 创建实例。 */
    static Flyway configure(Path staged, String url, String user, String password, String version) {
        // 关闭清库、自动基线和乱序执行。允许尚未执行的版本，拒绝已执行脚本缺失或被改写。
        return Flyway.configure()
                .dataSource(url, user, password)
                .locations("filesystem:" + staged)
                .table(HISTORY).cleanDisabled(true).createSchemas(false).baselineOnMigrate(false)
                .baselineVersion(version.isEmpty() ? "0" : version)
                .validateMigrationNaming(true).validateOnMigrate(true).outOfOrder(false)
                .ignoreMigrationPatterns("*:pending").placeholderReplacement(false)
                .load();
    }

    /** 执行流程：排除说明文件 -> 校验格式、日期和唯一性 -> 只将合规版本复制到本次目录。 */
    private static void stageVersions(Path directory, Path staged) throws Exception {
        // 拦截同一个版本使用多个描述的情况。
        var versions = new HashSet<String>();
        // 仅扫描版本目录直属文件，不递归加载其他脚本。
        try (var files = Files.list(directory)) {
            // 逐份检查后再交由 Flyway 解析。
            for (Path file : files.toList()) {
                // 基于文件名检查日期、两位序号及描述。
                String name = file.getFileName().toString();
                // 目录说明无需交给数据库执行。
                if ("README.md".equals(name)) continue;
                // 拒绝回调、重复迁移、子目录和外部链接。
                if (!name.matches("V[0-9]{8}\\.[0-9]{2}__[a-z][a-z0-9_]*\\.sql")
                        || !Files.isRegularFile(file) || Files.isSymbolicLink(file)) {
                    throw new IllegalArgumentException("迁移文件名或类型不符合规范 " + name);
                }
                // 校验前八位是否是真实日历日期。
                LocalDate.parse(name.substring(1, 9), DateTimeFormatter.BASIC_ISO_DATE);
                // 截取固定长度的日期和序号作为版本唯一键。
                String version = name.substring(1, 12);
                // 序号从 01 起步，不能覆盖已发布基线。
                if (version.endsWith(".00") || version.compareTo(VERSIONS.get(FILES.size())) <= 0
                        || (version.compareTo(SNAPSHOT) <= 0 && !VERSIONS.contains(version)) || !versions.add(version)) {
                    throw new IllegalArgumentException("版本重复或超出可用范围 " + version);
                }
                // 按原文件名保留新版本。
                Files.copy(file, staged.resolve(name));
            }
        }
    }

    /** 执行流程：读取环境变量 -> 缺失时报出配置项名称 -> 返回原值，避免回显凭据。 */
    private static String require(String name) {
        // 读取指定配置项，缺失时不给默认连接。
        String value = System.getenv(name);
        // 不给空账号或空密码隐式降级。
        if (value == null || value.isBlank()) throw new IllegalArgumentException("请设置 " + name);
        return value;
    }
}
