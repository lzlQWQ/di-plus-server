package com.diluxue.diplus.base.module.support.audit.web;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.context.AuditSourceAppEnum;
import com.diluxue.diplus.base.module.support.audit.event.ErrorAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.OperateAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.audit.security.AuditSanitizationMode;
import com.diluxue.diplus.base.module.support.audit.security.SanitizedContent;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 统一 HTTP 审计入口。
 *
 * <p>Filter 创建请求状态并在结束阶段唯一发布操作/错误事件；认证拦截器和全局异常处理器只向
 * 状态补充信息，不直接写库，从而覆盖提前响应路径并避免重复记录。</p>
 *
 * @author Codex
 * @since 2026/08/30
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AuditHttpFilter extends OncePerRequestFilter {

    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("[A-Za-z0-9._-]{1,64}");
    private static final Set<String> EXCLUDED_PREFIXES = Set.of(
            "/admin/login", "/user/login", "/worker/login", "/actuator/health", "/doc.html",
            "/v3/api-docs", "/swagger-ui", "/webjars", "/favicon.ico");

    private final ClientIpResolver clientIpResolver;
    private final AuditEventPublisher eventPublisher;
    private final AuditContentSanitizer sanitizer;
    private final JsonUtil jsonUtil;

    /**
     * 创建 HTTP 审计过滤器。
     *
     * @param clientIpResolver 可信代理地址解析器
     * @param eventPublisher 统一事件发布器
     * @param sanitizer 内容清洗器
     * @param jsonUtil JSON 序列化工具
     */
    public AuditHttpFilter(ClientIpResolver clientIpResolver, AuditEventPublisher eventPublisher,
                           AuditContentSanitizer sanitizer, JsonUtil jsonUtil) {
        this.clientIpResolver = clientIpResolver == null ? ClientIpResolver.directOnly() : clientIpResolver;
        this.eventPublisher = eventPublisher;
        this.sanitizer = sanitizer;
        this.jsonUtil = jsonUtil;
    }

    /**
     * 创建请求状态、执行下游链路并在结束时发布审计事件。
     *
     * @param request HTTP 请求
     * @param response HTTP 响应
     * @param filterChain 下游过滤器链
     * @throws ServletException 下游 Servlet 异常
     * @throws IOException 下游 IO 异常
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String requestId = resolveRequestId(request.getHeader("X-Request-Id"));
        ClientIpResolver.ClientIpResolution ipResolution = clientIpResolver.resolve(request);
        AuditRequestState state = new AuditRequestState(requestId, ipResolution.clientIp(), ipResolution.ipChain(),
                ipResolution.trustedProxy(), request.getHeader(HttpHeaders.USER_AGENT), detectClientType(request),
                detectSourceApp(request), System.getProperty("HOSTNAME"));
        request.setAttribute(AuditRequestState.ATTRIBUTE, state);
        response.setHeader("X-Request-Id", requestId);
        AuditContextHolder.set(state.freezeContext());
        Throwable failure = null;
        try {
            filterChain.doFilter(request, response);
        } catch (IOException | ServletException throwable) {
            failure = throwable;
            state.markError(5, 2);
            throw throwable;
        } catch (RuntimeException | Error throwable) {
            failure = throwable;
            state.markError(5, 2);
            throw throwable;
        } finally {
            state.setHttpStatus(response.getStatus());
            if (state.getResponseSummary() != null && Boolean.FALSE.equals(state.getResponseSummary().ok())) {
                // 正常业务返回失败时补充业务拒绝分类，已有认证和权限标记优先保留。
                state.markError(AuditErrorMarker.BUSINESS_REJECTION, AuditErrorMarker.WARN);
            }
            try {
                // 审计发布可能失败，但不能延长业务线程身份的生命周期。
                publish(state, request, failure);
            } finally {
                // 即使日志清洗、发布或响应封装异常也清理全部请求身份。
                request.removeAttribute(AuditRequestState.ATTRIBUTE);
                AuditContextHolder.clear();
                RequestUtil.remove();
            }
        }
    }

    private void publish(AuditRequestState state, HttpServletRequest request, Throwable failure) {
        if (eventPublisher == null || isExcluded(request.getRequestURI())) {
            return;
        }
        AuditContext context = state.freezeContext();
        String path = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE) instanceof String pattern
                ? pattern : state.getRoutePath();
        String handler = request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE) == null
                ? state.getHandler() : String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE));
        // 表头值可能含姓名、手机号或业务内容。GET 参数不会经过 DTO 的审计注解。
        Map<String, String[]> parameters = new LinkedHashMap<>(request.getParameterMap());
        if (request.getHeader("X-App-Id") != null || request.getHeader("X-App-Key") != null) parameters.clear();
        parameters.keySet().removeIf(key -> key.startsWith("headerFilters"));
        SanitizedContent param = sanitizer.sanitize(parameters, AuditSanitizationMode.DEFAULT, 4000);
        // 读取账号安全操作快照与授权变更快照，随请求结束统一发布而不采集原始请求体或凭据
        AccountOperationAudit accountOperation = state.getAccountOperation();
        AuditRequestState.GrantChangeAudit grantChanges = state.snapshotGrantChanges();
        if (accountOperation != null || grantChanges != null) {
            // 原请求参数仍受原长度限制；可信整批目标与锁后授权差异完整保存，不采集请求体
            Map<String, Object> auditPayload = new LinkedHashMap<>();
            auditPayload.put("requestParameters", param.value());
            if (accountOperation != null) {
                auditPayload.put("accountOperation", accountOperation);
            }
            if (grantChanges != null) {
                auditPayload.put("grantChanges", grantChanges);
            }
            // 对合并后的结构化审计载荷执行统一安全清洗，保留完整差异与清理失败清单
            param = sanitizer.sanitize(auditPayload, AuditSanitizationMode.DEFAULT, Integer.MAX_VALUE);
        }
        AuditResponseSummary summary = state.getResponseSummary();
        String responseText = summary == null ? null : jsonUtil.toJson(summary);
        boolean success = failure == null && (summary == null || Boolean.TRUE.equals(summary.ok())) && state.getHttpStatus() < 400;
        RequestUser requestUser = state.getRequestUser();
        if (requestUser != null) {
            eventPublisher.publish(new OperateAuditEventCommand(context, state.getModule(), state.getOperation(),
                    request.getRequestURI(), path, request.getMethod(), handler, param.value(), responseText,
                    state.getResponseCode(), state.getHttpStatus(), success, failure == null ? null : failure.getClass().getSimpleName(),
                    state.durationMillis()));
        }
        if (state.getErrorRecorded().get() || failure != null || (!success && state.getHttpStatus() >= 400)) {
            Integer type = state.getErrorType() == null ? 5 : state.getErrorType();
            Integer level = state.getErrorLevel() == null ? 2 : state.getErrorLevel();
            SanitizedContent exceptionMessage = failure == null ? new SanitizedContent(null, false)
                    : sanitizer.sanitizeException(failure.getMessage(), 2000);
            SanitizedContent stackTrace = failure == null ? new SanitizedContent(null, false)
                    : sanitizer.sanitizeException(stackTrace(failure), 16000);
            eventPublisher.publish(new ErrorAuditEventCommand(context, state.getModule(), state.getOperation(),
                    request.getRequestURI(), path, request.getMethod(), handler, param.value(), state.getResponseCode(),
                    state.getResponseMessage(), state.getHttpStatus(), type, level,
                    failure == null ? null : failure.getClass().getName(),
                    type == AuditErrorMarker.SYSTEM_EXCEPTION ? exceptionMessage.value() : null,
                    type == AuditErrorMarker.SYSTEM_EXCEPTION ? fingerprint(failure) : null,
                    type == AuditErrorMarker.SYSTEM_EXCEPTION ? stackTrace.value() : null, state.durationMillis()));
        }
    }

    private String stackTrace(Throwable throwable) {
        StringWriter writer = new StringWriter();
        try (PrintWriter printWriter = new PrintWriter(writer)) {
            throwable.printStackTrace(printWriter);
        }
        return writer.toString();
    }

    private String fingerprint(Throwable throwable) {
        if (throwable == null) {
            return null;
        }
        StackTraceElement first = throwable.getStackTrace().length == 0 ? null : throwable.getStackTrace()[0];
        String source = throwable.getClass().getName() + ":" + (first == null ? "unknown" : first.getClassName() + ":" + first.getMethodName());
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(source.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ignored) {
            return Integer.toHexString(source.hashCode());
        }
    }

    private String resolveRequestId(String candidate) {
        return candidate != null && REQUEST_ID_PATTERN.matcher(candidate).matches() ? candidate : UUID.randomUUID().toString();
    }

    private boolean isExcluded(String uri) {
        if (uri == null) {
            return true;
        }
        return EXCLUDED_PREFIXES.stream().anyMatch(uri::startsWith)
                || uri.matches(".*\\.(?:js|css|png|jpg|gif|ico|svg|woff2?)$");
    }

    private com.diluxue.diplus.base.module.support.audit.context.AuditClientTypeEnum detectClientType(HttpServletRequest request) {
        String userAgent = request.getHeader(HttpHeaders.USER_AGENT);
        if (userAgent == null) {
            return com.diluxue.diplus.base.module.support.audit.context.AuditClientTypeEnum.UNKNOWN;
        }
        String value = userAgent.toLowerCase(java.util.Locale.ROOT);
        if (value.contains("micromessenger")) {
            return com.diluxue.diplus.base.module.support.audit.context.AuditClientTypeEnum.WEIXIN_MP;
        }
        if (value.contains("android")) {
            return com.diluxue.diplus.base.module.support.audit.context.AuditClientTypeEnum.ANDROID;
        }
        if (value.contains("iphone") || value.contains("ipad")) {
            return com.diluxue.diplus.base.module.support.audit.context.AuditClientTypeEnum.APPLE;
        }
        return com.diluxue.diplus.base.module.support.audit.context.AuditClientTypeEnum.PC;
    }

    /**
     * 根据请求路径识别审计事件来源应用。
     *
     * <p>执行流程：步骤一 -> 读取请求 URI ->
     * 步骤二 -> /user/ 前缀归为 USER，/worker/ 前缀归为 WORKER，其余默认归为 ADMIN。</p>
     *
     * @param request HTTP 请求对象
     * @return 审计事件来源应用枚举
     */
    private AuditSourceAppEnum detectSourceApp(HttpServletRequest request) {
        if (request.getHeader("X-App-Id") != null || request.getHeader("X-App-Key") != null
                || request.getHeader("X-Act-As") != null) return AuditSourceAppEnum.OPEN_API;
        // 读取当前请求的完整 URI 用于前缀判定
        String uri = request.getRequestURI();
        if (uri != null && uri.startsWith("/user/")) {
            return AuditSourceAppEnum.USER;
        }
        if (uri != null && uri.startsWith("/worker/")) {
            return AuditSourceAppEnum.WORKER;
        }
        return AuditSourceAppEnum.ADMIN;
    }
}
