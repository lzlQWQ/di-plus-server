package com.diluxue.diplus.base.module.support.audit.web;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 为异常处理器和认证拦截器提供统一错误候选标记。
 *
 * @author Codex
 * @since 2026/08/30
 */
public final class AuditErrorMarker {

    /** 参数校验失败。 */
    public static final int PARAM_VALIDATION = 1;
    /** 认证失败。 */
    public static final int AUTHENTICATION = 2;
    /** 权限不足。 */
    public static final int AUTHORIZATION = 3;
    /** 正常业务拒绝。 */
    public static final int BUSINESS_REJECTION = 4;
    /** 服务端未预期异常。 */
    public static final int SYSTEM_EXCEPTION = 5;
    /** WARN 级别。 */
    public static final int WARN = 1;
    /** ERROR 级别。 */
    public static final int ERROR = 2;

    private AuditErrorMarker() {
    }

    /**
     * 执行流程：按统一错误码识别缺权、会话失效与授权换代 -> 其他错误沿用原入口的分类。
     * @param code 返回给调用者的业务码
     * @param fallback 当前入口的缺省错误类型
     * @return 统一审计分类，提交后清理不完整仍保持业务拒绝语义
     */
    public static int responseType(Integer code, int fallback) {
        if (code == null) {
            return fallback;
        }
        // 菜单、字段及撤权后的操作拒绝均按授权失败查询。
        if (UserErrorCode.NO_PERMISSION.getCode() == code) {
            return AUTHORIZATION;
        }
        // 令牌被撤销与登录超时都属于认证失效。
        if (UserErrorCode.LOGIN_STATE_INVALID.getCode() == code
                || UserErrorCode.LOGIN_ACTIVE_TIMEOUT.getCode() == code) {
            return AUTHENTICATION;
        }
        // 代次冲突和清理未完成不能混同为会话失效。
        if (UserErrorCode.AUTHORIZATION_CONFLICT.getCode() == code
                || UserErrorCode.SESSION_CLEANUP_INCOMPLETE.getCode() == code) {
            return BUSINESS_REJECTION;
        }
        return fallback;
    }

    /**
     * 执行流程：读取 Filter 留下的状态 -> 直接写出失败响应前记录首次错误分类与安全摘要 ->
     * 无审计上下文或正常响应直接返回。此路径不会经过 MVC 响应增强器。
     * @param request 当前请求
     * @param response 将写出的响应，只取错误码与消息，绝不采集 data
     * @param fallback 没有明确认证或授权语义时的错误分类
     */
    public static void recordRejection(HttpServletRequest request, ResponseDTO<?> response, int fallback) {
        // 缺少请求状态或未拒绝时不得人为制造失败记录。
        if (request == null || response == null || !Boolean.FALSE.equals(response.getOk())
                || !(request.getAttribute(AuditRequestState.ATTRIBUTE) instanceof AuditRequestState state)) {
            return;
        }
        // 分类和摘要分别登记，防止早期授权标记已存在但没有业务码。
        int type = responseType(response.getCode(), fallback);
        // 异常分类禁止被后续的业务拒绝覆盖。
        state.markError(type, type == SYSTEM_EXCEPTION ? ERROR : WARN);
        // 即使 HTTP 返回 200，也必须以服务端真正拒绝的业务响应记账。
        state.setResponseSummary(new AuditResponseSummary(false, response.getCode(), response.getMsg(), null, false));
    }

    /**
     * 在请求属性中记录错误分类，重复调用只保留首次候选。
     *
     * @param request 当前请求
     * @param type 错误分类
     * @param level 错误级别
     * @return 是否首次成功标记
     */
    public static boolean mark(HttpServletRequest request, int type, int level) {
        if (request == null) {
            return false;
        }
        Object stateObject = request.getAttribute(AuditRequestState.ATTRIBUTE);
        return stateObject instanceof AuditRequestState state && state.markError(type, level);
    }

    /**
     * 标记当前线程绑定的 HTTP 请求。
     *
     * @param type 错误分类
     * @param level 错误级别
     * @return 是否首次成功标记
     */
    public static boolean markCurrent(int type, int level) {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attributes != null && mark(attributes.getRequest(), type, level);
    }
}
