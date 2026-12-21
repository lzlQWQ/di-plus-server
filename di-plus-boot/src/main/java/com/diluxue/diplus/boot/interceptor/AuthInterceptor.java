package com.diluxue.diplus.boot.interceptor;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.exception.SaTokenException;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.strategy.SaAnnotationStrategy;
import com.diluxue.diplus.base.common.annoation.NoNeedLogin;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.SystemErrorCode;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.web.AuditErrorMarker;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.login.service.LoginService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.lang.reflect.Method;

/**
 * 管理端请求认证与授权拦截器。
 *
 * @author lzl
 * @since 2026/12/18
 */
@Slf4j
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Resource
    private LoginService loginService;

    @Resource
    private ResponseUtil responseUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        RequestUtil.remove();
        if ("OPTIONS".equals(request.getMethod())) {
            response.setStatus(204);
            return false;
        }
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        try {
            ApiEntryEnum entry = routeEntry(request.getRequestURI());
            if (entry == null) {
                return reject(request, response, UserErrorCode.LOGIN_STATE_INVALID, AuditErrorMarker.AUTHENTICATION);
            }
            RequestUtil.setInterfaceEntry(entry);
            NoNeedLogin publicAccess = method.getMethodAnnotation(NoNeedLogin.class);
            if (publicAccess != null) {
                return true;
            }
            StpLogic stp = StpAdminUtil.getLogic();
            stp.checkLogin();
            AdminRequestUser user = loginService.getLoginUser(stp.getLoginIdAsString(), request);
            if (user == null) {
                return reject(request, response, UserErrorCode.LOGIN_STATE_INVALID, AuditErrorMarker.AUTHENTICATION);
            }
            RequestUtil.setRequestUser(user);
            stp.updateLastActiveToNow();
            Object state = request.getAttribute(AuditRequestState.ATTRIBUTE);
            if (state instanceof AuditRequestState audit) {
                audit.setRequestUser(user);
                AuditContextHolder.set(audit.freezeContext());
            }
            if (Boolean.TRUE.equals(user.getAdministratorFlag())) {
                return true;
            }
            Method endpoint = method.getMethod();
            if (!SaAnnotationStrategy.instance.isAnnotationPresent.apply(endpoint, SaIgnore.class)) {
                SaAnnotationStrategy.instance.checkMethodAnnotation.accept(endpoint);
            }
            return true;
        } catch (BusinessException failure) {
            int errorType = failure.getErrorCode() != null
                    && failure.getErrorCode().getCode() == UserErrorCode.NO_PERMISSION.getCode()
                    ? AuditErrorMarker.AUTHORIZATION
                    : AuditErrorMarker.AUTHENTICATION;
            AuditErrorMarker.mark(request, errorType, AuditErrorMarker.WARN);
            responseUtil.write(response, ResponseDTO.error(failure.getErrorCode() == null ? UserErrorCode.LOGIN_STATE_INVALID : failure.getErrorCode(), failure.getMessage()));
            RequestUtil.remove();
            return false;
        } catch (SaTokenException failure) {
            int code = failure.getCode();
            if (code == 11041 || code == 11051) {
                return reject(request, response, UserErrorCode.NO_PERMISSION, AuditErrorMarker.AUTHORIZATION);
            }
            if (code == 11016) {
                return reject(request, response, UserErrorCode.LOGIN_ACTIVE_TIMEOUT, AuditErrorMarker.AUTHENTICATION);
            }
            return reject(request, response, UserErrorCode.LOGIN_STATE_INVALID, AuditErrorMarker.AUTHENTICATION);
        } catch (Throwable failure) {
            AuditErrorMarker.mark(request, AuditErrorMarker.SYSTEM_EXCEPTION, AuditErrorMarker.ERROR);
            log.error("管理端认证 - 请求校验失败, path: {}", request.getRequestURI(), failure);
            responseUtil.write(response, ResponseDTO.error(SystemErrorCode.SYSTEM_ERROR));
            RequestUtil.remove();
            return false;
        }
    }

    ApiEntryEnum routeEntry(String path) {
        return ApiEntryEnum.resolveByPath(path);
    }

    private boolean reject(HttpServletRequest request, HttpServletResponse response, UserErrorCode code, int type) {
        AuditErrorMarker.mark(request, type, AuditErrorMarker.WARN);
        responseUtil.write(response, ResponseDTO.error(code));
        RequestUtil.remove();
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception failure) {
        RequestUtil.remove();
    }
}
