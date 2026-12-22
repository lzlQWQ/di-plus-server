package com.diluxue.diplus.boot.module.system.login.service;

import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.boot.module.system.login.domain.LoginResultVO;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.login.domain.dto.LoginDTO;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.base.module.support.apiencrypt.service.ApiEncryptService;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.config.ConfigKeyEnum;
import com.diluxue.diplus.base.module.support.securityprotect.service.Level3ProtectConfigService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityLoginService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityPasswordService;
import com.diluxue.diplus.base.module.support.securityprotect.domain.LoginFailEntity;
import org.mockito.MockedStatic;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.constant.LoginDeviceEnum;
import com.diluxue.diplus.base.module.support.captcha.CaptchaService;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogResultEnum;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogService;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/**
 * 验证环境分支仅在开发和测试环境豁免图形验证码，且不会放宽预发和生产环境的验证码及账号校验。
 * @author Codex
 * @since 2026/09/20
 */
class LoginCaptchaTest {
    /** 待测密码登录入口。 */
    private LoginService loginService;
    /** 未知账号用于确认跳过验证码后仍拒绝非法身份。 */
    private UserService userService;
    /** 捕获登录失败审计。 */
    private LoginLogService loginLogService;
    /** 模拟验证码存储，不连接外部 Redis。 */
    private RedisService redisService;
    /** 每个用例独立使用的合法基础登录参数。 */
    private LoginDTO loginDTO;

    /** 执行流程：创建真实登录与验证码服务 -> 注入模拟依赖 -> 准备基础参数。 */
    @BeforeEach
    void setUp() {
        // 保留真实登录分支及验证码空值、过期、匹配和消费行为。
        loginService = new LoginService();
        // 账号默认不存在，测试不创建真实会话。
        userService = mock(UserService.class);
        // 审计仅捕获参数，不写入数据库。
        loginLogService = mock(LoginLogService.class);
        // 验证码缓存仅由当前用例提供。
        redisService = mock(RedisService.class);
        // 使用真实验证码服务，避免模拟成功掩盖空值校验失效。
        CaptchaService captchaService = new CaptchaService();
        // 注入验证码缓存边界。
        ReflectionTestUtils.setField(captchaService, "redisService", redisService);
        // 注入待测认证依赖。
        ReflectionTestUtils.setField(loginService, "captchaService", captchaService);
        // 注入账号查找边界。
        ReflectionTestUtils.setField(loginService, "userService", userService);
        // 注入认证审计边界。
        ReflectionTestUtils.setField(loginService, "loginLogService", loginLogService);
        // 准备可通过基本字段校验的请求。
        loginDTO = new LoginDTO();
        // 未知账号应被后续认证拒绝。
        loginDTO.setUsername("captcha-test");
        // 当前测试在解密前终止，不使用真实密码。
        loginDTO.setPassword("encrypted-test-password");
        // 使用允许的管理端设备。
        loginDTO.setLoginDevice(LoginDeviceEnum.PC.getValue());
    }

    /** 执行流程：设置开发或测试环境 -> 依次提交缺省、空及错误验证码 -> 确认账号仍被拒绝且未访问验证码缓存。 */
    @ParameterizedTest
    @EnumSource(value = SystemEnvironmentEnum.class, names = {"DEV", "TEST"})
    void devAndTestSkipCaptchaButRejectUnknownAccount(SystemEnvironmentEnum environment) {
        // 明确启用开发或测试环境分支。
        setEnvironment(environment);
        // 待覆盖的缺省、空串和错误验证码样本，验证免验证码环境均不触发缓存校验。
        String[] sampleCodes = {null, "", "wrong"};
        for (String code : sampleCodes) {
            // 同时覆盖验证码值和标识缺省或错误的请求。
            loginDTO.setCaptchaCode(code);
            // 错误标识也不能触发免验证码环境的验证码查询。
            loginDTO.setCaptchaUuid(code);
            // 跳过验证码后仍执行账号认证。
            assertEquals("登录名或密码错误！", loginService.login(loginDTO, "127.0.0.1", "test").getMsg());
        }
        // 验证每次登录尝试均确实执行账号检查。
        verify(userService, times(sampleCodes.length)).getByUsername("captcha-test");
        // 开发和测试环境不得读取或消费验证码缓存。
        verifyNoInteractions(redisService);
        // 每次认证失败仍必须记录审计。
        verify(loginLogService, times(sampleCodes.length))
                .log(argThat(log -> LoginLogResultEnum.LOGIN_FAIL.getValue().equals(log.getLoginResult())));
    }

    /** 执行流程：设置预发或生产环境 -> 依次验证空、过期、错误及有效验证码 -> 确认仅有效验证码进入账号认证。 */
    @ParameterizedTest
    @EnumSource(value = SystemEnvironmentEnum.class, names = {"PRE", "PROD"})
    void preAndProdEnvironmentsRequireValidCaptcha(SystemEnvironmentEnum environment) {
        // 每种部署环境必须遵循相同的验证码策略。
        setEnvironment(environment);
        // 缺省验证码在服务层被拒绝。
        assertEquals("请输入正确验证码", loginService.login(loginDTO, "127.0.0.1", "test").getMsg());
        // 空白验证码也不能进入账号认证。
        loginDTO.setCaptchaCode(" ");
        // 提供标识以独立验证验证码值的空白检查。
        loginDTO.setCaptchaUuid("test-uuid");
        // 空白值沿用原有错误提示。
        assertEquals("请输入正确验证码", loginService.login(loginDTO, "127.0.0.1", "test").getMsg());
        // 使用固定缓存键，避免依赖真实缓存配置。
        when(redisService.generateRedisKey(anyString(), anyString())).thenReturn("test-captcha-key");
        // 准备需要读取缓存的验证码。
        loginDTO.setCaptchaCode("1234");
        // 默认无缓存，代表验证码过期。
        assertEquals("验证码已过期，请刷新重试", loginService.login(loginDTO, "127.0.0.1", "test").getMsg());
        // 缓存中的验证码与输入不同。
        when(redisService.get("test-captcha-key")).thenReturn("5678");
        // 错误验证码被拒绝。
        assertEquals("验证码错误，请输入正确的验证码", loginService.login(loginDTO, "127.0.0.1", "test").getMsg());
        // 所有验证码失败均在查询账号之前终止。
        verifyNoInteractions(userService);
        // 每次验证码拒绝均保留失败审计。
        verify(loginLogService, times(4)).log(argThat(log -> "验证码校验失败".equals(log.getRemark())));
        // 有效验证码可以继续账号认证。
        loginDTO.setCaptchaCode("5678");
        // 未知账号仍被拒绝，说明验证码没有替代账号校验。
        assertEquals("登录名或密码错误！", loginService.login(loginDTO, "127.0.0.1", "test").getMsg());
        // 有效验证码按原逻辑消费，防止重复使用。
        verify(redisService).delete("test-captcha-key");
    }

    /** 执行流程：建立真实参数校验器 -> 验证验证码可省略 -> 验证账号、密码和终端限制仍有效。 */
    @Test
    void dtoKeepsIdentityConstraintsWithoutMandatoryCaptcha() {
        // 使用真实 Bean Validation，与 Controller 的 @Valid 约束一致。
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            // 验证码缺省不会在进入环境判断前被拒绝。
            assertTrue(factory.getValidator().validate(loginDTO).isEmpty());
            // 账号缺省仍应失败。
            loginDTO.setUsername(null);
            // 验证账号约束仍存在。
            assertFalse(factory.getValidator().validate(loginDTO).isEmpty());
            // 恢复账号后独立验证密码约束。
            loginDTO.setUsername("captcha-test");
            // 密码缺省仍应失败。
            loginDTO.setPassword(null);
            // 验证密码约束仍存在。
            assertFalse(factory.getValidator().validate(loginDTO).isEmpty());
            // 恢复密码后独立验证设备约束。
            loginDTO.setPassword("encrypted-test-password");
            // 构造枚举之外的设备。
            loginDTO.setLoginDevice(-1);
            // 验证设备约束仍存在。
            assertFalse(factory.getValidator().validate(loginDTO).isEmpty());
        }
    }

    /**
     * 验证免图形验证码不影响密码和邮箱双因子。
     * 执行流程：设置开发或测试环境 -> 准备有效账号及错误密码 -> 按参数启用双因子 -> 登录 -> 确认对应认证失败。
     * @param environment 免图形验证码的运行环境
     * @param twoFactor 是否启用邮箱双因子
     */
    @ParameterizedTest
    @CsvSource({"DEV,false", "DEV,true", "TEST,false", "TEST,true"})
    void devAndTestStillCheckPasswordAndEmail(SystemEnvironmentEnum environment, boolean twoFactor) {
        // 开发和测试环境仅跳过图形验证码。
        setEnvironment(environment);
        // 使用有效状态账号，使流程能够到达密码和双因子校验。
        UserEntity user = UserEntity.builder().id(1L).departmentId(1L).username("captcha-test")
                .userUid("test-uid").password("stored-hash")
                .deleted(DeletedEnum.NOT_DELETED.getValue()).disabledFlag(false).build();
        // 模拟已识别的账号。
        when(userService.getByUsername("captcha-test")).thenReturn(user);
        // 模拟解密边界，不使用真实密钥。
        ApiEncryptService encryption = mock(ApiEncryptService.class);
        // 输入密码与存储密码不匹配。
        when(encryption.decrypt(anyString())).thenReturn("wrong-password");
        // 注入解密依赖。
        ReflectionTestUtils.setField(loginService, "apiEncryptService", encryption);
        // 模拟系统配置，避免进入万能密码分支。
        ConfigService config = mock(ConfigService.class);
        // 万能密码与测试输入明确不同。
        when(config.getConfigValue(ConfigKeyEnum.SUPER_PASSWORD)).thenReturn(twoFactor ? "other-password" : "");
        // 注入配置读取边界。
        ReflectionTestUtils.setField(loginService, "configService", config);
        // 双因子开关由当前用例控制。
        Level3ProtectConfigService protection = mock(Level3ProtectConfigService.class);
        // 分别覆盖开启及关闭邮箱双因子的流程。
        when(protection.isTwoFactorLoginEnabled()).thenReturn(twoFactor);
        // 注入现有安全配置服务。
        ReflectionTestUtils.setField(loginService, "level3ProtectConfigService", protection);
        // 登录失败限制不阻挡当前密码测试。
        SecurityLoginService security = mock(SecurityLoginService.class);
        // 允许进入密码校验步骤。
        when(security.checkLogin(any(), any())).thenReturn(ResponseDTO.ok(new LoginFailEntity()));
        // 注入登录限制服务。
        ReflectionTestUtils.setField(loginService, "securityLoginService", security);
        // 保持密码校验结果失败，隔离具体密码哈希实现。
        try (MockedStatic<SecurityPasswordService> passwordCheck = mockStatic(SecurityPasswordService.class)) {
            // 分别确认邮箱必填和错误密码拒绝仍有效。
            assertEquals(twoFactor ? "请输入邮箱验证码" : "登录名或密码错误！",
                    loginService.login(loginDTO, "127.0.0.1", "test").getMsg());
            // 两种失败均通过统一认证审计记录。
            verify(loginLogService).log(argThat(log -> LoginLogResultEnum.LOGIN_FAIL.getValue().equals(log.getLoginResult())));
            // 跳过图形验证码后仍不访问其缓存。
            verifyNoInteractions(redisService);
        }
    }

    /**
     * 执行流程：模拟普通 ADMIN 验密 -> 签发时维护账号 -> 重读核验并确认单令牌清理。
     * @param changePassword 是否变更密码散列
     * @param changeUserUid 是否变更加盐标识
     */
    @ParameterizedTest
    @CsvSource({"false,false", "true,false", "false,true"})
    void adminPasswordSessionUsesCurrentCredentials(boolean changePassword, boolean changeUserUid) {
        setEnvironment(SystemEnvironmentEnum.TEST);
        // 稳定凭据样本同时验证原正常登录路径。
        UserEntity account = UserEntity.builder().id(42L).departmentId(1L).username("captcha-test")
                .userUid("test-uid").password("stored-hash").deleted(0).disabledFlag(false).build();
        when(userService.getByUsername("captcha-test")).thenReturn(account);
        when(userService.getById(42L)).thenReturn(account);
        when(userService.generateSaltPassword("test-password", "test-uid")).thenReturn("salted-password");
        // 解密、安全策略与资料装配均为模拟边界。
        ApiEncryptService encryption = mock(ApiEncryptService.class);
        when(encryption.decrypt(anyString())).thenReturn("test-password");
        // 未配置万能密码，确保本例只验证普通密码路径。
        ConfigService config = mock(ConfigService.class);
        // 关闭双因子以聚焦签发后的凭据复核。
        Level3ProtectConfigService policy = mock(Level3ProtectConfigService.class);
        // 允许普通验密，不使用真实失败计数存储。
        SecurityLoginService security = mock(SecurityLoginService.class);
        when(security.checkLogin(42L, UserTypeEnum.ADMIN_USER)).thenReturn(ResponseDTO.ok());
        // 本例仅需要账号到普通会话标识的映射，不执行全会话撤销。
        SessionRevocationService sessions = mock(SessionRevocationService.class);
        when(sessions.loginId(account)).thenReturn("1:42");
        // 捕获成功资料装配，变化分支不得调用它。
        LoginManager manager = mock(LoginManager.class);
        when(redisService.getOrInitLoginGeneration(42L)).thenReturn("gen-1");
        AdminRequestUser loginUser = new AdminRequestUser();
        loginUser.setId(42L);
        UserPermission permissions = new UserPermission();
        when(manager.loadLoginInfo(account, "gen-1")).thenReturn(loginUser);
        when(manager.loadUserPermission(42L, "gen-1")).thenReturn(permissions);
        ReflectionTestUtils.setField(loginService, "apiEncryptService", encryption);
        ReflectionTestUtils.setField(loginService, "configService", config);
        ReflectionTestUtils.setField(loginService, "level3ProtectConfigService", policy);
        ReflectionTestUtils.setField(loginService, "securityLoginService", security);
        ReflectionTestUtils.setField(loginService, "sessionRevocationService", sessions);
        ReflectionTestUtils.setField(loginService, "loginManager", manager);
        ReflectionTestUtils.setField(loginService, "redisService", redisService);
        // 资料拼装已由原测试覆盖，本例聚焦凭据重读、同代写入和本次令牌清理。
        LoginService login = spy(loginService);
        doReturn(new LoginResultVO()).when(login).getLoginResult(any(), anyString(), any());
        // 模拟普通账号维护恰好在签发期间完成，不运行真实登录。
        StpLogic logic = mock(StpLogic.class);
        when(logic.getTokenValue()).thenReturn("synthetic-admin-new-token");
        when(logic.getLoginIdByToken("synthetic-admin-new-token")).thenReturn("1:42");
        doAnswer(invocation -> {
            if (changePassword) account.setPassword("updated-hash");
            if (changeUserUid) account.setUserUid("updated-uid");
            return null;
        }).when(logic).login(any(), any(SaLoginParameter.class));
        try (MockedStatic<StpAdminUtil> stp = mockStatic(StpAdminUtil.class);
             MockedStatic<SecurityPasswordService> passwords = mockStatic(SecurityPasswordService.class)) {
            stp.when(StpAdminUtil::getLogic).thenReturn(logic);
            passwords.when(() -> SecurityPasswordService.matchesPwd("salted-password", "stored-hash")).thenReturn(true);
            if (changePassword || changeUserUid) {
                // 只拒绝已经变更的凭据，并保留原错误类型。
                BusinessException failure = assertThrows(BusinessException.class, () -> login.login(loginDTO, "127.0.0.1", "test"));
                assertEquals(UserErrorCode.LOGIN_STATE_INVALID, failure.getErrorCode());
                verify(logic).logoutByTokenValue("synthetic-admin-new-token");
                verify(manager, never()).loadLoginInfo(any(), anyString());
                verify(manager, never()).loadUserPermission(any(), anyString());
                verify(security, never()).removeLoginFail(any(), any());
                verify(loginLogService, never()).log(argThat(log -> LoginLogResultEnum.LOGIN_SUCCESS.getValue().equals(log.getLoginResult())));
            } else {
                assertTrue(login.login(loginDTO, "127.0.0.1", "test").getOk());
                verify(logic, never()).logoutByTokenValue(anyString());
                verify(manager).loadLoginInfo(account, "gen-1");
                verify(manager).loadUserPermission(42L, "gen-1");
                verify(security).removeLoginFail(42L, UserTypeEnum.ADMIN_USER);
            }
            verify(userService).getById(42L);
            // 不能为本次失败撤销其他设备或遍历同账号会话。
            verify(logic, never()).logout(any(Object.class));
            verify(logic, never()).logout();
            verify(logic, never()).getTerminalListByLoginId(any());
            verify(sessions, never()).removeSpecial(any(), any());
        }
    }

    /**
     * 验证登录交付前发生跨代、令牌已被撤销或写缓存失败时，均回收本次令牌且不交付登录结果。
     *
     * 执行流程：步骤一 -> 分别模拟交付前跨代（30038）、令牌失效（30007）与写缓存异常 ->
     * 步骤二 -> 断言均触发 cleanupIssued 注销本次令牌且不清除登录失败计数、不记成功日志。
     *
     * @param scenario 失败场景标识（staleGeneration/revokedToken/cacheWriteFailure）
     */
    @ParameterizedTest
    @CsvSource({"staleGeneration", "revokedToken", "cacheWriteFailure"})
    void loginDeliveryFailureCleansUpIssuedToken(String scenario) {
        setEnvironment(SystemEnvironmentEnum.TEST);
        UserEntity account = UserEntity.builder().id(42L).departmentId(1L).username("captcha-test")
                .userUid("test-uid").password("stored-hash").deleted(0).disabledFlag(false).build();
        when(userService.getByUsername("captcha-test")).thenReturn(account);
        when(userService.getById(42L)).thenReturn(account);
        when(userService.generateSaltPassword("test-password", "test-uid")).thenReturn("salted-password");
        ApiEncryptService encryption = mock(ApiEncryptService.class);
        when(encryption.decrypt(anyString())).thenReturn("test-password");
        ConfigService config = mock(ConfigService.class);
        Level3ProtectConfigService policy = mock(Level3ProtectConfigService.class);
        SecurityLoginService security = mock(SecurityLoginService.class);
        when(security.checkLogin(42L, UserTypeEnum.ADMIN_USER)).thenReturn(ResponseDTO.ok());
        SessionRevocationService sessions = mock(SessionRevocationService.class);
        when(sessions.loginId(account)).thenReturn("1:42");
        LoginManager manager = mock(LoginManager.class);
        AdminRequestUser loginUser = new AdminRequestUser();
        loginUser.setId(42L);
        when(manager.loadLoginInfo(account, "gen-1")).thenReturn(loginUser);
        if ("cacheWriteFailure".equals(scenario)) {
            when(redisService.getOrInitLoginGeneration(42L)).thenReturn("gen-1");
            when(manager.loadUserPermission(42L, "gen-1")).thenThrow(new IllegalStateException("redis write down"));
        } else if ("staleGeneration".equals(scenario)) {
            when(redisService.getOrInitLoginGeneration(42L)).thenReturn("gen-1", "gen-2");
            when(manager.loadUserPermission(42L, "gen-1")).thenReturn(new UserPermission());
        } else {
            when(redisService.getOrInitLoginGeneration(42L)).thenReturn("gen-1");
            when(manager.loadUserPermission(42L, "gen-1")).thenReturn(new UserPermission());
        }
        ReflectionTestUtils.setField(loginService, "apiEncryptService", encryption);
        ReflectionTestUtils.setField(loginService, "configService", config);
        ReflectionTestUtils.setField(loginService, "level3ProtectConfigService", policy);
        ReflectionTestUtils.setField(loginService, "securityLoginService", security);
        ReflectionTestUtils.setField(loginService, "sessionRevocationService", sessions);
        ReflectionTestUtils.setField(loginService, "loginManager", manager);
        ReflectionTestUtils.setField(loginService, "redisService", redisService);
        LoginService login = spy(loginService);
        doReturn(new LoginResultVO()).when(login).getLoginResult(any(), anyString(), any());

        StpLogic logic = mock(StpLogic.class);
        when(logic.getTokenValue()).thenReturn("issued-token");
        when(logic.getLoginIdByToken("issued-token")).thenReturn("revokedToken".equals(scenario) ? null : "1:42");

        try (MockedStatic<StpAdminUtil> stp = mockStatic(StpAdminUtil.class);
             MockedStatic<SecurityPasswordService> passwords = mockStatic(SecurityPasswordService.class)) {
            stp.when(StpAdminUtil::getLogic).thenReturn(logic);
            passwords.when(() -> SecurityPasswordService.matchesPwd("salted-password", "stored-hash")).thenReturn(true);
            if ("cacheWriteFailure".equals(scenario)) {
                assertThrows(IllegalStateException.class, () -> login.login(loginDTO, "127.0.0.1", "test"));
            } else {
                BusinessException ex = assertThrows(BusinessException.class, () -> login.login(loginDTO, "127.0.0.1", "test"));
                assertEquals("staleGeneration".equals(scenario)
                        ? UserErrorCode.AUTHORIZATION_CONFLICT
                        : UserErrorCode.LOGIN_STATE_INVALID, ex.getErrorCode());
            }
            verify(logic).logoutByTokenValue("issued-token");
            verify(security, never()).removeLoginFail(any(), any());
            verify(loginLogService, never()).log(argThat(log -> LoginLogResultEnum.LOGIN_SUCCESS.getValue().equals(log.getLoginResult())));
            verify(loginLogService).log(argThat(log -> "ADMIN_SESSION_FAILED".equals(log.getFailureCode())));
        }
    }

    /**
     * 设置当前测试的服务端环境。
     * 执行流程：构造环境对象 -> 注入登录服务。
     * @param environment 本次测试使用的环境
     */
    private void setEnvironment(SystemEnvironmentEnum environment) {
        // 复用生产环境对象，确保测试覆盖实际环境枚举比较。
        ReflectionTestUtils.setField(loginService, "systemEnvironment",
                new SystemEnvironment(environment == SystemEnvironmentEnum.PROD, "captcha-test", environment));
    }
}
