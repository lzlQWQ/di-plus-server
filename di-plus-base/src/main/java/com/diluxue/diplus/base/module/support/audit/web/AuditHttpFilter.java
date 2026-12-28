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
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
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
import org.springframework.util.ReflectionUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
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
    /** 查询 DTO 绑定前就可能被拒绝，通用筛选条件不依赖处理方法元数据。 */
    private static final Pattern FILTER_PARAMETER = Pattern.compile("headerfilter|extensionfilter|keyword",
            Pattern.CASE_INSENSITIVE);
    /** 识别表单中的对象路径和数组下标，避免嵌套参数绕过字段审计声明。 */
    private static final Pattern PARAMETER_PARTS = Pattern.compile("[.\\[\\]'\"!]+");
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
                // 缺权及会话失效优先按业务码分类，已有的首次标记保持不变。
                state.markError(AuditErrorMarker.responseType(state.getResponseSummary().code(), AuditErrorMarker.BUSINESS_REJECTION),
                        AuditErrorMarker.WARN);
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

    /**
     * 复制请求参数 -> 排除通用筛选及查询模型上声明的敏感字段 -> 返回供两类日志共用的副本。
     * 开放平台调用沿用不采集参数的约束，处理方法尚未匹配时仍剔除通用筛选。
     *
     * @param request 已进入审计链的请求
     * @return 不含受保护查询条件的参数，原请求保持不变
     */
    private Map<String, String[]> auditParameters(HttpServletRequest request) {
        // 外部调用不采集任何参数，也不触发表单解析。
        if (request.getHeader("X-App-Id") != null || request.getHeader("X-App-Key") != null) {
            return Map.of();
        }
        // Servlet 提供的参数 Map 与 DTO 无关，只对副本进行删除。
        Map<String, String[]> parameters = new LinkedHashMap<>(request.getParameterMap());
        // 先清除大小写、数组、嵌套和多值形式的通用条件，并兼容短横线及下划线形式。
        parameters.keySet().removeIf(key -> FILTER_PARAMETER.matcher(key.replace("_", "").replace("-", "")).find());
        if (parameters.isEmpty() || !(request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE)
                instanceof HandlerMethod method)) {
            return parameters;
        }
        // GET 和表单参数进入过滤器时已是字符串数组，无法沿用对象序列化阶段的注解处理。
        Set<String> protectedFields = new HashSet<>();
        // 只读取业务模型及父类的字段注解，不访问字段值，也不反射 Servlet 和框架对象。
        for (var parameter : method.getMethodParameters()) {
            // 仅对项目内参数类型执行检查。
            var type = parameter.getParameterType();
            if (type.getPackageName().startsWith("com.diluxue.diplus.")) {
                // 复用 Spring 字段缓存。多值参数无法逐项按对象策略脱敏，统一舍弃。
                ReflectionUtils.doWithFields(type, field -> {
                    // 不读取未声明审计策略或明确允许明文的字段。
                    var policy = field.getAnnotation(AuditField.class);
                    if (policy != null && policy.policy() != AuditFieldPolicy.PLAIN) {
                        // 参数名与 DTO 属性名按同一规则匹配。
                        protectedFields.add(field.getName().toLowerCase(Locale.ROOT));
                    }
                });
            }
        }
        if (!protectedFields.isEmpty()) {
            // 逐段匹配属性名，避免过滤其他名称含有相同片段的正常参数。
            parameters.keySet().removeIf(key -> PARAMETER_PARTS.splitAsStream(key.toLowerCase(Locale.ROOT))
                    .anyMatch(protectedFields::contains));
        }
        return parameters;
    }

    /**
     * 执行流程：跳过排除路径 -> 清洗请求与授权差异 -> 合并异常、首次错误标记、响应和 HTTP 状态 ->
     * 已认证时发布操作事件，存在拒绝或失败时另外发布关联错误事件。正常流式响应可以没有摘要。
     * @param state 当前请求已捕获的身份、业务状态和错误类型
     * @param request 用于读取安全请求参数和路由
     * @param failure 穿过过滤器的异常，已处理的拒绝可以为空
     */
    private void publish(AuditRequestState state, HttpServletRequest request, Throwable failure) {
        if (eventPublisher == null || isExcluded(request.getRequestURI())) {
            return;
        }
        AuditContext context = state.freezeContext();
        String path = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE) instanceof String pattern
                ? pattern : state.getRoutePath();
        String handler = request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE) == null
                ? state.getHandler() : String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE));
        // 在审计序列化前一次性排除动态人员、表头及业务查询模型声明的敏感条件。
        SanitizedContent param = sanitizer.sanitize(auditParameters(request), AuditSanitizationMode.DEFAULT, 4000);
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
        // 认证和权限拒绝可能直接写出 HTTP 200，未生成 MVC 摘要时也不得覆盖已登记的失败。
        boolean success = failure == null && !state.getErrorRecorded().get()
                && (summary == null || Boolean.TRUE.equals(summary.ok())) && state.getHttpStatus() < 400;
        RequestUser requestUser = state.getRequestUser();
        if (requestUser != null) {
            // 已脱敏的拒绝原因用于操作日志列表；异常继续只保留类型，未采集响应体的正常下载没有失败原因。
            String reason = failure != null ? failure.getClass().getSimpleName()
                    : summary != null && Boolean.FALSE.equals(summary.ok()) ? summary.message() : null;
            // 操作事件与错误事件共用请求号、真实 HTTP 状态和业务响应码。
            eventPublisher.publish(new OperateAuditEventCommand(context, state.getModule(), state.getOperation(),
                    request.getRequestURI(), path, request.getMethod(), handler, param.value(), responseText,
                    state.getResponseCode(), state.getHttpStatus(), success, reason,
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
