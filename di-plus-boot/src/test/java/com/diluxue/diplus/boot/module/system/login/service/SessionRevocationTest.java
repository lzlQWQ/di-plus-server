package com.diluxue.diplus.boot.module.system.login.service;

import cn.dev33.satoken.session.SaTerminalInfo;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.constant.LoginDeviceEnum;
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
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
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
                doThrow(failure).when(manager).clearUserLoginInfo(42L);
            }
            try (MockedStatic<StpAdminUtil> admin = mockStatic(StpAdminUtil.class)) {
                admin.when(StpAdminUtil::getLogic).thenReturn(logic);
                assertSame(failure, assertThrows(IllegalStateException.class, () -> login.logout(operator)));
                verify(logic, times(1)).logoutByTokenValue("current");
                verify(logic, never()).logout(any(Object.class));
                verify(logic, never()).getTerminalListByLoginId(any());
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
        when(manager.loadLoginInfo(account)).thenReturn(user);
        doReturn(new LoginResultVO()).when(login).getLoginResult(any(), anyString());
        ReflectionTestUtils.setField(login, "userService", users);
        ReflectionTestUtils.setField(login, "apiEncryptService", encryption);
        ReflectionTestUtils.setField(login, "configService", config);
        ReflectionTestUtils.setField(login, "securityLoginService", security);
        ReflectionTestUtils.setField(login, "sessionRevocationService", sessions);
        ReflectionTestUtils.setField(login, "loginManager", manager);
        ReflectionTestUtils.setField(login, "loginLogService", audit);
        ReflectionTestUtils.setField(login, "systemEnvironment", new SystemEnvironment(false, "test", SystemEnvironmentEnum.DEV));
        LoginDTO form = new LoginDTO();
        form.setUsername("synthetic-admin");
        form.setPassword("encrypted");
        form.setLoginDevice(LoginDeviceEnum.PC.getValue());
        StpLogic logic = mock(StpLogic.class);
        when(logic.getTokenValue()).thenReturn("synthetic-token");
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
        StpLogic logic = mock(StpLogic.class);
        SaTerminalInfo ordinary = new SaTerminalInfo().setTokenValue("ordinary").setExtra(SessionRevocationService.AUTH_TYPE, 1);
        SaTerminalInfo special = new SaTerminalInfo().setTokenValue("special").setExtra(SessionRevocationService.AUTH_TYPE, 3);
        when(logic.getTerminalListByLoginId("1:9")).thenReturn(List.of(ordinary));
        when(logic.getTerminalListByLoginId("S:random:9")).thenReturn(List.of(special));
        UserEntity target = UserEntity.builder().id(9L).departmentId(1L).username("synthetic").build();
        try (MockedStatic<StpAdminUtil> admin = mockStatic(StpAdminUtil.class)) {
            admin.when(StpAdminUtil::getLogic).thenReturn(logic);
            service.revokeAll(List.of(target));
            verify(logic).logoutByTokenValue("ordinary");
            verify(logic).logout("S:random:9");
        }
        verify(redis).hashDelete("test:special:9", "S:random:9");
        verify(manager).clearUserLoginInfo(9L);
        verify(audit).log(argThat(event -> event.getAuthType().equals(3)
                && event.getLoginResult().equals(LoginLogResultEnum.FORCE_OUT.getValue())
                && Integer.valueOf(AuditSourceAppEnum.ADMIN.getValue()).equals(event.getSourceApp())));
    }
}
