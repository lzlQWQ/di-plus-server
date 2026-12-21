package com.diluxue.diplus.boot.module.system.login.service;

import cn.dev33.satoken.session.SaTerminalInfo;
import cn.dev33.satoken.stp.StpLogic;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import com.diluxue.diplus.base.module.support.loginlog.LoginAuthTypeEnum;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogResultEnum;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogService;
import com.diluxue.diplus.base.module.support.loginlog.domain.LoginLogEntity;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 会话撤销与特殊登录索引管理服务。
 *
 * @author lzl
 * @since 2026/12/18
 */
@Slf4j
@Service
public class SessionRevocationService {

    /** 万能密码会话有效期，单位秒。 */
    public static final long SPECIAL_TIMEOUT_SECONDS = 1800;

    /** 会话中保存的真实认证方式字段。 */
    public static final String AUTH_TYPE = "authType";

    @Resource
    private RedisService redisService;

    @Resource
    @Lazy
    private LoginManager loginManager;

    @Resource
    private LoginLogService loginLogService;

    public StpLogic logic() {
        return StpAdminUtil.getLogic();
    }

    public String loginId(UserEntity account) {
        return UserTypeEnum.ADMIN_USER.getValue() + ":" + account.getId();
    }

    public void registerSpecial(Long id, String loginId) {
        String key = redisService.generateRedisKey(RedisKeyConst.SPECIAL_SESSIONS, id.toString());
        redisService.mset(key, loginId, System.currentTimeMillis() / 1000 + SPECIAL_TIMEOUT_SECONDS);
        if (!redisService.expire(key, SPECIAL_TIMEOUT_SECONDS)) {
            throw new BusinessException("特殊会话索引写入失败");
        }
    }

    public void removeSpecial(Long id, String loginId) {
        if (loginId != null && loginId.startsWith("S:")) {
            redisService.hashDelete(redisService.generateRedisKey(RedisKeyConst.SPECIAL_SESSIONS, id.toString()), loginId);
        }
    }

    public void clearCaches(UserEntity account) {
        if (account == null || account.getId() == null) {
            return;
        }
        loginManager.clearUserLoginInfo(account.getId());
        loginManager.clearUserPermission(account.getId());
    }

    public void revokeAll(List<UserEntity> targets) {
        revokeTargets(targets);
    }

    public void revokeAuthorization(List<UserEntity> targets) {
        log.info("#角色授权 - #刷新员工授权, #size: {}", targets.size());
        revokeTargets(targets);
    }

    private void revokeTargets(List<UserEntity> targets) {
        if (targets == null || targets.isEmpty()) {
            return;
        }
        RuntimeException failure = null;
        for (UserEntity target : targets) {
            if (target == null) {
                continue;
            }
            try {
                revokeAccount(target);
            } catch (RuntimeException exception) {
                log.error("账号会话 - 撤销失败, userId: {}", target.getId(), exception);
                if (failure == null) {
                    failure = exception;
                }
            }
            try {
                clearCaches(target);
            } catch (RuntimeException exception) {
                log.error("账号会话 - 缓存清理失败, userId: {}", target.getId(), exception);
                if (failure == null) {
                    failure = exception;
                }
            }
        }
        if (failure != null) {
            throw new BusinessException("账号状态已保存，会话撤销失败，请重试撤销", failure);
        }
    }

    private void revokeAccount(UserEntity account) {
        StpLogic stp = logic();
        List<SaTerminalInfo> terminals = stp.getTerminalListByLoginId(loginId(account));
        for (SaTerminalInfo terminal : terminals) {
            stp.logoutByTokenValue(terminal.getTokenValue());
            logEvent(account, terminal, LoginLogResultEnum.FORCE_OUT, AuditSourceAppEnum.ADMIN);
        }
        String key = redisService.generateRedisKey(RedisKeyConst.SPECIAL_SESSIONS, account.getId().toString());
        for (Map.Entry<String, Object> entry : redisService.hashEntries(key).entrySet()) {
            if (Long.parseLong(entry.getValue().toString()) > System.currentTimeMillis() / 1000) {
                List<SaTerminalInfo> special = stp.getTerminalListByLoginId(entry.getKey());
                stp.logout(entry.getKey());
                for (SaTerminalInfo terminal : special) {
                    logEvent(account, terminal, LoginLogResultEnum.FORCE_OUT, AuditSourceAppEnum.ADMIN);
                }
            }
            redisService.hashDelete(key, entry.getKey());
        }
    }

    public void logEvent(UserEntity account, SaTerminalInfo terminal, LoginLogResultEnum result) {
        logEvent(account, terminal, result, AuditSourceAppEnum.ADMIN);
    }

    public void logEvent(UserEntity account, SaTerminalInfo terminal, LoginLogResultEnum result, AuditSourceAppEnum sourceApp) {
        Object authType = terminal == null ? null : terminal.getExtra(AUTH_TYPE);
        RequestUser operator = RequestUtil.getRequestUser();
        LoginLogEntity event = LoginLogEntity.builder()
                .userId(account.getId())
                .userType(UserTypeEnum.ADMIN_USER.getValue())
                .userName(account.getRealName())
                .loginName(account.getUsername() == null ? account.getPhone() : account.getUsername())
                .sourceApp(sourceApp == null ? AuditSourceAppEnum.ADMIN.getValue() : sourceApp.getValue())
                .loginResult(result.getValue())
                .authType(authType == null ? LoginAuthTypeEnum.OTHER.getValue() : Integer.valueOf(authType.toString()))
                .loginIp(operator == null ? null : operator.getIp())
                .userAgent(operator == null ? null : operator.getUserAgent())
                .occurTime(DateUtil.now())
                .remark("操作者=" + (operator == null ? "系统" : operator.getUserId()))
                .build();
        loginLogService.log(event);
    }
}
