package com.diluxue.diplus.boot.module.system.login.service;

import cn.dev33.satoken.session.SaTerminalInfo;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.lang.UUID;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.extra.servlet.JakartaServletUtil;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.ErrorCode;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.constant.RequestHeaderConst;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.SystemEnvironment;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.EnumUtil;
import com.diluxue.diplus.base.constant.LoginDeviceEnum;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import com.diluxue.diplus.base.module.support.apiencrypt.service.ApiEncryptService;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import com.diluxue.diplus.base.module.support.captcha.CaptchaService;
import com.diluxue.diplus.base.module.support.captcha.domain.CaptchaVO;
import com.diluxue.diplus.base.module.support.captcha.domain.dto.CaptchaDTO;
import com.diluxue.diplus.base.module.support.config.ConfigKeyEnum;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.loginlog.LoginAuthTypeEnum;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogResultEnum;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogService;
import com.diluxue.diplus.base.module.support.loginlog.domain.LoginLogEntity;
import com.diluxue.diplus.base.module.support.loginlog.domain.LoginLogVO;
import com.diluxue.diplus.base.module.support.mail.MailService;
import com.diluxue.diplus.base.module.support.mail.constant.MailTemplateCodeEnum;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.base.module.support.securityprotect.domain.LoginFailEntity;
import com.diluxue.diplus.base.module.support.securityprotect.service.Level3ProtectConfigService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityLoginService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityPasswordService;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.login.domain.LoginResultVO;
import com.diluxue.diplus.boot.module.system.login.domain.dto.LoginDTO;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.menu.domain.vo.MenuVO;
import com.diluxue.diplus.boot.module.system.role.domain.vo.RoleVO;
import com.diluxue.diplus.boot.module.system.role.service.RoleMenuService;
import com.diluxue.diplus.boot.module.system.role.service.UserRoleService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;

/**
 * 管理端凭据验证、会话签发和登录审计服务。
 *
 * @author lzl
 * @since 2026/12/18
 */
@Slf4j
@Service
public class LoginService implements StpInterface {

    private static final String SPECIAL_PREFIX = "S:";
    private static final String ADMIN_LOGIN_TYPE = "admin";

    @Resource
    private UserService userService;
    @Resource
    private CaptchaService captchaService;
    @Resource
    private SystemEnvironment systemEnvironment;
    @Resource
    private ConfigService configService;
    @Resource
    private LoginLogService loginLogService;
    @Resource
    private UserRoleService userRoleService;
    @Resource
    private RoleMenuService roleMenuService;
    @Resource
    private SecurityLoginService securityLoginService;
    @Resource
    private SecurityPasswordService protectPasswordService;
    @Resource
    private ApiEncryptService apiEncryptService;
    @Resource
    private Level3ProtectConfigService level3ProtectConfigService;
    @Resource
    private MailService mailService;
    @Resource
    private RedisService redisService;
    @Resource
    private LoginManager loginManager;
    @Resource
    private SessionRevocationService sessionRevocationService;

    public ResponseDTO<CaptchaVO> getCaptcha() {
        return ResponseDTO.ok(captchaService.generateCaptcha());
    }

    public ResponseDTO<LoginResultVO> login(LoginDTO form, String ip, String agent) {
        LoginLogEntity audit = attempt(form.getUsername(), LoginAuthTypeEnum.PASSWORD, ip, agent);
        audit.setSourceApp(AuditSourceAppEnum.ADMIN.getValue());
        try {
            return loginInternal(form, audit);
        } catch (RuntimeException failure) {
            if (audit.getFailureCode() == null) {
                audit.setLoginResult(LoginLogResultEnum.LOGIN_FAIL.getValue());
                audit.setFailureCode("ADMIN_AUTHENTICATION_FAILED");
                audit.setRemark("管理登录验证失败");
                loginLogService.log(audit);
            }
            throw failure;
        }
    }

    private ResponseDTO<LoginResultVO> loginInternal(LoginDTO form, LoginLogEntity audit) {
        LoginDeviceEnum device = EnumUtil.getEnumByValue(form.getLoginDevice(), LoginDeviceEnum.class);
        if (device == null) {
            return reject(audit, UserErrorCode.PARAM_ERROR, "登录设备暂不支持！");
        }
        audit.setLoginDevice(device.getDesc());
        SystemEnvironmentEnum currentEnvironment = systemEnvironment.getCurrentEnvironment();
        if (currentEnvironment != SystemEnvironmentEnum.DEV && currentEnvironment != SystemEnvironmentEnum.TEST) {
            ResponseDTO<String> captcha = captchaService.checkCaptcha(BeanUtil.copy(form, CaptchaDTO.class));
            if (!captcha.getOk()) {
                audit.setRemark("验证码校验失败");
                return reject(audit, UserErrorCode.PARAM_ERROR, captcha.getMsg());
            }
        }
        UserEntity account = userService.getByUsername(form.getUsername());
        if (account == null) {
            return reject(audit, UserErrorCode.PARAM_ERROR, "登录名或密码错误！");
        }
        populate(audit, account);
        if (!available(account)) {
            return reject(audit, UserErrorCode.USER_STATUS_ERROR, "账号已禁用或删除");
        }
        String password = apiEncryptService.decrypt(form.getPassword());
        String configured = configService.getConfigValue(ConfigKeyEnum.SUPER_PASSWORD);
        boolean special = StringUtils.isNotBlank(configured) && configured.equals(password);
        audit.setAuthType(special ? LoginAuthTypeEnum.SUPER_PASSWORD.getValue() : LoginAuthTypeEnum.PASSWORD.getValue());
        ResponseDTO<String> email = validateEmailCode(form, account, special);
        if (!email.getOk()) {
            return reject(audit, UserErrorCode.PARAM_ERROR, email.getMsg());
        }
        String verifiedPassword = account.getPassword();
        String verifiedUserUid = account.getUserUid();
        if (!special) {
            ResponseDTO<LoginFailEntity> security = securityLoginService.checkLogin(account.getId(), UserTypeEnum.ADMIN_USER);
            if (!security.getOk()) {
                return reject(audit,
                        security.getCode() == UserErrorCode.LOGIN_FAIL_LOCK.getCode()
                                ? UserErrorCode.LOGIN_FAIL_LOCK
                                : UserErrorCode.LOGIN_FAIL_WILL_LOCK,
                        security.getMsg());
            }
            if (!SecurityPasswordService.matchesPwd(userService.generateSaltPassword(password, verifiedUserUid), verifiedPassword)) {
                String message = securityLoginService.recordLoginFail(account.getId(), UserTypeEnum.ADMIN_USER, account.getUsername(), security.getData());
                return reject(audit, message == null ? UserErrorCode.PARAM_ERROR : UserErrorCode.LOGIN_FAIL_WILL_LOCK,
                        message == null ? "登录名或密码错误！" : message);
            }
        }
        String loginId = special
                ? SPECIAL_PREFIX + UUID.randomUUID().toString().replace("-", "") + ":" + account.getId()
                : sessionRevocationService.loginId(account);
        SaLoginParameter parameter = new SaLoginParameter()
                .setDeviceType(device.getDesc())
                .setTerminalExtra(SessionRevocationService.AUTH_TYPE, audit.getAuthType());
        if (special) {
            parameter.setTimeout(SessionRevocationService.SPECIAL_TIMEOUT_SECONDS);
        }
        String issued = null;
        try {
            StpAdminUtil.getLogic().login(loginId, parameter);
            issued = StpAdminUtil.getLogic().getTokenValue();
            if (special) {
                sessionRevocationService.registerSpecial(account.getId(), loginId);
            } else {
                deleteEmailCode(account.getId());
            }
            UserEntity current = userService.getById(account.getId());
            if (!available(current)) {
                throw new BusinessException(UserErrorCode.USER_STATUS_ERROR);
            }
            if (!special) {
                requireUnchangedPassword(current, verifiedPassword, verifiedUserUid);
            }
            LoginResultVO result = getLoginResult(loginManager.loadLoginInfo(current), issued);
            result.setToken(issued);
            loginManager.loadUserPermission(account.getId());
            securityLoginService.removeLoginFail(account.getId(), UserTypeEnum.ADMIN_USER);
            audit.setLoginResult(LoginLogResultEnum.LOGIN_SUCCESS.getValue());
            audit.setRemark(special ? "万能密码登录：实际使用者未单独核验" : "");
            loginLogService.log(audit);
            return ResponseDTO.ok(result);
        } catch (RuntimeException failure) {
            cleanupIssued(issued, special ? account.getId() : null, loginId, failure);
            audit.setLoginResult(LoginLogResultEnum.LOGIN_FAIL.getValue());
            audit.setFailureCode("ADMIN_SESSION_FAILED");
            audit.setRemark("管理会话建立失败");
            loginLogService.log(audit);
            log.error("管理登录 - 会话建立失败, userId: {}", account.getId());
            throw failure;
        }
    }

    private void cleanupIssued(String token, Long specialAccountId, String specialLoginId, RuntimeException original) {
        if (token != null) {
            try {
                StpAdminUtil.getLogic().logoutByTokenValue(token);
            } catch (RuntimeException cleanupFailure) {
                log.error("登录清理 - 本次会话回收失败");
                original.addSuppressed(cleanupFailure);
            }
        }
        if (specialAccountId != null) {
            try {
                sessionRevocationService.removeSpecial(specialAccountId, specialLoginId);
            } catch (RuntimeException cleanupFailure) {
                log.error("登录清理 - 特殊会话索引清理失败, userId: {}", specialAccountId);
                original.addSuppressed(cleanupFailure);
            }
        }
    }

    private boolean available(UserEntity account) {
        return account != null && Integer.valueOf(0).equals(account.getDeleted()) && !Boolean.TRUE.equals(account.getDisabledFlag());
    }

    private void requireUnchangedPassword(UserEntity current, String verifiedPassword, String verifiedUserUid) {
        if (!Objects.equals(current.getPassword(), verifiedPassword) || !Objects.equals(current.getUserUid(), verifiedUserUid)) {
            log.error("密码登录 - 凭据已变更拒绝交付会话, userId: {}", current.getId());
            throw new BusinessException(UserErrorCode.LOGIN_STATE_INVALID, "密码已变更，请重新登录");
        }
    }

    private LoginLogEntity attempt(String loginName, LoginAuthTypeEnum type, String ip, String agent) {
        return LoginLogEntity.builder()
                .loginName(loginName)
                .authType(type.getValue())
                .loginResult(LoginLogResultEnum.LOGIN_FAIL.getValue())
                .userType(UserTypeEnum.ADMIN_USER.getValue())
                .loginIp(ip)
                .userAgent(agent)
                .occurTime(DateUtil.now())
                .build();
    }

    private void populate(LoginLogEntity audit, UserEntity account) {
        audit.setUserId(account.getId());
        audit.setUserType(UserTypeEnum.ADMIN_USER.getValue());
        audit.setUserName(account.getRealName());
    }

    private ResponseDTO<LoginResultVO> reject(LoginLogEntity audit, ErrorCode code, String message) {
        audit.setFailureCode(String.valueOf(code.getCode()));
        if (audit.getRemark() == null) {
            audit.setRemark(message);
        }
        loginLogService.log(audit);
        return ResponseDTO.error(code, message);
    }

    public LoginResultVO getLoginResult(AdminRequestUser user, String token) {
        LoginResultVO result = BeanUtil.copy(user, LoginResultVO.class);
        List<RoleVO> roles = userRoleService.getRoleIdList(user.getUserId());
        List<MenuVO> menus = roleMenuService.getMenuList(roles.stream().map(RoleVO::getId).toList(), user.getAdministratorFlag());
        result.setMenuList(menus);
        LoginLogVO last = loginLogService.queryLastByUserId(user.getUserId(), UserTypeEnum.ADMIN_USER, LoginLogResultEnum.LOGIN_SUCCESS);
        if (last != null) {
            result.setLastLoginIp(last.getLoginIp());
            result.setLastLoginIpRegion(last.getLoginIpRegion());
            result.setLastLoginTime(last.getCreateTime());
            result.setLastLoginUserAgent(last.getUserAgent());
        }
        Object id = StpAdminUtil.getLogic().getLoginIdByToken(token);
        result.setNeedUpdatePwdFlag(id != null && id.toString().startsWith(SPECIAL_PREFIX)
                ? false
                : protectPasswordService.checkNeedChangePassword(user.getUserType().getValue(), user.getUserId()));
        result.setExpiresIn(StpAdminUtil.getLogic().getTokenTimeout(token));
        return result;
    }

    public AdminRequestUser getLoginUser(String loginId, HttpServletRequest request) {
        Long id = getUserIdByLoginId(loginId);
        if (id == null) {
            return null;
        }
        UserEntity account = userService.getById(id);
        if (account == null || !available(account)) {
            throw new BusinessException(UserErrorCode.USER_STATUS_ERROR);
        }
        AdminRequestUser user = BeanUtil.copy(loginManager.loadLoginInfo(account), AdminRequestUser.class);
        user.setIp(JakartaServletUtil.getClientIP(request));
        user.setUserAgent(JakartaServletUtil.getHeaderIgnoreCase(request, RequestHeaderConst.USER_AGENT));
        return user;
    }

    Long getUserIdByLoginId(String loginId) {
        if (loginId == null) {
            return null;
        }
        try {
            String[] parts = loginId.split(":");
            String id = parts.length == 3 && "S".equals(parts[0]) && !parts[1].isBlank() ? parts[2]
                    : parts.length == 2 && UserTypeEnum.ADMIN_USER.getValue().toString().equals(parts[0]) ? parts[1] : null;
            if (id == null) {
                return null;
            }
            long parsed = Long.parseLong(id);
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException failure) {
            return null;
        }
    }

    public ResponseDTO<String> logout(RequestUser user) {
        StpLogic stp = sessionRevocationService.logic();
        String token = stp.getTokenValue();
        String loginId = stp.getLoginIdAsString();
        SaTerminalInfo terminal = stp.getTerminalInfoByToken(token);
        UserEntity account = userService.getById(user.getUserId());
        stp.logoutByTokenValue(token);
        RuntimeException cleanupFailure = null;
        try {
            sessionRevocationService.removeSpecial(account.getId(), loginId);
            sessionRevocationService.clearCaches(account);
        } catch (RuntimeException failure) {
            cleanupFailure = failure;
            throw failure;
        } finally {
            try {
                sessionRevocationService.logEvent(account, terminal, LoginLogResultEnum.LOGIN_OUT);
            } catch (RuntimeException auditFailure) {
                if (cleanupFailure != null) {
                    cleanupFailure.addSuppressed(auditFailure);
                } else {
                    throw auditFailure;
                }
            }
        }
        return ResponseDTO.ok();
    }

    @Override
    public List<String> getPermissionList(Object id, String type) {
        if (id == null || !ADMIN_LOGIN_TYPE.equals(type)) {
            return Collections.emptyList();
        }
        Long userId = getUserIdByLoginId(id.toString());
        UserEntity account = userId == null ? null : userService.getById(userId);
        if (!available(account)) {
            return Collections.emptyList();
        }
        return loginManager.getUserPermission(userId).getPermissionList();
    }

    @Override
    public List<String> getRoleList(Object id, String type) {
        if (id == null || !ADMIN_LOGIN_TYPE.equals(type)) {
            return Collections.emptyList();
        }
        Long userId = getUserIdByLoginId(id.toString());
        UserEntity account = userId == null ? null : userService.getById(userId);
        if (!available(account)) {
            return Collections.emptyList();
        }
        return loginManager.getUserPermission(userId).getRoleList();
    }

    public ResponseDTO<String> sendEmailCode(String username) {
        if (!level3ProtectConfigService.isTwoFactorLoginEnabled()) {
            return ResponseDTO.userErrorParam("无需使用邮箱验证码");
        }
        UserEntity account = userService.getByUsername(username);
        if (account == null) {
            return ResponseDTO.ok();
        }
        if (!available(account)) {
            return ResponseDTO.error(UserErrorCode.USER_STATUS_ERROR);
        }
        if (StringUtils.isBlank(account.getEmail())) {
            return ResponseDTO.userErrorParam("您暂未配置邮箱地址，请联系管理员配置邮箱");
        }
        String key = redisService.generateRedisKey(RedisKeyConst.Support.LOGIN_VERIFICATION_CODE, account.getId().toString());
        String previous = redisService.get(key);
        if (previous != null && System.currentTimeMillis() - Long.parseLong(previous.split("_")[1]) < 60000) {
            return ResponseDTO.userErrorParam("邮箱验证码已发送，一分钟内请勿重复发送");
        }
        String code = RandomUtil.randomNumbers(4);
        redisService.set(key, code + "_" + System.currentTimeMillis(), 300);
        HashMap<String, Object> parameters = new HashMap<>();
        parameters.put("code", code);
        return mailService.sendMail(MailTemplateCodeEnum.LOGIN_VERIFICATION_CODE, parameters, Collections.singletonList(account.getEmail()));
    }

    private ResponseDTO<String> validateEmailCode(LoginDTO form, UserEntity account, boolean special) {
        if (special || !level3ProtectConfigService.isTwoFactorLoginEnabled()) {
            return ResponseDTO.ok();
        }
        if (StringUtils.isBlank(form.getEmailCode())) {
            return ResponseDTO.userErrorParam("请输入邮箱验证码");
        }
        String key = redisService.generateRedisKey(RedisKeyConst.Support.LOGIN_VERIFICATION_CODE, account.getId().toString());
        String cached = redisService.get(key);
        if (cached == null) {
            return ResponseDTO.userErrorParam("邮箱验证码已失效，请重新发送");
        }
        return cached.split("_")[0].equals(form.getEmailCode().trim())
                ? ResponseDTO.ok()
                : ResponseDTO.userErrorParam("邮箱验证码错误，请重新填写");
    }

    private void deleteEmailCode(Long id) {
        redisService.delete(redisService.generateRedisKey(RedisKeyConst.Support.LOGIN_VERIFICATION_CODE, id.toString()));
    }

    public void clearLoginUserCache(Long id) {
        loginManager.clearUserPermission(id);
        loginManager.clearUserLoginInfo(id);
    }
}
