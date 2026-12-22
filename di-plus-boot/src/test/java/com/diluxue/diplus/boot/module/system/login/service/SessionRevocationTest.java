package com.diluxue.diplus.boot.module.system.login.service;

import cn.dev33.satoken.session.SaTerminalInfo;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.config.JsonConfig;
import com.diluxue.diplus.base.constant.LoginDeviceEnum;
import com.diluxue.diplus.base.handler.GlobalExceptionHandler;
import com.diluxue.diplus.base.module.support.apiencrypt.service.ApiEncryptService;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import com.diluxue.diplus.base.module.support.config.ConfigKeyEnum;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogResultEnum;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogService;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityLoginService;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.login.domain.LoginResultVO;
import com.diluxue.diplus.boot.module.system.login.domain.dto.LoginDTO;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 后台会话撤销、特殊会话与退出审计行为测试。
 *
 * @author lzl
 */
class SessionRevocationTest {

    @Test
    void currentLogoutAuditsOrdinaryAndSpecialAfterCleanupFailure() {
        for (boolean special : List.of(false, true)) {
            LoginService login = new LoginService();
            UserService users = mock(UserService.class);
            SessionRevocationService sessions = new SessionRevocationService();
            RedisService redis = mock(RedisService.class);
            LoginManager manager = mock(LoginManager.class);
            LoginLogService audit = mock(LoginLogService.class);
            StpLogic logic = mock(StpLogic.class);
            UserEntity account = UserEntity.builder().id(42L).departmentId(1L).username("synthetic").build();
            AdminRequestUser operator = new AdminRequestUser();
            operator.setId(42L);
            operator.setDepartmentId(1L);
            String loginId = special ? "S:synthetic:42" : "1:42";
            SaTerminalInfo terminal = new SaTerminalInfo().setTokenValue("current").setExtra(SessionRevocationService.AUTH_TYPE, special ? 3 : 1);
            IllegalStateException failure = new IllegalStateException("synthetic cleanup failure");
            ReflectionTestUtils.setField(login, "userService", users);
            ReflectionTestUtils.setField(login, "sessionRevocationService", sessions);
            ReflectionTestUtils.setField(sessions, "redisService", redis);
            ReflectionTestUtils.setField(sessions, "loginManager", manager);
            ReflectionTestUtils.setField(sessions, "loginLogService", audit);
            when(users.getById(42L)).thenReturn(account);
            when(logic.getTokenValue()).thenReturn("current");
            when(logic.getLoginIdAsString()).thenReturn(loginId);
            when(logic.getTerminalInfoByToken("current")).thenReturn(terminal);
            if (special) {
                when(redis.generateRedisKey(anyString(), eq("42"))).thenReturn("synthetic-index");
                doThrow(failure).when(redis).hashDelete("synthetic-index", loginId);
            } else {
                when(redis.rotateLoginGeneration(42L)).thenReturn("gen-old");
                doThrow(failure).when(manager).clearUserLoginInfo(42L, "gen-old");
            }
            try (MockedStatic<StpAdminUtil> admin = mockStatic(StpAdminUtil.class)) {
                admin.when(StpAdminUtil::getLogic).thenReturn(logic);
                assertSame(failure, assertThrows(IllegalStateException.class, () -> login.logout(operator)));
                verify(logic, times(1)).logoutByTokenValue("current");
                verify(logic, never()).logout(any(Object.class));
                verify(logic, never()).getTerminalListByLoginId(any());
                if (!special) {
                    // 身份缓存驱逐失败时仍继续驱逐权限缓存
                    verify(manager).clearUserPermission(42L, "gen-old");
                }
                verify(audit, times(1)).log(argThat(event -> event.getAuthType().equals(special ? 3 : 1)
                        && event.getLoginResult().equals(LoginLogResultEnum.LOGIN_OUT.getValue()) && event.getUserId().equals(42L)));
                verifyNoMoreInteractions(audit);
            }
        }
    }

    @Test
    void earlyAuthenticationExceptionHasTerminalAudit() {
        LoginService login = new LoginService();
        UserService users = mock(UserService.class);
        LoginLogService audit = mock(LoginLogService.class);
        ReflectionTestUtils.setField(login, "userService", users);
        ReflectionTestUtils.setField(login, "loginLogService", audit);
        ReflectionTestUtils.setField(login, "systemEnvironment", new SystemEnvironment(false, "di-plus", SystemEnvironmentEnum.DEV));
        LoginDTO form = new LoginDTO();
        form.setUsername("synthetic-admin");
        form.setLoginDevice(LoginDeviceEnum.PC.getValue());
        when(users.getByUsername("synthetic-admin")).thenThrow(new IllegalStateException("synthetic account store failure"));
        assertThrows(IllegalStateException.class, () -> login.login(form, "127.0.0.1", "test"));
        verify(audit).log(argThat(event -> event.getLoginResult().equals(LoginLogResultEnum.LOGIN_FAIL.getValue())
                && event.getFailureCode().equals("ADMIN_AUTHENTICATION_FAILED")));
    }

    @Test
    void specialPasswordKeepsOriginalBypassesAndExpiry() {
        LoginService login = spy(new LoginService());
        UserService users = mock(UserService.class);
        ApiEncryptService encryption = mock(ApiEncryptService.class);
        ConfigService config = mock(ConfigService.class);
        SecurityLoginService security = mock(SecurityLoginService.class);
        SessionRevocationService sessions = mock(SessionRevocationService.class);
        LoginManager manager = mock(LoginManager.class);
        LoginLogService audit = mock(LoginLogService.class);
        UserEntity account = UserEntity.builder().id(42L).departmentId(1L).username("synthetic-admin").deleted(0).disabledFlag(false).build();
        when(users.getByUsername("synthetic-admin")).thenReturn(account);
        when(users.getById(42L)).thenReturn(account);
        when(encryption.decrypt("encrypted")).thenReturn("synthetic-special");
        when(config.getConfigValue(ConfigKeyEnum.SUPER_PASSWORD)).thenReturn("synthetic-special");
        AdminRequestUser user = new AdminRequestUser();
        user.setId(42L);
        RedisService redis = mock(RedisService.class);
        when(redis.getOrInitLoginGeneration(42L)).thenReturn("gen-special");
        when(manager.loadLoginInfo(account, "gen-special")).thenReturn(user);
        when(manager.loadUserPermission(42L, "gen-special")).thenReturn(new UserPermission());
        doReturn(new LoginResultVO()).when(login).getLoginResult(any(), anyString(), any());
        ReflectionTestUtils.setField(login, "userService", users);
        ReflectionTestUtils.setField(login, "apiEncryptService", encryption);
        ReflectionTestUtils.setField(login, "configService", config);
        ReflectionTestUtils.setField(login, "securityLoginService", security);
        ReflectionTestUtils.setField(login, "sessionRevocationService", sessions);
        ReflectionTestUtils.setField(login, "loginManager", manager);
        ReflectionTestUtils.setField(login, "loginLogService", audit);
        ReflectionTestUtils.setField(login, "redisService", redis);
        ReflectionTestUtils.setField(login, "systemEnvironment", new SystemEnvironment(false, "test", SystemEnvironmentEnum.DEV));
        LoginDTO form = new LoginDTO();
        form.setUsername("synthetic-admin");
        form.setPassword("encrypted");
        form.setLoginDevice(LoginDeviceEnum.PC.getValue());
        StpLogic logic = mock(StpLogic.class);
        when(logic.getTokenValue()).thenReturn("synthetic-token");
        when(logic.getLoginIdByToken("synthetic-token")).thenAnswer(invocation ->
                mockingDetails(logic).getInvocations().stream()
                        .filter(inv -> "login".equals(inv.getMethod().getName()))
                        .map(inv -> inv.getArgument(0))
                        .findFirst().orElse(null));
        try (MockedStatic<StpAdminUtil> admin = mockStatic(StpAdminUtil.class)) {
            admin.when(StpAdminUtil::getLogic).thenReturn(logic);
            assertTrue(login.login(form, "127.0.0.1", "test").getOk());
            verify(logic).login(argThat(id -> id.toString().startsWith("S:") && id.toString().endsWith(":42")),
                    argThat((SaLoginParameter parameter) -> parameter.getTimeout() == 1800
                            && parameter.getTerminalExtra(SessionRevocationService.AUTH_TYPE).equals(3)));
            verify(security, never()).checkLogin(any(), any());
            verify(sessions).registerSpecial(eq(42L), startsWith("S:"));
            verify(audit).log(argThat(event -> event.getAuthType().equals(3)
                    && event.getLoginResult().equals(LoginLogResultEnum.LOGIN_SUCCESS.getValue())));
        }
    }

    @Test
    void revokesOrdinaryAndSpecialAdminSessions() {
        SessionRevocationService service = new SessionRevocationService();
        RedisService redis = mock(RedisService.class);
        LoginManager manager = mock(LoginManager.class);
        LoginLogService audit = mock(LoginLogService.class);
        ReflectionTestUtils.setField(service, "redisService", redis);
        ReflectionTestUtils.setField(service, "loginManager", manager);
        ReflectionTestUtils.setField(service, "loginLogService", audit);
        when(redis.generateRedisKey(anyString(), eq("9"))).thenReturn("test:special:9");
        when(redis.hashEntries("test:special:9")).thenReturn(Map.of("S:random:9", System.currentTimeMillis() / 1000 + 100));
        when(redis.rotateLoginGeneration(9L)).thenReturn("gen-9");
        StpLogic logic = mock(StpLogic.class);
        SaTerminalInfo ordinary = new SaTerminalInfo().setTokenValue("ordinary").setExtra(SessionRevocationService.AUTH_TYPE, 1);
        SaTerminalInfo special = new SaTerminalInfo().setTokenValue("special").setExtra(SessionRevocationService.AUTH_TYPE, 3);
        when(logic.getTerminalListByLoginId("1:9")).thenReturn(List.of(ordinary));
        when(logic.getTerminalListByLoginId("S:random:9")).thenReturn(List.of(special));
        UserEntity target = UserEntity.builder().id(9L).departmentId(1L).username("synthetic").build();
        try (MockedStatic<StpAdminUtil> admin = mockStatic(StpAdminUtil.class)) {
            admin.when(StpAdminUtil::getLogic).thenReturn(logic);
            service.revokeAll(List.of(target));
            // 核对严格顺序：先注销全部普通与特殊终端，再换代，最后驱逐旧代两类缓存
            InOrder order = inOrder(logic, redis, manager);
            order.verify(logic).logoutByTokenValue("ordinary");
            order.verify(logic).logout("S:random:9");
            order.verify(redis).hashDelete("test:special:9", "S:random:9");
            order.verify(redis).rotateLoginGeneration(9L);
            order.verify(manager).clearUserLoginInfo(9L, "gen-9");
            order.verify(manager).clearUserPermission(9L, "gen-9");
        }
        verify(audit).log(argThat(event -> event.getAuthType().equals(3)
                && event.getLoginResult().equals(LoginLogResultEnum.FORCE_OUT.getValue())
                && Integer.valueOf(AuditSourceAppEnum.ADMIN.getValue()).equals(event.getSourceApp())));
    }

    /**
     * 验证同一事务多次登记去重且只注册一次提交后同步，回滚时不注销不换代。
     *
     * 执行流程：步骤一 -> 启用事务同步，同一事务重复登记相同账号并验证仅注册 1 个回调且回滚零执行 ->
     * 步骤二 -> 再次启用事务同步，重复登记多个账号并触发 afterCommit ->
     * 步骤三 -> 验证离线账号仍换代清缓存、每账号仅处理一次。
     */
    @Test
    void afterCommitDeduplicatesWithinTransactionAndSkipsOnRollback() {
        SessionRevocationService service = new SessionRevocationService();
        RedisService redis = mock(RedisService.class);
        LoginManager manager = mock(LoginManager.class);
        LoginLogService audit = mock(LoginLogService.class);
        ReflectionTestUtils.setField(service, "redisService", redis);
        ReflectionTestUtils.setField(service, "loginManager", manager);
        ReflectionTestUtils.setField(service, "loginLogService", audit);

        UserEntity u1 = UserEntity.builder().id(101L).username("u1").build();
        UserEntity u2 = UserEntity.builder().id(102L).username("u2").build();

        // 1. 回滚分支：登记两次仅注册一次同步，afterCompletion(ROLLED_BACK) 不注销不换代
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.refreshPermissionsAfterCommit(List.of(u1));
            service.refreshPermissionsAfterCommit(List.of(u1, u2));
            List<TransactionSynchronization> syncs = TransactionSynchronizationManager.getSynchronizations();
            assertEquals(1, syncs.size());
            syncs.get(0).afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            verifyNoInteractions(redis, manager, audit);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        // 2. 提交分支：离线账号（无任何终端）仍按去重名单各处理一次，执行换代并驱逐旧代两键
        StpLogic logic = mock(StpLogic.class);
        when(logic.getTerminalListByLoginId(anyString())).thenReturn(List.of());
        when(redis.generateRedisKey(anyString(), eq("101"))).thenReturn("special:101");
        when(redis.generateRedisKey(anyString(), eq("102"))).thenReturn("special:102");
        when(redis.hashEntries(anyString())).thenReturn(Map.of());
        when(redis.rotateLoginGeneration(101L)).thenReturn("g-101");
        when(redis.rotateLoginGeneration(102L)).thenReturn("g-102");

        TransactionSynchronizationManager.initSynchronization();
        try (MockedStatic<StpAdminUtil> admin = mockStatic(StpAdminUtil.class)) {
            admin.when(StpAdminUtil::getLogic).thenReturn(logic);
            service.refreshPermissionsAfterCommit(List.of(u1, u1));
            service.refreshPermissionsAfterCommit(List.of(u1, u2));
            List<TransactionSynchronization> syncs = TransactionSynchronizationManager.getSynchronizations();
            assertEquals(1, syncs.size());
            syncs.get(0).afterCommit();
            syncs.get(0).afterCompletion(TransactionSynchronization.STATUS_COMMITTED);

            verifyNoInteractions(logic, audit);
            verify(redis, times(1)).rotateLoginGeneration(101L);
            verify(redis, times(1)).rotateLoginGeneration(102L);
            verify(manager, times(1)).clearUserLoginInfo(101L, "g-101");
            verify(manager, times(1)).clearUserPermission(101L, "g-101");
            verify(manager, times(1)).clearUserLoginInfo(102L, "g-102");
            verify(manager, times(1)).clearUserPermission(102L, "g-102");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    /**
     * 验证部分注销失败保留特殊索引、两键之一驱逐失败继续驱逐另一键，并统一抛出 30039 返回字符串数组 failedUserIds。
     *
     * 执行流程：步骤一 -> 构造 3 个目标账号（账号 1 特殊终端注销失败、账号 2 仅身份键驱逐失败、账号 3 全部成功） ->
     * 步骤二 -> 调用 revokeAll 断言抛出 30039 且携带去重 failedUserIds=[90071992547409931, 202] ->
     * 步骤三 -> 验证失败特殊索引未删除、两键均尝试清理、第 3 个账号不受影响，并经 GlobalExceptionHandler 序列化为字符串数组。
     *
     * @throws Exception JSON 序列化失败时抛出
     */
    @Test
    void partialRevocationOrEvictionFailurePreservesSpecialIndexAndReturns30039WithStringIds() throws Exception {
        SessionRevocationService service = new SessionRevocationService();
        RedisService redis = mock(RedisService.class);
        LoginManager manager = mock(LoginManager.class);
        LoginLogService audit = mock(LoginLogService.class);
        ReflectionTestUtils.setField(service, "redisService", redis);
        ReflectionTestUtils.setField(service, "loginManager", manager);
        ReflectionTestUtils.setField(service, "loginLogService", audit);

        long largeUserId = 90071992547409931L;
        UserEntity u1 = UserEntity.builder().id(largeUserId).username("u1").build();
        UserEntity u2 = UserEntity.builder().id(202L).username("u2").build();
        UserEntity u3 = UserEntity.builder().id(203L).username("u3").build();

        long futureEpoch = System.currentTimeMillis() / 1000 + 300;
        when(redis.generateRedisKey(anyString(), eq(String.valueOf(largeUserId)))).thenReturn("special:u1");
        when(redis.generateRedisKey(anyString(), eq("202"))).thenReturn("special:202");
        when(redis.generateRedisKey(anyString(), eq("203"))).thenReturn("special:203");
        when(redis.hashEntries("special:u1")).thenReturn(Map.of("S:fail:" + largeUserId, futureEpoch));
        when(redis.hashEntries("special:202")).thenReturn(Map.of());
        when(redis.hashEntries("special:203")).thenReturn(Map.of());
        when(redis.rotateLoginGeneration(largeUserId)).thenReturn("g-u1");
        when(redis.rotateLoginGeneration(202L)).thenReturn("g-202");
        when(redis.rotateLoginGeneration(203L)).thenReturn("g-203");
        // u2 身份缓存驱逐失败，仍必须继续驱逐 u2 的权限缓存
        doThrow(new IllegalStateException("evict login info failed"))
                .when(manager).clearUserLoginInfo(202L, "g-202");

        StpLogic logic = mock(StpLogic.class);
        SaTerminalInfo u1Ordinary = new SaTerminalInfo().setTokenValue("t-u1").setExtra(SessionRevocationService.AUTH_TYPE, 1);
        SaTerminalInfo u3Ordinary = new SaTerminalInfo().setTokenValue("t-u3").setExtra(SessionRevocationService.AUTH_TYPE, 1);
        when(logic.getTerminalListByLoginId("1:" + largeUserId)).thenReturn(List.of(u1Ordinary));
        when(logic.getTerminalListByLoginId("1:202")).thenReturn(List.of());
        when(logic.getTerminalListByLoginId("1:203")).thenReturn(List.of(u3Ordinary));
        // u1 的特殊终端注销失败，必须保留其特殊索引不删
        doThrow(new IllegalStateException("special logout failed")).when(logic).logout("S:fail:" + largeUserId);

        BusinessException thrown;
        try (MockedStatic<StpAdminUtil> admin = mockStatic(StpAdminUtil.class)) {
            admin.when(StpAdminUtil::getLogic).thenReturn(logic);
            thrown = assertThrows(BusinessException.class, () -> service.revokeAll(List.of(u1, u2, u3, u1)));
            // u1 普通端成功注销，特殊端失败但索引保留，仍继续换代清缓存
            verify(logic).logoutByTokenValue("t-u1");
            verify(redis, never()).hashDelete("special:u1", "S:fail:" + largeUserId);
            verify(manager).clearUserLoginInfo(largeUserId, "g-u1");
            verify(manager).clearUserPermission(largeUserId, "g-u1");
            // u2 两键之一失败仍继续驱逐另一键
            verify(manager).clearUserLoginInfo(202L, "g-202");
            verify(manager).clearUserPermission(202L, "g-202");
            // u3 不受前面失败影响，完整下线并清理缓存
            verify(logic).logoutByTokenValue("t-u3");
            verify(manager).clearUserLoginInfo(203L, "g-203");
            verify(manager).clearUserPermission(203L, "g-203");
        }

        assertEquals(UserErrorCode.SESSION_CLEANUP_INCOMPLETE, thrown.getErrorCode());
        SessionRevocationService.CleanupFailureData data =
                assertInstanceOf(SessionRevocationService.CleanupFailureData.class, thrown.getData());
        assertEquals(List.of(largeUserId, 202L), data.failedUserIds());

        // 经 GlobalExceptionHandler 与主 ObjectMapper 序列化后，data.failedUserIds 为去重非空字符串数组
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        ReflectionTestUtils.setField(handler, "systemEnvironment",
                new SystemEnvironment(false, "di-plus", SystemEnvironmentEnum.TEST));
        ResponseDTO<?> response = handler.businessExceptionHandler(thrown);
        Jackson2ObjectMapperBuilder builder = new Jackson2ObjectMapperBuilder();
        new JsonConfig().customizer().customize(builder);
        ObjectMapper mapper = builder.build();
        JsonNode json = mapper.readTree(mapper.writeValueAsString(response));
        assertFalse(json.get("ok").asBoolean());
        assertEquals(30039, json.get("code").asInt());
        JsonNode failedNode = json.get("data").get("failedUserIds");
        assertTrue(failedNode.isArray());
        assertEquals(2, failedNode.size());
        assertTrue(failedNode.get(0).isTextual());
        assertEquals(String.valueOf(largeUserId), failedNode.get(0).asText());
        assertTrue(failedNode.get(1).isTextual());
        assertEquals("202", failedNode.get(1).asText());
    }

    /**
     * 授权变更未能切换版本时尝试注销账号，已成功换代但旧缓存清理失败时保留登录。
     *
     * 执行流程：步骤一 -> 分别模拟换代和旧键清理异常 -> 步骤二 -> 核对注销范围和清理失败报告。
     */
    @Test
    void onlyRotationFailureRequiresEmergencyLogout() {
        // 两个账号分别在切换版本前后失败
        UserEntity first = UserEntity.builder().id(101L).build();
        UserEntity second = UserEntity.builder().id(102L).build();
        RedisService redis = mock(RedisService.class);
        LoginManager manager = mock(LoginManager.class);
        SessionRevocationService service = new SessionRevocationService();
        ReflectionTestUtils.setField(service, "redisService", redis);
        ReflectionTestUtils.setField(service, "loginManager", manager);
        StpLogic logic = mock(StpLogic.class);
        when(redis.rotateLoginGeneration(101L)).thenThrow(new IllegalStateException("rotation failed"));
        when(redis.rotateLoginGeneration(102L)).thenReturn("old");
        doThrow(new IllegalStateException("eviction failed")).when(manager).clearUserLoginInfo(102L, "old");
        try (MockedStatic<StpAdminUtil> admin = mockStatic(StpAdminUtil.class)) {
            admin.when(StpAdminUtil::getLogic).thenReturn(logic);
            // 首个账号失败不阻断后续账号的换代和清理
            BusinessException failure = assertThrows(BusinessException.class,
                    () -> service.refreshPermissionsAfterCommit(List.of(first, second)));
            assertEquals(UserErrorCode.SESSION_CLEANUP_INCOMPLETE, failure.getErrorCode());
            verify(logic).getTerminalListByLoginId(service.loginId(first));
            verify(logic, never()).getTerminalListByLoginId(service.loginId(second));
            verify(manager).clearUserPermission(102L, "old");
        }
    }

    /**
     * 同一事务内权限变更与安全操作合并，只有安全操作的目标注销。
     *
     * 执行流程：步骤一 -> 交错登记两个账号的两种请求 -> 步骤二 -> 模拟提交并核对终端与换代次数。
     */
    @Test
    void securityActionWinsForItsAccountOnly() {
        // 使用两个账号验证事务内隔离
        UserEntity first = UserEntity.builder().id(101L).build();
        UserEntity second = UserEntity.builder().id(102L).build();
        // 注入独立的缓存与终端探针
        RedisService redis = mock(RedisService.class);
        SessionRevocationService service = new SessionRevocationService();
        ReflectionTestUtils.setField(service, "redisService", redis);
        StpLogic logic = mock(StpLogic.class);
        TransactionSynchronizationManager.initSynchronization();
        try (MockedStatic<StpAdminUtil> admin = mockStatic(StpAdminUtil.class)) {
            admin.when(StpAdminUtil::getLogic).thenReturn(logic);
            // 该账号在安全操作前后都有角色变更，不能降级为普通刷新
            service.refreshPermissionsAfterCommit(List.of(first, second));
            service.revokeSessionsAfterCommit(List.of(second));
            service.refreshPermissionsAfterCommit(List.of(second));
            verifyNoInteractions(logic, redis);
            // 模拟事务成功提交并完成资源释放
            TransactionSynchronization sync = TransactionSynchronizationManager.getSynchronizations().get(0);
            sync.afterCommit();
            sync.afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
            // 只枚举强制下线目标，两个账号均换代一次
            verify(logic, never()).getTerminalListByLoginId(service.loginId(first));
            verify(logic).getTerminalListByLoginId(service.loginId(second));
            verify(redis).rotateLoginGeneration(101L);
            verify(redis).rotateLoginGeneration(102L);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    /**
     * 权限探测只认可当前有效令牌，不能延长空闲会话。
     *
     * 执行流程：步骤一 -> 分别校验普通和特殊会话 -> 步骤二 -> 核对失效令牌被拒绝且从未更新活跃时间。
     */
    @Test
    void permissionProbeUsesOnlyCurrentIdentityAndDoesNotRenew() {
        // 使用可控的令牌映射与缓存版本模拟两类登录
        LoginService login = new LoginService();
        RedisService redis = mock(RedisService.class);
        ReflectionTestUtils.setField(login, "redisService", redis);
        StpLogic logic = mock(StpLogic.class);
        when(logic.getTokenValue()).thenReturn("probe");
        when(logic.getLoginIdByToken("probe")).thenReturn("1:42", "S:test:42", null);
        when(redis.getOrInitLoginGeneration(42L)).thenReturn("v1", "v2");
        try (MockedStatic<StpAdminUtil> admin = mockStatic(StpAdminUtil.class)) {
            admin.when(StpAdminUtil::getLogic).thenReturn(logic);
            // 两次独立探测之间模拟一次授权变化
            login.bindPermissionProbe();
            assertEquals("v1", login.currentPermissionVersion());
            login.clearCurrentSession();
            login.bindPermissionProbe();
            assertEquals("v2", login.currentPermissionVersion());
            login.clearCurrentSession();
            // 失效会话不能再读取版本，禁止隐式或显式续期
            assertThrows(BusinessException.class, login::bindPermissionProbe);
            assertThrows(BusinessException.class, login::currentPermissionVersion);
            verify(logic, never()).checkLogin();
            verify(logic, never()).updateLastActiveToNow();
            verify(redis, times(2)).getOrInitLoginGeneration(42L);
        } finally {
            login.clearCurrentSession();
        }
    }
}
