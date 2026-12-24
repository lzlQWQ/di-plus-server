package com.diluxue.diplus.boot.interceptor;

import com.diluxue.diplus.boot.module.system.openapi.OpenGateway;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.exception.SaTokenException;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.strategy.SaAnnotationStrategy;
import com.diluxue.diplus.base.common.annoation.NoNeedLogin;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.SystemErrorCode;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.web.AuditErrorMarker;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.boot.module.system.login.controller.admin.LoginController;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.login.domain.LoginResultVO;
import com.diluxue.diplus.boot.module.system.login.service.LoginService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.MethodParameter;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.WildcardType;
import java.util.Collection;
import java.util.Optional;

/**
 * 管理端请求认证、代次复核与受控读取输出前校验拦截器。
 *
 * @author lzl
 * @since 2026/12/18
 */
@Slf4j
@Component
public class AuthInterceptor implements HandlerInterceptor {

    /** 鉴权进入业务前允许因仅换代触发的最多核实次数（首次鉴权 + 换代重算一次）。 */
    private static final int MAX_AUTH_ATTEMPTS = 2;

    @Resource
    private LoginService loginService;

    @Resource
    private OpenGateway openGateway;

    @Resource
    private ResponseUtil responseUtil;

    /**
     * 在进入控制器前完成路由入口识别、会话校验、同代身份与权限绑定、接口鉴权及进入前换代复核。
     *
     * 执行流程：步骤一 -> 清理线程遗留上下文并放行 OPTIONS 与非控制器处理器 ->
     * 步骤二 -> 校验接口入口并处理 @NoNeedLogin 公开端点 ->
     * 步骤三 -> 本人版本查询只校验不续期，其余请求验证 Sa-Token 会话并调用 loginService.getLoginUser 固定代次、查真账号与同代缓存及绑定权限来源 ->
     * 步骤四 -> 写入请求身份、会话复核回调及审计上下文，对非超管执行 Sa-Token 注解鉴权 ->
     * 步骤五 -> 进入业务前复核会话；若仅发生换代且为首次尝试则按新代重算一次，令牌失效或连续跨代则拒绝并清理上下文。
     *
     * @param request  HTTP 请求
     * @param response HTTP 响应
     * @param handler  目标处理器
     * @return 校验通过放行返回 {@code true}，拒绝返回 {@code false}
     * @throws Exception 响应写出异常时抛出
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 先清空当前线程上一次请求可能残留的身份、权限与会话状态
        clearContext();
        if ("OPTIONS".equals(request.getMethod())) {
            response.setStatus(204);
            return false;
        }
        if (!(handler instanceof HandlerMethod method)) {
            if (request.getRequestURI().startsWith(request.getContextPath()+"/openapi/")) {
                return openGateway.notFound(request,response);
            }
            return true;
        }
        try {
            ApiEntryEnum entry = routeEntry(request.getRequestURI());
            if (entry == null) {
                return reject(request, response, UserErrorCode.LOGIN_STATE_INVALID, AuditErrorMarker.AUTHENTICATION);
            }
            RequestUtil.setInterfaceEntry(entry);
            if (entry == ApiEntryEnum.OPEN_API || OpenGateway.api(request)) {
                boolean authorized = openGateway.authorize(request,response,method);
                if (!authorized) clearContext();
                return authorized;
            }
            NoNeedLogin publicAccess = method.getMethodAnnotation(NoNeedLogin.class);
            if (publicAccess != null) {
                return true;
            }
            StpLogic stp = StpAdminUtil.getLogic();
            Method endpoint = method.getMethod();
            // 仅本人权限版本探测采用不续期的令牌校验；实际权限与业务数据读取仍走完整鉴权
            if (endpoint.getDeclaringClass() == LoginController.class && "queryPermissionVersion".equals(endpoint.getName())) {
                // 会话无效时抛出认证异常并由下方统一标记审计
                loginService.bindPermissionProbe();
                return true;
            }
            // 鉴权进入业务前若仅发生缓存换代且令牌仍有效，允许按最新代次重新核实一次
            for (int attempt = 0; attempt < MAX_AUTH_ATTEMPTS; attempt++) {
                stp.checkLogin();
                AdminRequestUser user = loginService.getLoginUser(stp.getLoginIdAsString(), request);
                if (user == null) {
                    return reject(request, response, UserErrorCode.LOGIN_STATE_INVALID, AuditErrorMarker.AUTHENTICATION);
                }
                RequestUtil.setRequestUser(user);
                // 绑定会话复核回调供业务锁后写入前、受控读取输出前与导出前统一调用
                RequestUtil.setSessionVerifier(loginService::verifyCurrentSession);
                stp.updateLastActiveToNow();
                Object state = request.getAttribute(AuditRequestState.ATTRIBUTE);
                if (state instanceof AuditRequestState audit) {
                    audit.setRequestUser(user);
                    AuditContextHolder.set(audit.freezeContext());
                }
                if (!Boolean.TRUE.equals(user.getAdministratorFlag())) {
                    if (!SaAnnotationStrategy.instance.isAnnotationPresent.apply(endpoint, SaIgnore.class)) {
                        SaAnnotationStrategy.instance.checkMethodAnnotation.accept(endpoint);
                    }
                }
                // 进入业务前复查令牌与代次；令牌失效会直接抛出 30007，一致则放行
                if (loginService.verifySessionBeforeBusiness()) {
                    return true;
                }
                if (attempt + 1 >= MAX_AUTH_ATTEMPTS) {
                    // 连续跨代说明权限正在并发变更，拒绝继续处理并返回 30038
                    throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "当前账号权限状态已变化，请刷新后重试");
                }
                // 仅换代且仍在首次重试预算内：清理旧代请求上下文后重新核实最新身份与权限
                clearContext();
                RequestUtil.setInterfaceEntry(entry);
            }
            return false;
        } catch (BusinessException failure) {
            int errorType = classifyBusinessError(failure);
            AuditErrorMarker.mark(request, errorType, AuditErrorMarker.WARN);
            responseUtil.write(response, ResponseDTO.error(
                    failure.getErrorCode() == null ? UserErrorCode.LOGIN_STATE_INVALID : failure.getErrorCode(),
                    failure.getMessage()));
            clearContext();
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
            clearContext();
            return false;
        }
    }

    /**
     * 根据请求路径解析所属接口入口枚举。
     *
     * 执行流程：步骤一 -> 委托 ApiEntryEnum.resolveByPath 匹配入口前缀。
     *
     * @param path 请求 URI 路径
     * @return 匹配的入口枚举，未匹配返回 {@code null}
     */
    ApiEntryEnum routeEntry(String path) {
        return ApiEntryEnum.resolveByPath(path);
    }

    /**
     * 标记审计错误分类、写出错误响应并彻底清理当前线程请求上下文。
     *
     * 执行流程：步骤一 -> 标记审计错误类型与级别 ->
     * 步骤二 -> 写出统一错误响应 JSON ->
     * 步骤三 -> 清理登录会话与请求线程上下文后返回 false。
     *
     * @param request  HTTP 请求
     * @param response HTTP 响应
     * @param code     用户错误码
     * @param type     审计错误分类编码
     * @return 固定返回 {@code false}
     */
    private boolean reject(HttpServletRequest request, HttpServletResponse response, UserErrorCode code, int type) {
        AuditErrorMarker.mark(request, type, AuditErrorMarker.WARN);
        responseUtil.write(response, ResponseDTO.error(code));
        clearContext();
        return false;
    }

    /**
     * 按错误码确定拦截器提前拒绝时的审计错误分类。
     *
     * 执行流程：步骤一 -> 30005 归类为授权错误，30038 归类为业务拒绝，其余认证状态异常归类为认证错误。
     *
     * @param failure 捕获到的业务异常
     * @return 审计错误分类常量
     */
    private int classifyBusinessError(BusinessException failure) {
        if (failure.getErrorCode() == null) {
            return AuditErrorMarker.AUTHENTICATION;
        }
        int code = failure.getErrorCode().getCode();
        if (code == UserErrorCode.NO_PERMISSION.getCode()) {
            return AuditErrorMarker.AUTHORIZATION;
        }
        if (code == UserErrorCode.AUTHORIZATION_CONFLICT.getCode()) {
            return AuditErrorMarker.BUSINESS_REJECTION;
        }
        return AuditErrorMarker.AUTHENTICATION;
    }

    /**
     * 同时清理登录会话代次状态与通用请求上下文。
     *
     * 执行流程：步骤一 -> 释放登录服务会话状态（防御非容器单测空注入） ->
     * 步骤二 -> 调用 RequestUtil.remove 清理线程变量。
     */
    private void clearContext() {
        if (loginService != null) {
            loginService.clearCurrentSession();
        }
        RequestUtil.remove();
    }

    /**
     * 请求全部处理完成后无条件清理会话状态与请求上下文，防止线程池复用串号。
     *
     * 执行流程：步骤一 -> 清理登录会话状态与 RequestUtil 线程上下文。
     *
     * @param request  HTTP 请求
     * @param response HTTP 响应
     * @param handler  目标处理器
     * @param failure  处理过程中的异常，可为空
     */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception failure) {
        clearContext();
    }

    /**
     * 受控读取响应输出前会话复核增强器。
     *
     * <p>优先级高于响应审计（+100）与响应加密（默认最低），仅作用于受控 GET 读取端点，
     * 绝不拦截任何 POST/PUT/DELETE/PATCH 写入响应，避免把已提交且注销了操作者的写入改报成失败。</p>
     *
     * @author lzl
     * @since 2026/12/21
     */
    @ControllerAdvice
    @Order(Ordered.HIGHEST_PRECEDENCE + 50)
    public static class SessionVerifyResponseAdvice implements ResponseBodyAdvice<Object> {

        /** 显式注入的字段注册表实例，供无容器单测直接装配使用。 */
        private final FieldAccess explicitFieldAccess;

        private final ObjectProvider<FieldAccess> fieldAccessProvider;

        /**
         * Spring 容器装配构造器，支持按需获取容器级字段注册表。
         *
         * 执行流程：步骤一 -> 保存字段注册表延迟提供器，兼容未装配 FieldAccess 的轻量切片测试。
         *
         * @param fieldAccessProvider 字段注册表提供器
         */
        @Autowired
        public SessionVerifyResponseAdvice(ObjectProvider<FieldAccess> fieldAccessProvider) {
            this.explicitFieldAccess = null;
            this.fieldAccessProvider = fieldAccessProvider;
        }

        /**
         * 独立单元测试专用构造器。
         *
         * 执行流程：步骤一 -> 绑定显式字段注册表实例。
         *
         * @param fieldAccess 字段注册表实例，可为空
         */
        public SessionVerifyResponseAdvice(FieldAccess fieldAccess) {
            this.explicitFieldAccess = fieldAccess;
            this.fieldAccessProvider = null;
        }

        /**
         * 仅匹配受控读取（GET）入口：排除异常处理器、免登录端点与所有写操作方法。
         *
         * 执行流程：步骤一 -> 校验方法元数据非空并排除 @ExceptionHandler 与 @NoNeedLogin ->
         * 步骤二 -> 仅放行只读 GET 端点（@GetMapping 或仅含 GET 的 @RequestMapping） ->
         * 步骤三 -> 返回类型包含受控模型、LoginResultVO 或端点带 @SaCheckPermission 时返回 true。
         *
         * @param returnType    控制器返回类型元数据
         * @param converterType 消息转换器类型
         * @return 属于受控读取入口返回 {@code true}，否则返回 {@code false}
         */
        @Override
        public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
            if (returnType == null || returnType.getMethod() == null) {
                return false;
            }
            Method method = returnType.getMethod();
            // 绝不拦截全局异常处理器的错误响应，也不拦截公开免登录接口
            if (AnnotatedElementUtils.hasAnnotation(method, ExceptionHandler.class)
                    || AnnotatedElementUtils.hasAnnotation(method, NoNeedLogin.class)) {
                return false;
            }
            // 仅对纯 GET 读取接口执行输出前复核，绝不将已提交并注销操作者的写入响应改报为失败
            if (!isReadOnlyGetEndpoint(method)) {
                return false;
            }
            // 带权限注解的 GET 接口（如员工选项、角色/个人授权详情及全部业务受控查询）直接纳入复核
            if (AnnotatedElementUtils.hasAnnotation(method, SaCheckPermission.class)) {
                return true;
            }
            // 检查泛型返回类型是否包含 LoginResultVO 或已登记的受控字段模型（兼容未加注解的测试读取端点）
            FieldAccess access = resolveFieldAccess();
            return containsControlledReadType(returnType.getGenericParameterType(), access);
        }

        /**
         * 在审计摘要、响应加密和序列化写流之前复核当前会话令牌与代次。
         *
         * 执行流程：步骤一 -> 若响应体为失败的 ResponseDTO 则直接透传保留原错误 ->
         * 步骤二 -> 调用 RequestUtil.verifyCurrentSession 执行实时令牌与代次复核（失败抛 30007/30038 中止输出） ->
         * 步骤三 -> 复核通过时原样返回响应体。
         *
         * @param body                  待输出响应体
         * @param returnType            控制器返回类型元数据
         * @param selectedContentType   响应媒体类型
         * @param selectedConverterType 选中的消息转换器
         * @param request               HTTP 请求
         * @param response              HTTP 响应
         * @return 原样响应体
         */
        @Override
        public Object beforeBodyWrite(Object body,
                                      MethodParameter returnType,
                                      MediaType selectedContentType,
                                      Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                      ServerHttpRequest request,
                                      ServerHttpResponse response) {
            // 业务本身已返回失败响应时不覆盖原业务错误码
            if (body instanceof ResponseDTO<?> dto && !Boolean.TRUE.equals(dto.getOk())) {
                return body;
            }
            // 在审计、加密与写出前复核当前请求令牌和代次，失效或跨代将抛 30007/30038 丢弃本次读结果
            RequestUtil.verifyCurrentSession();
            return body;
        }

        /**
         * 判断控制器方法是否为纯 GET 读取映射。
         *
         * 执行流程：步骤一 -> 存在 @GetMapping 直接返回 true ->
         * 步骤二 -> 存在 @RequestMapping 时仅当显式包含 GET 且不包含任何写方法时返回 true。
         *
         * @param method 控制器方法
         * @return 纯 GET 端点返回 {@code true}
         */
        private boolean isReadOnlyGetEndpoint(Method method) {
            if (AnnotatedElementUtils.hasAnnotation(method, GetMapping.class)) {
                return true;
            }
            RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
            if (mapping == null || mapping.method().length == 0) {
                return false;
            }
            boolean hasGet = false;
            for (RequestMethod httpMethod : mapping.method()) {
                if (httpMethod == RequestMethod.GET) {
                    hasGet = true;
                } else {
                    return false;
                }
            }
            return hasGet;
        }

        /**
         * 递归检查泛型返回类型是否包含 LoginResultVO 或已登记的受控字段模型。
         *
         * 执行流程：步骤一 -> 原始类直接比对 LoginResultVO 与 FieldAccess.isRegistered ->
         * 步骤二 -> 对 ResponseDTO、PageResult、集合、Optional、数组及通配符递归展开类型实参。
         *
         * @param type   待检查的反射类型
         * @param access 当前生效字段注册表，可为空
         * @return 包含受控读取类型返回 {@code true}
         */
        private boolean containsControlledReadType(Type type, FieldAccess access) {
            if (type == null) {
                return false;
            }
            if (type instanceof Class<?> clazz) {
                if (clazz.isArray()) {
                    return containsControlledReadType(clazz.getComponentType(), access);
                }
                if (LoginResultVO.class.isAssignableFrom(clazz)) {
                    return true;
                }
                return access != null && access.isRegistered(clazz);
            }
            if (type instanceof ParameterizedType parameterized) {
                Type rawType = parameterized.getRawType();
                if (rawType instanceof Class<?> rawClass) {
                    if (LoginResultVO.class.isAssignableFrom(rawClass)
                            || (access != null && access.isRegistered(rawClass))) {
                        return true;
                    }
                    if (ResponseDTO.class.isAssignableFrom(rawClass)
                            || PageResult.class.isAssignableFrom(rawClass)
                            || Collection.class.isAssignableFrom(rawClass)
                            || Optional.class.isAssignableFrom(rawClass)) {
                        for (Type arg : parameterized.getActualTypeArguments()) {
                            if (containsControlledReadType(arg, access)) {
                                return true;
                            }
                        }
                    }
                }
                return false;
            }
            if (type instanceof GenericArrayType arrayType) {
                return containsControlledReadType(arrayType.getGenericComponentType(), access);
            }
            if (type instanceof WildcardType wildcard) {
                for (Type upper : wildcard.getUpperBounds()) {
                    if (containsControlledReadType(upper, access)) {
                        return true;
                    }
                }
            }
            return false;
        }

        /**
         * 解析当前生效的字段注册表实例。
         *
         * 执行流程：步骤一 -> 优先返回显式实例 -> 步骤二 -> 读取容器 Bean 或回退 FieldAccess.current()。
         *
         * @return 当前字段注册表，可为空
         */
        private FieldAccess resolveFieldAccess() {
            if (explicitFieldAccess != null) {
                return explicitFieldAccess;
            }
            FieldAccess provided = fieldAccessProvider == null ? null : fieldAccessProvider.getIfAvailable();
            return provided != null ? provided : FieldAccess.current();
        }
    }
}
