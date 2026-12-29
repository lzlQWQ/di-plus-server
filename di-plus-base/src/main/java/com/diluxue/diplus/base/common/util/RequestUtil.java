package com.diluxue.diplus.base.common.util;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 请求上下文工具类，统一管理当前请求线程的身份、接口入口、延迟权限来源、会话复核回调及输入提交记录。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Slf4j
public class RequestUtil {
    private static final ThreadLocal<Long> OPEN_ACCOUNT = new ThreadLocal<>();
    /** 开放平台当前应用的目标操作复核回调，随请求清除。 */
    private static final ThreadLocal<Consumer<String>> OPEN_ROUTE_VERIFIER = new ThreadLocal<>();
    /** 带来源版本的同步写入不能将部分字段落库误作完整同步。 */
    private static final ThreadLocal<Boolean> OPEN_SYNC = new ThreadLocal<>();

    public static void setOpenAccount(Long account) { OPEN_ACCOUNT.set(account); }
    public static Long getOpenAccount() { return OPEN_ACCOUNT.get(); }

    /** 网关校验来源或外部已办写入路由后开启严格字段校验，客户端不能直接设置。 */
    public static void markOpenSync() {
        if (getOpenAccount() == null) throw new BusinessException(UserErrorCode.NO_PERMISSION);
        OPEN_SYNC.set(true);
    }

    /** 仅本次同步请求拒绝不允许写入的受控字段。 */
    public static boolean isOpenSync() {
        return Boolean.TRUE.equals(OPEN_SYNC.get());
    }

    /**
     * 执行流程：由网关在应用鉴权后绑定本次请求的目标操作复核逻辑。
     * @param verifier 按开放目录键复核应用授权，空值清理回调
     */
    public static void setOpenRouteVerifier(Consumer<String> verifier) {
        if (verifier == null) OPEN_ROUTE_VERIFIER.remove();
        else OPEN_ROUTE_VERIFIER.set(verifier);
    }

    /**
     * 执行流程：管理端保留正常业务鉴权，开放请求先复核会话，再检查下游操作授权。
     * @param key 目标操作完整目录键，包含方法和 /openapi/ 路径模板
     */
    public static void requireOpenRoute(String key) {
        if (getOpenAccount() == null && getInterfaceEntry() != ApiEntryEnum.OPEN_API) return;
        // 丢失应用身份或未经过网关时禁止继续执行。
        var verifier = OPEN_ROUTE_VERIFIER.get();
        if (getOpenAccount() == null || verifier == null || key == null || key.isBlank()) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        verifyCurrentSession();
        verifier.accept(key);
    }


    /** 当前请求已认证的用户身份。 */
    private static final ThreadLocal<RequestUser> REQUEST_THREAD_LOCAL = new ThreadLocal<>();

    /** 当前请求的接口入口。 */
    private static final ThreadLocal<ApiEntryEnum> INTERFACE_ENTRY = new ThreadLocal<>();

    /** 当前请求有效权限的延迟加载来源，同一请求内仅在首次取值时调用。 */
    private static final ThreadLocal<Supplier<UserPermission>> PERMISSION_SOURCE = new ThreadLocal<>();

    /** 当前请求首次从权限来源读取后缓存的有效权限结果。 */
    private static final ThreadLocal<UserPermission> USER_PERMISSION = new ThreadLocal<>();

    /** 标记当前请求是否已成功完成一次权限来源加载，避免空结果反复触发查询。 */
    private static final ThreadLocal<Boolean> PERMISSION_LOADED = new ThreadLocal<>();

    /** 当前请求受控输出或导出前需要执行的会话复核回调。 */
    private static final ThreadLocal<Runnable> SESSION_VERIFIER = new ThreadLocal<>();

    /** 请求体绑定前暂存的合法已提交属性名集合，待反序列化完成后与目标对象实例关联。 */
    private static final ThreadLocal<Set<String>> PENDING_SUBMITTED_PROPERTIES = new ThreadLocal<>();

    /** 当前请求中各已反序列化输入对象对应的合法已提交属性名映射，按对象引用身份索引。 */
    private static final ThreadLocal<Map<Object, Set<String>>> SUBMITTED_PROPERTIES = new ThreadLocal<>();

    public static void setInterfaceEntry(ApiEntryEnum entry) {
        if (entry == null) {
            INTERFACE_ENTRY.remove();
            return;
        }
        INTERFACE_ENTRY.set(entry);
    }

    public static ApiEntryEnum getInterfaceEntry() {
        return INTERFACE_ENTRY.get();
    }

    public static void setRequestUser(RequestUser requestUser) {
        if (requestUser == null) {
            OPEN_ACCOUNT.remove();
            OPEN_ROUTE_VERIFIER.remove();
            OPEN_SYNC.remove();
            REQUEST_THREAD_LOCAL.remove();
            return;
        }
        REQUEST_THREAD_LOCAL.set(requestUser);
    }

    public static RequestUser getRequestUser() {
        return REQUEST_THREAD_LOCAL.get();
    }

    public static Long getRequestUserId() {
        RequestUser requestUser = getRequestUser();
        return null == requestUser ? null : requestUser.getUserId();
    }

    /**
     * 绑定当前请求的有效权限延迟来源，并重置本请求内已缓存的旧权限结果。
     *
     * <p>执行流程：步骤一 -> 清除本请求旧的权限结果与已加载标记 ->
     * 步骤二 -> 来源为空时移除来源引用，否则保存新的权限来源。</p>
     *
     * @param source 获取当前请求有效权限的延迟来源，可为空
     */
    public static void setPermissionSource(Supplier<UserPermission> source) {
        // 切换权限来源（如鉴权换代复核）时必须清除旧缓存结果，防止继续复用过期权限。
        USER_PERMISSION.remove();
        PERMISSION_LOADED.remove();
        if (source == null) {
            // 来源为空时清理线程绑定，避免残留上一次调用的权限回调。
            PERMISSION_SOURCE.remove();
            return;
        }
        // 保存延迟权限来源，等待首次权限检查时按需加载。
        PERMISSION_SOURCE.set(source);
    }

    /**
     * 获取当前请求的有效权限，首次通过权限来源读取后在本次请求内复用。
     *
     * <p>执行流程：步骤一 -> 若本次请求已成功加载过权限则直接返回缓存值 ->
     * 步骤二 -> 读取已绑定的权限来源，未绑定时返回 null ->
     * 步骤三 -> 调用来源获取权限（异常原样上抛不缓存）并缓存结果后返回。</p>
     *
     * @return 当前请求有效权限；未绑定权限来源或来源返回空时为 {@code null}
     */
    public static UserPermission getUserPermission() {
        // 命中本请求内已加载标记时直接复用缓存，避免同一响应多字段重复读取缓存或数据库。
        if (Boolean.TRUE.equals(PERMISSION_LOADED.get())) {
            return USER_PERMISSION.get();
        }
        // 读取当前请求绑定的权限来源，未绑定时不置已加载标记以便后续拦截器补充绑定。
        Supplier<UserPermission> source = PERMISSION_SOURCE.get();
        if (source == null) {
            return null;
        }
        // 触发延迟权限读取；若来源抛异常则不缓存且原样传播，防止异常时误放行。
        UserPermission permission = source.get();
        // 保存本次读取结果并标记已加载，供同请求后续字段权限判断复用。
        USER_PERMISSION.set(permission);
        PERMISSION_LOADED.set(Boolean.TRUE);
        return permission;
    }

    /**
     * 绑定当前请求在受控输出或导出前执行的会话复核回调。
     *
     * <p>执行流程：步骤一 -> 回调为空时移除线程绑定，否则保存复核回调。</p>
     *
     * @param verifier 会话复核逻辑，可为空
     */
    public static void setSessionVerifier(Runnable verifier) {
        if (verifier == null) {
            // 回调为空时清理残留引用，防止污染后续处理。
            SESSION_VERIFIER.remove();
            return;
        }
        // 注册当前请求的会话复核动作，供导出或受控输出前校验令牌及代次。
        SESSION_VERIFIER.set(verifier);
    }

    /**
     * 执行当前请求绑定的会话复核回调，用于受控导出前核实会话与代次状态。
     *
     * <p>执行流程：步骤一 -> 读取已绑定的复核回调 ->
     * 步骤二 -> 若回调存在则执行复核，未绑定时直接返回。</p>
     */
    public static void verifyCurrentSession() {
        // 读取当前请求的会话复核回调，无回调时不阻断未接入会话拦截的调用。
        Runnable verifier = SESSION_VERIFIER.get();
        if (verifier != null) {
            // 执行实时会话与代次核实，失败时由回调直接抛出业务异常中止输出。
            verifier.run();
        }
    }

    /**
     * 暂存当前请求体在绑定前通过权限过滤的合法属性名集合。
     *
     * <p>执行流程：步骤一 -> 若集合为空则清理暂存 ->
     * 步骤二 -> 复制为不可变有序集合并写入请求线程暂存槽。</p>
     *
     * @param properties 本次请求体实际提交且允许绑定的属性名集合
     */
    public static void setPendingSubmittedProperties(Set<String> properties) {
        if (properties == null) {
            // 显式清空暂存槽，避免后续反序列化读取到上一次残留属性集。
            PENDING_SUBMITTED_PROPERTIES.remove();
            return;
        }
        // 复制为不可变集合保存，防止外部修改破坏请求绑定记录。
        Set<String> snapshot = Collections.unmodifiableSet(new LinkedHashSet<>(properties));
        PENDING_SUBMITTED_PROPERTIES.set(snapshot);
    }

    /**
     * 取出并清除请求体绑定前暂存的合法提交属性名集合。
     *
     * <p>执行流程：步骤一 -> 读取暂存属性集 -> 步骤二 -> 立即移除暂存槽并返回结果。</p>
     *
     * @return 暂存的合法属性名集合；无暂存时返回 {@code null}
     */
    public static Set<String> consumePendingSubmittedProperties() {
        // 读取绑定前记录的合法属性名集合，确保一次请求体仅消费一次。
        Set<String> pending = PENDING_SUBMITTED_PROPERTIES.get();
        // 消费后立即移除暂存槽，避免后续同类请求体误用本次记录。
        PENDING_SUBMITTED_PROPERTIES.remove();
        return pending;
    }

    /**
     * 将已反序列化的请求输入对象与其本次合法提交的属性名集合按对象引用身份绑定。
     *
     * <p>执行流程：步骤一 -> 目标对象或属性集为空时直接返回 ->
     * 步骤二 -> 获取或初始化当前线程的引用身份映射表 ->
     * 步骤三 -> 复制为不可变属性集合并按对象引用存入映射表。</p>
     *
     * @param target     反序列化得到的请求输入对象实例
     * @param properties 本次实际提交且合法的 Java 属性名集合
     */
    public static void recordSubmittedProperties(Object target, Set<String> properties) {
        if (target == null || properties == null) {
            return;
        }
        // 使用 IdentityHashMap 按引用身份索引，避免 Lombok equals/hashCode 导致同值对象串号。
        Map<Object, Set<String>> map = SUBMITTED_PROPERTIES.get();
        if (map == null) {
            // 首次记录时在当前请求线程初始化引用映射表。
            map = new IdentityHashMap<>();
            SUBMITTED_PROPERTIES.set(map);
        }
        // 冻结属性名集合后绑定到输入对象实例，供业务层 submitted 与 merge 核对。
        map.put(target, Collections.unmodifiableSet(new LinkedHashSet<>(properties)));
    }

    /**
     * 查询指定输入对象在当前请求中实际提交且合法的属性名集合。
     *
     * <p>执行流程：步骤一 -> 目标为空或线程映射表不存在时返回 null ->
     * 步骤二 -> 按对象引用身份查找并返回不可变属性名集合。</p>
     *
     * @param target 已绑定的请求输入对象实例
     * @return 合法已提交属性名集合；未记录时返回 {@code null}
     */
    public static Set<String> getSubmittedProperties(Object target) {
        if (target == null) {
            return null;
        }
        // 读取当前线程已记录的输入对象映射，未走受控请求体绑定时直接返回 null。
        Map<Object, Set<String>> map = SUBMITTED_PROPERTIES.get();
        return map == null ? null : map.get(target);
    }

    /**
     * 清理当前请求线程的全部上下文状态，防止线程池复用造成身份、权限或输入记录泄漏。
     *
     * <p>执行流程：步骤一 -> 依次移除身份、入口、权限来源、权限结果、加载标记、会话复核回调及输入记录。</p>
     */
    public static void remove() {
        // 释放请求身份与接口入口。
        OPEN_ACCOUNT.remove();
        OPEN_ROUTE_VERIFIER.remove();
        OPEN_SYNC.remove();
        REQUEST_THREAD_LOCAL.remove();
        INTERFACE_ENTRY.remove();
        // 释放延迟权限来源、本请求缓存结果与已加载标记。
        PERMISSION_SOURCE.remove();
        USER_PERMISSION.remove();
        PERMISSION_LOADED.remove();
        // 释放受控导出与输出的会话复核回调。
        SESSION_VERIFIER.remove();
        // 释放请求体合法输入属性暂存与对象绑定记录。
        PENDING_SUBMITTED_PROPERTIES.remove();
        SUBMITTED_PROPERTIES.remove();
    }

}
