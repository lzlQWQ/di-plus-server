package com.diluxue.diplus.base.module.support.audit.web;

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
