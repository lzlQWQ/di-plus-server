package com.diluxue.diplus.boot.config;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.sql.Connection;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 仅在迁移锁内创建主库逻辑备份。临时文件不会被识别为可用的 SQL。
 * @author Codex
 * @date 2026-12-23
 */
@Slf4j
final class MigrationBackup {
    private final String host;
    private final int port;
    private final boolean local;
    private final String user;
    private final String password;
    private final Path directory;
    private final String executable;

    MigrationBackup(String host, int port, boolean local, String user, String password, Path directory, String executable) {
        this.host = host;
        this.port = port;
        this.local = local;
        this.user = user;
        this.password = password;
        this.directory = directory.toAbsolutePath().normalize();
        this.executable = executable;
    }

    /** 执行流程：定位同一实例 -> 一致性导出 -> 核对基表及完成标记 -> 原子发布备份和摘要。 */
    void create(Connection db, String from, String to) throws Exception {
        Files.createDirectories(directory);
        String prefix = "di_plus-" + from + "-to-" + to + "-" + Instant.now().toEpochMilli() + "-";
        Path part = Files.createTempFile(directory, prefix, ".partial");
        Path sql = part.resolveSibling(part.getFileName().toString().replace(".partial", ".sql"));
        log.info("开发库迁移 - 开始备份, 当前版本: {}, 目标版本: {}", from, to);
        try {
            dump(db, part);
            String hash = validate(db, part);
            Files.move(part, sql, StandardCopyOption.ATOMIC_MOVE);
            Files.writeString(sql.resolveSibling(sql.getFileName() + ".sha256"), hash + "  " + sql.getFileName() + "\n");
            log.info("开发库迁移 - 备份已核对, 文件: {}, 字节: {}", sql, Files.size(sql));
        } finally {
            Files.deleteIfExists(part);
        }
    }

    /** 执行流程：优先指定程序或 PATH，开发机没有客户端时尝试本机映射端口对应的容器。 */
    private void dump(Connection db, Path part) throws Exception {
        var args = new ArrayList<>(List.of(executable.isBlank() ? "mysqldump" : executable, "--no-defaults",
                "--protocol=TCP", "--host=" + host.replace("[", "").replace("]", ""), "--port=" + port,
                "--user=" + user, "--single-transaction", "--quick", "--hex-blob", "--triggers", "--events",
                "--routines", "--no-tablespaces", "--set-gtid-purged=OFF", "--default-character-set=utf8mb4",
                "--comments", "--dump-date", "di_plus"));
        try {
            run(args, part);
        } catch (IOException unavailable) {
            if (!local || !executable.isBlank()) throw new IllegalStateException("无法启动 mysqldump，请核对客户端路径和备份目录");
            // 按发布端口解析唯一容器，再核实库实例 UUID。口令只通过子进程环境传递。
            String id = run(List.of("docker", "ps", "--filter", "publish=" + port, "--format", "{{.ID}}"), null);
            if (!id.matches("[0-9a-f]{12,64}")) throw new IllegalStateException("未找到唯一的本机 MySQL 容器，请配置 mysqldump");
            var docker = List.of("docker", "exec", "-e", "MYSQL_PWD", id);
            var query = new ArrayList<>(docker);
            query.addAll(List.of("mysql", "--no-defaults", "--protocol=TCP", "--host=127.0.0.1", "--user=" + user,
                    "-BN", "-e", "SELECT @@server_uuid"));
            String uuid = run(query, null);
            try (var stmt = db.createStatement(); var rs = stmt.executeQuery("SELECT @@server_uuid")) {
                if (!rs.next() || !rs.getString(1).equals(uuid)) throw new IllegalStateException("备份容器与数据源实例不匹配");
            }
            var command = new ArrayList<>(docker);
            args.set(3, "--host=127.0.0.1");
            args.set(4, "--port=3306");
            command.addAll(args);
            run(command, part);
        }
    }

    /** 直接启动进程，不拼接 shell。仅查询命令返回短文本，SQL 原始字节直接落盘。 */
    private String run(List<String> command, Path output) throws Exception {
        var builder = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD);
        builder.environment().put("MYSQL_PWD", password);
        if (output != null) builder.redirectOutput(output.toFile());
        Process process = builder.start();
        try {
            if (!process.waitFor(output == null ? 30 : 900, TimeUnit.SECONDS) || process.exitValue() != 0) {
                throw new IllegalStateException("主库备份命令失败或超时，请检查 MySQL 客户端、权限及磁盘");
            }
            return output == null ? new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip() : "";
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }

    /** 执行流程：比对全部基表 -> 拒绝截断文件 -> 为人工恢复生成 SHA-256。 */
    static String validate(Connection db, Path file) throws Exception {
        var tables = new HashSet<String>();
        try (var stmt = db.createStatement(); var rs = stmt.executeQuery(
                "SELECT table_name, engine FROM information_schema.tables WHERE table_schema=DATABASE() AND table_type='BASE TABLE'")) {
            while (rs.next()) {
                if (!"InnoDB".equalsIgnoreCase(rs.getString(2))) throw new IllegalStateException("存在非事务表，请停写后手动备份");
                tables.add(rs.getString(1));
            }
        }
        if (tables.isEmpty()) throw new IllegalStateException("无法核实备份表集合");
        var digest = MessageDigest.getInstance("SHA-256");
        String last = "";
        try (var input = new DigestInputStream(Files.newInputStream(file), digest);
             var reader = new java.io.BufferedReader(new java.io.InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) last = line;
                if (line.startsWith("CREATE TABLE `")) {
                    int end = line.indexOf('`', 14);
                    if (end > 14) tables.remove(line.substring(14, end));
                }
            }
        }
        if (!tables.isEmpty() || !last.startsWith("-- Dump completed on ")) {
            throw new IllegalStateException("备份缺表或文件截断，缺少基表数 " + tables.size());
        }
        return HexFormat.of().formatHex(digest.digest());
    }
}
