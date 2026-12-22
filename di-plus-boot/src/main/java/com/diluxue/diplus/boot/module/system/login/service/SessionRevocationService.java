package com.diluxue.diplus.boot.module.system.login.service;

import cn.dev33.satoken.session.SaTerminalInfo;
import cn.dev33.satoken.stp.StpLogic;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.constant.RedisKeyConst;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.base.module.support.loginlog.LoginAuthTypeEnum;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogResultEnum;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogService;
import com.diluxue.diplus.base.module.support.loginlog.domain.LoginLogEntity;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 会话撤销、事务提交后汇总授权刷新与下线、按代次清缓存与特殊登录索引管理服务。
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

    /** 事务同步资源绑定键，确保同一事务内多次登记受影响账号只汇总去重并注册一次提交后回调。 */
    private static final Object TX_PENDING_REVOCATION_KEY = new Object();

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

    /**
     * 先原子置换账号缓存代次，再分别驱逐旧代登录身份与有效权限两类缓存键。
     *
     * 执行流程：步骤一 -> 账号或主键为空时直接返回 ->
     * 步骤二 -> 调用 redisService.rotateLoginGeneration 原子换代并取回旧代次 ->
     * 步骤三 -> 旧代次存在时分别尝试驱逐身份与权限两键，任一键失败仍继续驱逐另一键，最后合并抛出失败异常。
     *
     * @param account 目标员工账号实体
     */
    public void clearCaches(UserEntity account) {
        // 单独清理缓存时保持原有异常处理方式
        clearCaches(account, false);
    }

    /**
     * 更新权限版本，仅在授权变更无法切换版本时尝试注销旧会话。
     *
     * 执行流程：步骤一 -> 校验账号并原子换代，失败时按需尝试注销并保留原异常 ->
     * 步骤二 -> 独立驱逐两类旧缓存，版本已切换时清理失败不影响新版本，也无需注销。
     *
     * @param account 目标账号
     * @param logoutOnRotationFailure 是否在换代失败时尝试注销
     */
    private void clearCaches(UserEntity account, boolean logoutOnRotationFailure) {
        if (account == null || account.getId() == null) {
            return;
        }
        Long userId = account.getId();
        // 先换代再删旧键，阻断在途旧请求回填污染新代缓存
        String previousGeneration;
        try {
            previousGeneration = redisService.rotateLoginGeneration(userId);
        } catch (RuntimeException rotationFailure) {
            if (logoutOnRotationFailure) {
                // 授权写入已提交，旧版本可能仍可读。尽力终止旧会话，并始终通知管理员重试清理。
                try {
                    revokeAccount(account);
                } catch (RuntimeException logoutFailure) {
                    rotationFailure.addSuppressed(logoutFailure);
                }
            }
            throw rotationFailure;
        }
        if (StringUtils.isBlank(previousGeneration)) {
            return;
        }
        RuntimeException failure = null;
        try {
            // 驱逐旧代身份缓存键
            loginManager.clearUserLoginInfo(userId, previousGeneration);
        } catch (RuntimeException exception) {
            log.error("账号会话 - 驱逐旧代身份缓存失败, userId: {}", userId, exception);
            failure = exception;
        }
        try {
            // 无论身份缓存是否成功驱逐，均继续驱逐旧代权限缓存键
            loginManager.clearUserPermission(userId, previousGeneration);
        } catch (RuntimeException exception) {
            log.error("账号会话 - 驱逐旧代权限缓存失败, userId: {}", userId, exception);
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
     * 授权增减仅刷新身份与权限，保留普通和特殊终端的有效登录。
     *
     * 执行流程：步骤一 -> 指定只换代模式 -> 步骤二 -> 合入当前事务提交后处理清单。
     *
     * @param accounts 授权发生变化的账号
     */
    public void refreshPermissionsAfterCommit(Collection<UserEntity> accounts) {
        // 授权变化无需重签令牌，后续请求会重新绑定 Redis 中的最新代次
        scheduleAfterCommit(accounts, false);
    }

    /**
     * 禁用、删除、修改密码等安全操作必须注销全部会话。
     *
     * 执行流程：步骤一 -> 指定强制下线模式 -> 步骤二 -> 合入当前事务提交后处理清单。
     *
     * @param accounts 必须注销的账号
     */
    public void revokeSessionsAfterCommit(Collection<UserEntity> accounts) {
        // 同一账号同时调整角色并禁用时，强制注销优先
        scheduleAfterCommit(accounts, true);
    }

    /**
     * 按事务汇总变更，同一账号只换代一次。
     *
     * 执行流程：步骤一 -> 去重并剔除无效账号，无目标时返回 ->
     * 步骤二 -> 无事务时立即执行，否则合并目标与强制注销名单并仅注册一次回调 ->
     * 步骤三 -> 提交后换代并按名单注销，回滚只更新审计，最后解绑资源。
     *
     * @param accounts 受影响账号
     * @param forceLogout 是否强制注销本次传入的账号
     */
    private void scheduleAfterCommit(Collection<UserEntity> accounts, boolean forceLogout) {
        // 按账号合并同一批次内的重复变更
        List<UserEntity> validAccounts = deduplicateAccounts(accounts);
        if (validAccounts.isEmpty()) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            // 无事务时立即处理，只有安全操作才要求注销终端
            processTargets(validAccounts, currentAuditState(), true, forceLogout ? accountIds(validAccounts) : Set.of());
            return;
        }
        // 在当前事务内复用同一个汇总容器，避免同一事务多项改动重复注册多个回调
        PendingTransactionRevocation pending = (PendingTransactionRevocation)
                TransactionSynchronizationManager.getResource(TX_PENDING_REVOCATION_KEY);
        if (pending == null) {
            pending = new PendingTransactionRevocation(currentAuditState());
            TransactionSynchronizationManager.bindResource(TX_PENDING_REVOCATION_KEY, pending);
            PendingTransactionRevocation registered = pending;
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    // 事务已提交生效，仅对安全操作指定的账号下线，所有受影响账号统一换代
                    processTargets(new ArrayList<>(registered.accounts.values()), registered.auditState, true, registered.forceLogoutIds);
                }

                @Override
                public void afterCompletion(int status) {
                    // 无论提交或回滚均释放当前事务资源绑定，防止线程复用残留
                    TransactionSynchronizationManager.unbindResourceIfPossible(TX_PENDING_REVOCATION_KEY);
                    if (status != STATUS_COMMITTED && registered.auditState != null) {
                        // 事务回滚或未提交时标记授权变更回滚，绝不执行注销
                        registered.auditState.finishGrantChanges(false, List.of());
                    }
                }
            });
        }
        for (UserEntity account : validAccounts) {
            // 只追加强制注销标记，后续授权变更不得覆盖该标记
            pending.accounts.putIfAbsent(account.getId(), account);
            if (forceLogout) {
                pending.forceLogoutIds.add(account.getId());
            }
        }
    }

    /**
     * 立即对指定账号列表执行全端注销与缓存换代清理（供单独强制下线与既有调用方使用）。
     *
     * 执行流程：步骤一 -> 委托 processTargets 逐账号注销并换代清缓存，存在失败时抛出 30039 附带去重失败账号清单。
     *
     * @param targets 目标账号列表
     */
    public void revokeAll(List<UserEntity> targets) {
        // 管理员主动下线及失败重试必须覆盖全部目标
        List<UserEntity> accounts = deduplicateAccounts(targets);
        processTargets(accounts, currentAuditState(), false, accountIds(accounts));
    }

    /**
     * 提取已去重的强制下线目标。
     *
     * 执行流程：步骤一 -> 遍历已验证的账号集合 -> 步骤二 -> 返回强制下线主键集合。
     *
     * @param accounts 有效账号
     * @return 必须下线的账号 ID
     */
    private Set<Long> accountIds(List<UserEntity> accounts) {
        // 保留请求中的账号顺序
        Set<Long> ids = new LinkedHashSet<>();
        for (UserEntity account : accounts) {
            // 账号已在登记时按主键去重
            ids.add(account.getId());
        }
        return ids;
    }

    /**
     * 逐账号按需下线并执行缓存换代清理，汇总全部清理失败的去重账号标识并在存在失败时抛出 30039。
     *
     * 执行流程：步骤一 -> 空集合直接标记已提交（若来自提交后回调）并返回 ->
     * 步骤二 -> 仅对强制下线名单注销全部普通和特殊终端、换代并驱逐旧代两类缓存（单步失败不中断后续步骤与其余账号） ->
     * 步骤三 -> 汇总去重失败账号；存在失败时同步审计已提交及失败清单并抛出 30039（携带 CleanupFailureData），全部成功时标记已提交。
     *
     * @param targets         已去重的目标账号列表
     * @param auditState      关联请求审计状态，可为空
     * @param forceLogoutIds 强制下线名单，单纯授权变更不在此列
     * @param fromAfterCommit 是否来自事务提交后的授权变更回调
     */
    private void processTargets(List<UserEntity> targets, AuditRequestState auditState, boolean fromAfterCommit,
                                Set<Long> forceLogoutIds) {
        if (targets == null || targets.isEmpty()) {
            if (fromAfterCommit && auditState != null) {
                auditState.finishGrantChanges(true, List.of());
            }
            return;
        }
        // 按原处理顺序去重收集未完成下线或缓存清理的账号主键
        Set<Long> failedUserIds = new LinkedHashSet<>();
        Throwable firstCause = null;
        for (UserEntity target : targets) {
            if (target == null || target.getId() == null) {
                continue;
            }
            boolean accountFailed = false;
            try {
                // 仅安全操作注销全部普通和特殊终端，普通授权变更不触碰令牌
                if (forceLogoutIds.contains(target.getId()) && !revokeAccount(target)) {
                    accountFailed = true;
                }
            } catch (RuntimeException exception) {
                log.error("账号会话 - 撤销失败, userId: {}", target.getId(), exception);
                accountFailed = true;
                if (firstCause == null) {
                    firstCause = exception;
                }
            }
            try {
                // 无论上面是否部分终端失败或已离线，均继续执行换代并驱逐旧代两类缓存
                clearCaches(target, !forceLogoutIds.contains(target.getId()));
            } catch (RuntimeException exception) {
                log.error("账号会话 - 缓存清理失败, userId: {}", target.getId(), exception);
                accountFailed = true;
                if (firstCause == null) {
                    firstCause = exception;
                }
            }
            if (accountFailed) {
                failedUserIds.add(target.getId());
            }
        }
        if (!failedUserIds.isEmpty()) {
            List<Long> failedList = List.copyOf(failedUserIds);
            if (auditState != null) {
                // 原写入已提交生效，标记 committed=true 并登记全部清理失败账号
                auditState.finishGrantChanges(true, failedList);
            }
            BusinessException exception = new BusinessException(
                    UserErrorCode.SESSION_CLEANUP_INCOMPLETE,
                    "账号状态或授权已保存，但部分账号下线或缓存清理未完成，请重试清理",
                    new CleanupFailureData(failedList)
            );
            if (firstCause != null) {
                exception.initCause(firstCause);
            }
            log.error("账号会话 - 部分账号下线或缓存清理失败, failedCount: {}", failedList.size(), exception);
            throw exception;
        }
        if (fromAfterCommit && auditState != null) {
            // 已完成全部受影响账号的换代与必要的注销，将授权变更审计落定为已提交
            auditState.finishGrantChanges(true, List.of());
        }
    }

    /**
     * 尝试注销单个账号的全部普通终端与特殊登录终端；单端失败时继续处理其余终端并保留未注销成功的特殊索引。
     *
     * 执行流程：步骤一 -> 读取并逐端注销普通会话，单端异常记录日志并标记失败但继续其余普通终端 ->
     * 步骤二 -> 读取特殊会话索引，逐条注销未过期特殊会话并在注销成功或已过期时删除索引，注销失败时保留索引供重试 ->
     * 步骤三 -> 返回该账号全部终端是否均已成功处理。
     *
     * @param account 目标账号实体
     * @return {@code true} 表示全部普通与特殊终端均处理成功，{@code false} 表示存在任意一步失败
     */
    private boolean revokeAccount(UserEntity account) {
        StpLogic stp = logic();
        boolean allSucceeded = true;

        // 1. 尝试注销全部普通终端，单端失败不影响其余普通终端和后续特殊终端处理
        try {
            List<SaTerminalInfo> terminals = stp.getTerminalListByLoginId(loginId(account));
            if (terminals != null) {
                for (SaTerminalInfo terminal : terminals) {
                    if (terminal == null) {
                        continue;
                    }
                    try {
                        stp.logoutByTokenValue(terminal.getTokenValue());
                        logEvent(account, terminal, LoginLogResultEnum.FORCE_OUT, AuditSourceAppEnum.ADMIN);
                    } catch (RuntimeException exception) {
                        log.error("账号会话 - 普通终端注销失败, userId: {}", account.getId(), exception);
                        allSucceeded = false;
                    }
                }
            }
        } catch (RuntimeException exception) {
            log.error("账号会话 - 读取普通终端列表失败, userId: {}", account.getId(), exception);
            allSucceeded = false;
        }

        // 2. 尝试注销全部特殊登录终端，仅在注销成功或已过期时删除对应索引
        try {
            String key = redisService.generateRedisKey(RedisKeyConst.SPECIAL_SESSIONS, account.getId().toString());
            Map<String, Object> entries = redisService.hashEntries(key);
            if (entries != null) {
                long nowSeconds = System.currentTimeMillis() / 1000;
                for (Map.Entry<String, Object> entry : entries.entrySet()) {
                    String specialLoginId = entry.getKey();
                    try {
                        long expireAt = Long.parseLong(entry.getValue().toString());
                        if (expireAt > nowSeconds) {
                            List<SaTerminalInfo> specialTerminals = stp.getTerminalListByLoginId(specialLoginId);
                            stp.logout(specialLoginId);
                            if (specialTerminals != null) {
                                for (SaTerminalInfo terminal : specialTerminals) {
                                    logEvent(account, terminal, LoginLogResultEnum.FORCE_OUT, AuditSourceAppEnum.ADMIN);
                                }
                            }
                        }
                        // 只有特殊会话注销成功或已自然过期时才删除索引，失败时保留索引供管理员重试
                        redisService.hashDelete(key, specialLoginId);
                    } catch (RuntimeException exception) {
                        log.error("账号会话 - 特殊终端注销或索引清理失败, userId: {}", account.getId(), exception);
                        allSucceeded = false;
                    }
                }
            }
        } catch (RuntimeException exception) {
            log.error("账号会话 - 读取特殊会话索引失败, userId: {}", account.getId(), exception);
            allSucceeded = false;
        }

        return allSucceeded;
    }

    /**
     * 按账号主键去重并过滤无效元素，保持首次出现顺序。
     *
     * 执行流程：步骤一 -> 空集合直接返回空列表 ->
     * 步骤二 -> 使用 LinkedHashMap 按 userId 去重并转列表返回。
     *
     * @param accounts 原始账号集合
     * @return 去重后的有效账号列表
     */
    private List<UserEntity> deduplicateAccounts(Collection<UserEntity> accounts) {
        if (accounts == null || accounts.isEmpty()) {
            return List.of();
        }
        Map<Long, UserEntity> byId = new LinkedHashMap<>();
        for (UserEntity account : accounts) {
            if (account != null && account.getId() != null) {
                byId.putIfAbsent(account.getId(), account);
            }
        }
        return new ArrayList<>(byId.values());
    }

    /**
     * 读取当前 HTTP 请求关联的审计状态对象，非 HTTP 场景返回 {@code null}。
     *
     * 执行流程：步骤一 -> 读取 RequestContextHolder -> 步骤二 -> 提取 AuditRequestState 属性返回。
     *
     * @return 当前请求审计状态，不存在时返回 {@code null}
     */
    private AuditRequestState currentAuditState() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            Object state = attrs.getRequest().getAttribute(AuditRequestState.ATTRIBUTE);
            if (state instanceof AuditRequestState auditState) {
                return auditState;
            }
        }
        return null;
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

    /**
     * 30039 会话清理未完成业务异常的强类型附加数据，确保 {@code failedUserIds} 始终按字符串数组序列化。
     *
     * @param failedUserIds 下线或缓存清理失败的去重账号主键列表
     * @author lzl
     * @since 2026/12/21
     */
    public record CleanupFailureData(@SerializeElementsAsString List<Long> failedUserIds) {
        /**
         * 冻结失败账号列表为不可变副本。
         *
         * 执行流程：步骤一 -> 复制列表防止外部修改。
         */
        public CleanupFailureData {
            failedUserIds = List.copyOf(failedUserIds);
        }
    }

    /**
     * 单次数据库事务内累积待提交后刷新或注销账号的暂存容器。
     *
     * @author lzl
     * @since 2026/12/21
     */
    private static final class PendingTransactionRevocation {

        /** 当前事务内汇总去重的受影响账号映射（按主键保序）。 */
        private final Map<Long, UserEntity> accounts = new LinkedHashMap<>();

        /** 同事务内必须注销的账号，优先级高于普通授权变更。 */
        private final Set<Long> forceLogoutIds = new LinkedHashSet<>();

        /** 事务发起时捕获的 HTTP 请求审计状态，用于提交或回滚后更新授权处理结果。 */
        private final AuditRequestState auditState;

        /**
         * 构造事务内待注销汇总容器。
         *
         * 执行流程：步骤一 -> 绑定可选的请求审计状态。
         *
         * @param auditState 当前请求审计状态，可为空
         */
        private PendingTransactionRevocation(AuditRequestState auditState) {
            this.auditState = auditState;
        }
    }
}
