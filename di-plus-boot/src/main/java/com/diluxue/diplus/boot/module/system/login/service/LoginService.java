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
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.SystemEnvironmentEnum;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.EnumUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.constant.LoginDeviceEnum;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import com.diluxue.diplus.base.module.support.apiencrypt.service.ApiEncryptService;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import com.diluxue.diplus.base.module.support.audit.web.AuditErrorMarker;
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
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;

/**
 * 管理端凭据验证、会话签发、代次隔离复核与登录审计服务。
 *
 * @author lzl
 * @since 2026/12/18
 */
@Slf4j
@Service
public class LoginService implements StpInterface {

    /** 万能密码特殊会话标识前缀。 */
    private static final String SPECIAL_PREFIX = "S:";

    /** 管理端 Sa-Token 鉴权体系标识。 */
    private static final String ADMIN_LOGIN_TYPE = "admin";

    /** 当前请求线程绑定的会话令牌与固定缓存代次，随请求结束或异常清理。 */
    private static final ThreadLocal<RequestSessionState> CURRENT_SESSION = new ThreadLocal<>();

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
            // 签发会话前固定本次登录归属的缓存代次，确保迟到的覆盖写入不会污染之后换代产生的新缓存
            String generation = redisService.getOrInitLoginGeneration(account.getId());
            // 签发普通或特殊登录会话并取得本次令牌值
            StpAdminUtil.getLogic().login(loginId, parameter);
            issued = StpAdminUtil.getLogic().getTokenValue();
            if (special) {
                // 登记万能密码特殊会话索引，便于后续强制下线时精确回收
                sessionRevocationService.registerSpecial(account.getId(), loginId);
            } else {
                // 普通登录成功后立即消费邮箱验证码
                deleteEmailCode(account.getId());
            }
            // 签发后重读数据库最新账号并复核状态与普通登录凭据未被并发修改
            UserEntity current = userService.getById(account.getId());
            if (!available(current)) {
                throw new BusinessException(UserErrorCode.USER_STATUS_ERROR);
            }
            if (!special) {
                requireUnchangedPassword(current, verifiedPassword, verifiedUserUid);
            }
            // 使用签发前固定的同一代次经 Spring 代理覆盖身份与权限两类缓存
            AdminRequestUser loginUser = loginManager.loadLoginInfo(current, generation);
            UserPermission permissions = loginManager.loadUserPermission(account.getId(), generation);
            // 复用同一份实时合并权限组装登录菜单与字段授权响应，不再重复查库
            LoginResultVO result = getLoginResult(loginUser, issued, permissions);
            // 与登录时实际加载权限的代次一致，后续签发复核拒绝并发变更
            result.setPermissionVersion(generation);
            result.setToken(issued);
            // 交付登录结果前复查本次令牌是否仍有效以及代次是否未跨代，异常或跨代时统一走 cleanupIssued 回收本次会话
            verifyIssuedBeforeDelivery(account.getId(), loginId, issued, generation);
            // 复核全部通过后再清除失败计数并记录成功登录审计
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
            log.error("管理登录 - 会话建立失败, userId: {}", account.getId(), failure);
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
        return account != null && (account.getUserUid() == null || !account.getUserUid().startsWith("open:"))
                && Integer.valueOf(0).equals(account.getDeleted()) && !Boolean.TRUE.equals(account.getDisabledFlag());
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

    /**
     * 交付登录结果前复核已签发令牌有效性与账号缓存代次一致性。
     *
     * 执行流程：步骤一 -> 校验令牌仍指向当前 loginId，失效时抛出 30007 ->
     * 步骤二 -> 重读当前生效缓存代次并与签发前固定代次比对，跨代时抛出 30038。
     *
     * @param userId     登录账号主键
     * @param loginId    本次登录对应的 Sa-Token loginId
     * @param token      本次签发的会话令牌
     * @param generation 签发前固定的缓存代次
     */
    private void verifyIssuedBeforeDelivery(Long userId, String loginId, String token, String generation) {
        // 核实本次签发令牌未被并发撤权或强制下线回收
        Object activeLoginId = StpAdminUtil.getLogic().getLoginIdByToken(token);
        if (activeLoginId == null || !loginId.equals(activeLoginId.toString())) {
            BusinessException exception = new BusinessException(UserErrorCode.LOGIN_STATE_INVALID, "登录会话已失效，请重新登录");
            log.error("管理登录 - 交付前令牌已失效, userId: {}", userId, exception);
            throw exception;
        }
        // 核实登录期间未发生缓存换代，防止交付撤权前的旧权限结果
        String latestGeneration = redisService.getOrInitLoginGeneration(userId);
        if (!generation.equals(latestGeneration)) {
            BusinessException exception = new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "账号授权状态已变更，请重新登录");
            log.error("管理登录 - 交付前缓存代次已变更, userId: {}", userId, exception);
            throw exception;
        }
    }

    /**
     * 基于当前请求上下文权限组装登录结果视图，供 {@code GET /admin/login} 复用当前请求权限。
     *
     * 执行流程：步骤一 -> 优先从当前请求上下文读取已固定的有效权限 ->
     * 步骤二 -> 若当前请求未绑定权限来源则按当前代次经代理读取同代权限缓存 ->
     * 步骤三 -> 委托三参重载组装完整登录结果返回。
     *
     * @param user  当前登录员工身份视图
     * @param token 当前会话令牌
     * @return 包含菜单列表与字段授权列表的登录结果视图
     */
    public LoginResultVO getLoginResult(AdminRequestUser user, String token) {
        // 优先采用本次鉴权已固定的代次，避免将旧数据标记为新版本
        RequestSessionState state = CURRENT_SESSION.get();
        // 无请求上下文的内部调用也要先固定代次再读取权限
        String generation = state == null ? redisService.getOrInitLoginGeneration(user.getUserId()) : state.generation();
        // 复用当前请求已经计算的权限，避免重复回源
        UserPermission permissions = RequestUtil.getUserPermission();
        if (permissions == null) {
            // 内部调用没有绑定权限来源时按同一代次查询
            permissions = loginManager.getUserPermission(user.getUserId(), generation);
        }
        // 返回与该权限快照对应的版本
        LoginResultVO result = getLoginResult(user, token, permissions);
        result.setPermissionVersion(generation);
        return result;
    }

    /**
     * 只读校验权限轮询的当前令牌，不更新最后活跃时间，也不查询员工表。
     *
     * 执行流程：步骤一 -> 通过 Sa-Token 校验令牌映射和空闲有效期 ->
     * 步骤二 -> 解析普通或特殊登录身份，无效则拒绝 -> 步骤三 -> 固定账号当前的 Redis 代次。
     */
    public void bindPermissionProbe() {
        // 只读取当前请求携带的管理端令牌
        StpLogic logic = StpAdminUtil.getLogic();
        // 读取原始令牌供只读校验，不触发 checkLogin 的自动续期
        String token = logic.getTokenValue();
        // getLoginIdByToken 会排除已过期、被注销、已冻结的会话
        Object loginId = StringUtils.isBlank(token) ? null : logic.getLoginIdByToken(token);
        // 复用管理端账号规则，不接受客户端传入的目标账号
        Long userId = loginId == null ? null : getUserIdByLoginId(loginId.toString());
        if (userId == null) {
            throw new BusinessException(UserErrorCode.LOGIN_STATE_INVALID);
        }
        // 仅绑定请求级版本，结束时由认证拦截器统一清理
        CURRENT_SESSION.set(new RequestSessionState(userId, loginId.toString(), token, redisService.getOrInitLoginGeneration(userId)));
    }

    /**
     * 返回只读轮询绑定的权限版本。
     *
     * 执行流程：步骤一 -> 读取当前会话快照，未认证时拒绝 -> 步骤二 -> 返回本次固定的版本。
     *
     * @return 当前账号的不透明版本号
     */
    public String currentPermissionVersion() {
        // 读取本次请求绑定的账号身份与版本
        RequestSessionState state = CURRENT_SESSION.get();
        if (state == null) {
            throw new BusinessException(UserErrorCode.LOGIN_STATE_INVALID);
        }
        // 不返回账号标识与认证令牌
        return state.generation();
    }

    /**
     * 基于指定有效权限快照组装登录结果视图（菜单、字段授权、上次登录记录、改密提示与有效期）。
     *
     * 执行流程：步骤一 -> 复制用户身份属性 ->
     * 步骤二 -> 通过 loginManager.buildLoginMenus 基于同一份权限构建登录菜单，不再二次查角色菜单 ->
     * 步骤三 -> 写入字段授权列表（无授权统一返回空列表 []） ->
     * 步骤四 -> 补齐上次登录信息、改密提示与令牌剩余有效期后返回。
     *
     * @param user        登录员工身份视图
     * @param token       当前会话令牌
     * @param permissions 已合并的有效权限快照
     * @return 组装完成的登录结果视图
     */
    public LoginResultVO getLoginResult(AdminRequestUser user, String token, UserPermission permissions) {
        // 复制用户基础身份信息作为登录结果载体
        LoginResultVO result = BeanUtil.copy(user, LoginResultVO.class);
        // 由同一份有效权限生成菜单列表并按需补齐导航目录
        List<MenuVO> menus = loginManager.buildLoginMenus(permissions);
        result.setMenuList(menus);
        // 复制字段查看与修改授权，无授权统一返回空列表 []
        List<UserPermission.FieldGrant> fieldPermissions = permissions == null || permissions.getFieldPermissions() == null
                ? new ArrayList<>()
                : new ArrayList<>(permissions.getFieldPermissions());
        result.setFieldPermissions(fieldPermissions);
        // 查询上次成功登录记录以展示安全提示
        LoginLogVO last = loginLogService.queryLastByUserId(user.getUserId(), UserTypeEnum.ADMIN_USER, LoginLogResultEnum.LOGIN_SUCCESS);
        if (last != null) {
            result.setLastLoginIp(last.getLoginIp());
            result.setLastLoginIpRegion(last.getLoginIpRegion());
            result.setLastLoginTime(last.getCreateTime());
            result.setLastLoginUserAgent(last.getUserAgent());
        }
        // 万能密码特殊会话不强制触发改密拦截
        Object id = StpAdminUtil.getLogic().getLoginIdByToken(token);
        result.setNeedUpdatePwdFlag(id != null && id.toString().startsWith(SPECIAL_PREFIX)
                ? false
                : protectPasswordService.checkNeedChangePassword(user.getUserType().getValue(), user.getUserId()));
        // 查询当前令牌剩余有效秒数
        result.setExpiresIn(StpAdminUtil.getLogic().getTokenTimeout(token));
        return result;
    }

    /**
     * 校验当前会话归属账号、固定本次请求缓存代次、读取真实账号与同代身份缓存并绑定延迟权限来源。
     *
     * 执行流程：步骤一 -> 解析 loginId 取得账号主键 ->
     * 步骤二 -> 先向 Redis 固定本次请求缓存代次（早于后续数据库与缓存读取） ->
     * 步骤三 -> 查询数据库真实账号核实存在且启用 ->
     * 步骤四 -> 按固定代次读取同代身份缓存并复制独立请求副本写入 IP 与 UA ->
     * 步骤五 -> 登记当前线程会话状态并向 RequestUtil 绑定同代延迟权限来源后返回。
     *
     * @param loginId 当前会话的 Sa-Token loginId
     * @param request 当前 HTTP 请求对象
     * @return 填充了请求 IP 与 UA 的管理端请求用户身份；无法解析账号主键时返回 {@code null}
     */
    public AdminRequestUser getLoginUser(String loginId, HttpServletRequest request) {
        Long id = getUserIdByLoginId(loginId);
        if (id == null) {
            return null;
        }
        // 读取当前请求实际使用的会话令牌用于后续复核
        String token = StpAdminUtil.getLogic().getTokenValue();
        // 先固定缓存代次，再读取数据库账号与同代缓存，杜绝使用早于代次的快照
        String generation = redisService.getOrInitLoginGeneration(id);
        // 核实数据库中账号真实存在、未删除且未禁用，防止缓存复活已失效账号
        UserEntity account = userService.getById(id);
        if (!available(account)) {
            throw new BusinessException(UserErrorCode.USER_STATUS_ERROR);
        }
        // 经 Spring 代理按固定代次读取或回填本代身份缓存
        AdminRequestUser cached = loginManager.getRequestAdminUser(id, generation);
        if (cached == null) {
            throw new BusinessException(UserErrorCode.USER_STATUS_ERROR);
        }
        // 复制独立副本承载当前请求的 IP 与 User-Agent，避免污染共享缓存实例
        AdminRequestUser user = BeanUtil.copy(cached, AdminRequestUser.class);
        user.setAdministratorFlag(Boolean.TRUE.equals(account.getAdministratorFlag()));
        user.setDisabledFlag(Boolean.TRUE.equals(account.getDisabledFlag()));
        user.setIp(JakartaServletUtil.getClientIP(request));
        user.setUserAgent(JakartaServletUtil.getHeaderIgnoreCase(request, RequestHeaderConst.USER_AGENT));
        // 记录当前线程会话令牌与固定代次供鉴权复核、锁后复核与输出前复核使用
        CURRENT_SESSION.set(new RequestSessionState(id, loginId, token, generation));
        // 绑定同代延迟权限来源，同一请求内按需加载一次并复用
        RequestUtil.setPermissionSource(() -> loginManager.getUserPermission(id, generation));
        return user;
    }

    /**
     * 在鉴权进入业务方法前复核本次会话：令牌失效立即抛出 30007；若令牌仍有效且仅缓存代次变化返回 false 提示拦截器按新代重算。
     *
     * 执行流程：步骤一 -> 读取当前线程会话状态，无状态时直接放行 ->
     * 步骤二 -> 验证本次令牌仍归属原 loginId，失效则标记认证错误并抛出 30007 ->
     * 步骤三 -> 读取最新缓存代次并与固定代次比对，一致返回 true，仅换代返回 false。
     *
     * @return {@code true} 表示令牌与代次均未变化可进入业务，{@code false} 表示仅发生换代需按新代重新核实
     */
    public boolean verifySessionBeforeBusiness() {
        RequestSessionState state = CURRENT_SESSION.get();
        if (state == null) {
            return true;
        }
        // 先核实令牌是否仍有效，令牌失效必须直接拒绝不得重算放行
        verifyTokenStillActive(state);
        // 再核实缓存代次是否发生变化
        String latestGeneration = redisService.getOrInitLoginGeneration(state.userId());
        return state.generation().equals(latestGeneration);
    }

    /**
     * 复核当前已进入业务处理的请求会话（用于锁后首次变更前、受控读取输出前及受控导出前）。
     *
     * 执行流程：步骤一 -> 读取当前线程会话状态，未绑定管理端会话时直接返回 ->
     * 步骤二 -> 复核本次令牌仍有效，失效时标记认证错误并抛出 30007 ->
     * 步骤三 -> 复核缓存代次未跨代，跨代时标记业务冲突并抛出 30038 以丢弃读结果或回滚未提交修改。
     */
    public void verifyCurrentSession() {
        RequestSessionState state = CURRENT_SESSION.get();
        if (state == null) {
            return;
        }
        // 令牌已被撤销或失效时立即返回 30007
        verifyTokenStillActive(state);
        // 已经开始业务或准备输出后发现跨代无法安全重算，按 30038 丢弃结果或回滚未提交修改
        String latestGeneration = redisService.getOrInitLoginGeneration(state.userId());
        if (!state.generation().equals(latestGeneration)) {
            AuditErrorMarker.markCurrent(AuditErrorMarker.BUSINESS_REJECTION, AuditErrorMarker.WARN);
            BusinessException exception = new BusinessException(
                    UserErrorCode.AUTHORIZATION_CONFLICT,
                    "当前账号授权已变更，请刷新后重试"
            );
            log.error("会话复核 - 请求跨越缓存代次, userId: {}", state.userId(), exception);
            throw exception;
        }
    }

    /**
     * 清理当前线程绑定的请求会话与代次状态，防止线程池复用造成跨请求泄漏。
     *
     * 执行流程：步骤一 -> 移除 CURRENT_SESSION 线程变量。
     */
    public void clearCurrentSession() {
        CURRENT_SESSION.remove();
    }

    /**
     * 校验指定会话状态记录的令牌是否仍然有效且归属同一 loginId。
     *
     * 执行流程：步骤一 -> 若令牌非空则向 Sa-Token 查询令牌当前归属 ->
     * 步骤二 -> 令牌失效或归属不匹配时标记认证错误并抛出 30007。
     *
     * @param state 当前请求会话状态
     */
    private void verifyTokenStillActive(RequestSessionState state) {
        if (StringUtils.isBlank(state.token())) {
            return;
        }
        Object activeLoginId = StpAdminUtil.getLogic().getLoginIdByToken(state.token());
        if (activeLoginId == null || !state.loginId().equals(activeLoginId.toString())) {
            AuditErrorMarker.markCurrent(AuditErrorMarker.AUTHENTICATION, AuditErrorMarker.WARN);
            BusinessException exception = new BusinessException(
                    UserErrorCode.LOGIN_STATE_INVALID,
                    "登录状态已失效，请重新登录"
            );
            log.error("会话复核 - 令牌已失效, userId: {}", state.userId(), exception);
            throw exception;
        }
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
        if (userId == null) {
            return Collections.emptyList();
        }
        // 仅当查询对象为当前请求认证账号时复用本次请求已固定的权限来源，避免跨账号串用
        UserPermission permission = resolvePermissionForSaToken(userId);
        if (permission == null || permission.getPermissionList() == null) {
            return Collections.emptyList();
        }
        return permission.getPermissionList();
    }

    @Override
    public List<String> getRoleList(Object id, String type) {
        if (id == null || !ADMIN_LOGIN_TYPE.equals(type)) {
            return Collections.emptyList();
        }
        Long userId = getUserIdByLoginId(id.toString());
        if (userId == null) {
            return Collections.emptyList();
        }
        // 仅当查询对象为当前请求认证账号时复用本次请求已固定的权限来源，其他账号单独按其最新代次读取
        UserPermission permission = resolvePermissionForSaToken(userId);
        if (permission == null || permission.getRoleList() == null) {
            return Collections.emptyList();
        }
        return permission.getRoleList();
    }

    /**
     * 为 Sa-Token 权限与角色查询解析目标账号有效权限：当前账号复用请求上下文，其他账号按其自身代次独立读取。
     *
     * 执行流程：步骤一 -> 判断目标 userId 是否与当前请求认证用户一致，一致且已绑定权限源时直接复用 RequestUtil.getUserPermission ->
     * 步骤二 -> 其他账号先核实数据库账号有效，再固定该目标账号当前代次并经代理读取同代权限缓存。
     *
     * @param userId 目标账号主键
     * @return 有效权限快照；非当前账号且账号不可用时返回 {@code null}
     */
    private UserPermission resolvePermissionForSaToken(Long userId) {
        RequestSessionState currentSession = CURRENT_SESSION.get();
        if (currentSession != null
                && userId.equals(currentSession.userId())
                && userId.equals(RequestUtil.getRequestUserId())) {
            // 当前请求账号直接复用已绑定到同一代次的请求级权限快照
            return RequestUtil.getUserPermission();
        }
        // 非当前请求账号先核实真实账号状态，再按该账号当前代次独立读取权限
        UserEntity account = userService.getById(userId);
        if (!available(account)) {
            return null;
        }
        String generation = redisService.getOrInitLoginGeneration(userId);
        return loginManager.getUserPermission(userId, generation);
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

    /**
     * 先原子换代再驱逐指定账号旧代身份与权限两类缓存键，使其他仍有效终端下次读取最新代次。
     *
     * 执行流程：步骤一 -> 账号标识为空时直接返回 ->
     * 步骤二 -> 原子置换账号缓存代次并取回旧代次 ->
     * 步骤三 -> 旧代次存在时分别驱逐旧代身份与权限缓存键，任一失败仍继续清理另一键并最终上抛异常。
     *
     * @param id 目标账号主键
     */
    public void clearLoginUserCache(Long id) {
        if (id == null) {
            return;
        }
        // 先换代后删旧键，确保在途旧请求晚写也无法污染新代
        String previousGeneration = redisService.rotateLoginGeneration(id);
        if (StringUtils.isBlank(previousGeneration)) {
            return;
        }
        RuntimeException failure = null;
        try {
            // 驱逐旧代登录身份缓存键
            loginManager.clearUserLoginInfo(id, previousGeneration);
        } catch (RuntimeException exception) {
            log.error("登录缓存 - 驱逐旧代身份缓存失败, userId: {}", id, exception);
            failure = exception;
        }
        try {
            // 即使身份缓存驱逐失败，仍继续驱逐旧代权限缓存键
            loginManager.clearUserPermission(id, previousGeneration);
        } catch (RuntimeException exception) {
            log.error("登录缓存 - 驱逐旧代权限缓存失败, userId: {}", id, exception);
            if (failure == null) {
                failure = exception;
            } else {
                failure.addSuppressed(exception);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    /**
     * 单次已认证管理端请求绑定的会话令牌与固定缓存代次快照。
     *
     * @param userId     当前认证员工主键
     * @param loginId    当前会话对应的 Sa-Token loginId
     * @param token      当前请求实际携带的会话令牌
     * @param generation 鉴权开始时固定的缓存代次
     */
    private record RequestSessionState(Long userId, String loginId, String token, String generation) {
    }
}
