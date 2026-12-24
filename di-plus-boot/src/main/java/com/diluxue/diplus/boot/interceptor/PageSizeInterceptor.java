package com.diluxue.diplus.boot.interceptor;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.base.module.support.audit.web.AuditResponseSummary;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.config.domain.PageSettings;
import com.diluxue.diplus.boot.module.system.login.controller.admin.LoginController;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ResolvableType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.Arrays;

/** 在认证之后、MVC 参数转换之前验证分页大小，超上限、重复值及非法文本一律返回 HTTP 403。 */
@Component
@RequiredArgsConstructor
public class PageSizeInterceptor implements HandlerInterceptor {
    private final ConfigService config;
    private final JsonUtil json;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        // 复用登录和权限版本请求同步已验证的公开分页参数，不下发其他系统设置。
        if (method.getBeanType() == LoginController.class) {
            response.addHeader(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, "X-Page-Settings");
            response.setHeader("X-Page-Settings", json.toJson(config.pageSettings()));
            return true;
        }
        if (Arrays.stream(method.getMethodParameters()).noneMatch(p -> PageParam.class.isAssignableFrom(p.getParameterType()))) {
            return true;
        }
        String[] values = request.getParameterValues("pageSize");
        boolean paged = ResolvableType.forMethodReturnType(method.getMethod()).getGeneric(0).resolve() == PageResult.class;
        // 同一个 DTO 也用于不分页的列表和导出，无 pageSize 时沿用其原有契约。
        if (!paged && values == null && !request.getParameterMap().containsKey("pageSize[]")) {
            return true;
        }
        PageSettings policy = config.pageSettings();
        if (values != null && values.length == 1 && values[0].matches("[1-9][0-9]{0,2}")
                && policy.options().contains(Integer.valueOf(values[0]))
                && request.getParameterMap().keySet().stream().noneMatch(k -> k.startsWith("pageSize["))) {
            return true;
        }
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        ResponseDTO<PageSettings> error = ResponseDTO.ok(policy);
        error.setOk(false);
        error.setCode(403);
        error.setMsg("每页条数不在系统允许范围内，请重新选择");
        // 提前结束的请求不经过响应增强器，仍需登记与返回值一致的业务摘要。
        if (request.getAttribute(AuditRequestState.ATTRIBUTE) instanceof AuditRequestState state) {
            state.setResponseSummary(new AuditResponseSummary(false,error.getCode(),error.getMsg(),null,false));
        }
        response.getWriter().write(json.toJson(error));
        return false;
    }
}
