package com.diluxue.diplus.boot.config;

import com.diluxue.diplus.migration.StartupMigration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.mock.env.MockEnvironment;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 构建阶段拦截版本冲突和错误连接，验证备份校验器的拒绝条件。 */
class DevelopmentMigrationTest {
    @TempDir Path root;

    @Test
    void packagedScriptsAreCompleteAndUnique() throws Exception {
        DevelopmentMigration.extract(root);
        assertFalse(Files.exists(root.resolve("di_plus.sql")));
        String target = StartupMigration.prepare(root, Files.createDirectory(root.resolve("staged")));
        assertTrue(target.compareTo("20261223.07") >= 0);
    }

    @Test
    void rejectsTwoFeaturesSharingVersion() throws Exception {
        DevelopmentMigration.extract(root);
        Files.writeString(root.resolve("migration/versions/V20261223.04__other_team.sql"), "SELECT 17;");
        assertTrue(conflict().contains("版本重复"));
    }

    @Test
    void rejectsSameScriptEvenWhenRenumbered() throws Exception {
        DevelopmentMigration.extract(root);
        Path versions = root.resolve("migration/versions");
        Files.copy(versions.resolve("V20261223.04__system_code_rules.sql"), versions.resolve("V20991224.01__replay.sql"));
        assertTrue(conflict().contains("内容重复"));
    }

    private String conflict() {
        return assertThrows(IllegalArgumentException.class, () ->
                StartupMigration.prepare(root, Files.createDirectory(root.resolve("staged")))).getMessage();
    }

    @Test
    void onlyAcceptsSingleMainDatabase() {
        assertEquals(3307, DevelopmentMigration.endpoint("jdbc:mysql://localhost:3307/di_plus?useSSL=false").getPort());
        for (String target : new String[]{"host/xxl_job", "host/db", "a,b/di_plus", "host/di_plus?user=x", "a@b/di_plus"}) {
            assertThrows(IllegalArgumentException.class, () -> DevelopmentMigration.endpoint("jdbc:mysql://" + target));
        }
    }

    @Test
    void otherProfilesDisabledAndRemoteWithoutBindingSkipBeforeConnecting() {
        try (var context = new GenericApplicationContext()) {
            var env = new MockEnvironment();
            context.setEnvironment(env);
            var check = new DevelopmentMigration();
            for (String profile : new String[]{"test", "prod"}) {
                env.setActiveProfiles(profile);
                check.initialize(context);
            }
            env.setActiveProfiles("dev", "prod");
            check.initialize(context);
            env.setActiveProfiles("dev");
            env.setProperty("di-plus.migration.enabled", "false");
            check.initialize(context);
            env.setProperty("di-plus.migration.enabled", "true");
            env.setProperty("spring.datasource.url", "jdbc:p6spy:mysql://other:3307/di_plus");
            check.initialize(context);
        }
    }

    @Test
    void backupRequiresAllTablesAndCompleteFooter() throws Exception {
        Path part = root.resolve("test.partial");
        String table = "CREATE TABLE `example` (id INT);\n";
        Files.writeString(part, table);
        assertThrows(IllegalStateException.class, () -> MigrationBackup.validate(database(), part));
        Files.writeString(part, "-- Dump completed on 2026-12-23\n");
        assertThrows(IllegalStateException.class, () -> MigrationBackup.validate(database(), part));
        Files.writeString(part, table + "-- Dump completed on 2026-12-23\n");
        assertEquals(64, MigrationBackup.validate(database(), part).length());
    }

    private Connection database() throws Exception {
        Connection db = mock(Connection.class);
        Statement statement = mock(Statement.class);
        ResultSet rows = mock(ResultSet.class);
        when(db.createStatement()).thenReturn(statement);
        when(statement.executeQuery(anyString())).thenReturn(rows);
        when(rows.next()).thenReturn(true, false);
        when(rows.getString(1)).thenReturn("example");
        when(rows.getString(2)).thenReturn("InnoDB");
        return db;
    }
}
