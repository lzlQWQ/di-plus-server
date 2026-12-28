package com.diluxue.diplus.boot.interceptor;

import cn.dev33.satoken.exception.SaTokenException;
import cn.dev33.satoken.stp.StpLogic;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.util.ResponseUtil;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import com.diluxue.diplus.base.module.support.audit.event.AuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.ErrorAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.OperateAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.audit.web.AuditErrorMarker;
import com.diluxue.diplus.base.module.support.audit.web.AuditHttpFilter;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.login.service.LoginService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * 真实过滤器与鉴权拦截器串联，验证控制器执行前的拒绝不被 HTTP 200 掩盖。
 *
 * @author Codex
 * @since 2026/12/28
 */
class AuthInterceptorAuditTest {

    /**
     * 执行流程：仅提供匹配的处理器元数据 -> 如果拦截器放行并意外调用，测试失败。
     */
    public void protectedEndpoint() {
        // 任何业务执行都违反前置拒绝约束。
        throw new AssertionError("鉴权未通过时不能进入业务");
    }

    /**
     * 执行流程：固定已认证员工 -> 模拟权限不足、换代冲突或令牌撤销 ->
     * 经真实拦截器写出错误 -> 对照请求标识、响应码、成功标记及错误分类。
     * @param method 请求方法
     * @param code 拒绝业务码
     * @param category 预期错误类型
     * @throws Exception 过滤器执行或 JSON 读取失败时中止
     */
    @ParameterizedTest
    @CsvSource({"GET,30005,3", "PUT,30005,3", "PUT,30007,2", "GET,30038,4"})
    void rejectedBeforeController(String method, int code, int category) throws Exception {
        // 使用同一套兼容编码器核对写给客户端及写入审计的摘要。
        var mapper = new LegacyJsonConfig().legacyJsonMapper();
        // 捕获统一过滤器的所有事件，检查没有虚构数据变更。
        List<AuditEventCommand> events = new ArrayList<>();
        // 无异步、无数据库，投递目标仅为内存列表。
        var filter = new AuditHttpFilter(null, events::add, new AuditContentSanitizer(mapper), new JsonUtil(mapper));
        // 直接写入 HTTP 响应的路径不会触发 ResponseBodyAdvice。
        var interceptor = new AuthInterceptor();
        // 替换真实会话依赖，保留身份进入请求上下文后的路径。
        var login = mock(LoginService.class);
        ReflectionTestUtils.setField(interceptor, "loginService", login);
        ReflectionTestUtils.setField(interceptor, "responseUtil", new ResponseUtil(mapper));
        // 固定真实路径，不调用实际自动化控制器。
        var request = new MockHttpServletRequest(method, "/admin/automation");
        var response = new MockHttpServletResponse();
        // 测试处理器只提供反射信息，校验的拒绝发生在进入业务之前。
        var handler = new HandlerMethod(this, getClass().getMethod("protectedEndpoint"));
        // 提供已确认身份，模拟普通员工被撤权后的请求。
        var user = new AdminRequestUser();
        user.setId(42L);
        user.setUserType(UserTypeEnum.ADMIN_USER);
        user.setAdministratorFlag(false);
        // 身份查找成功之后，鉴权阶段可能产生不同的拒绝码。
        var logic = mock(StpLogic.class);
        when(logic.getLoginIdAsString()).thenReturn("1:42");
        when(login.getLoginUser("1:42", request)).thenReturn(user);
        if (code == UserErrorCode.NO_PERMISSION.getCode()) {
            // 模拟 Sa-Token 进入已认证请求的权限拒绝分支。
            var denied = mock(SaTokenException.class);
            when(denied.getCode()).thenReturn(11041);
            when(login.verifySessionBeforeBusiness()).thenThrow(denied);
        } else if (code == UserErrorCode.LOGIN_STATE_INVALID.getCode()) {
            // 令牌已撤销，拒绝当前业务且不能再重算。
            when(login.verifySessionBeforeBusiness()).thenThrow(new BusinessException(UserErrorCode.LOGIN_STATE_INVALID));
        } else {
            // 连续两次授权代次变化必须拒绝，不能放行。
            when(login.verifySessionBeforeBusiness()).thenReturn(false);
        }
        // 仅限本测试线程的登录逻辑，结束时自动复原。
        try (var admin = mockStatic(StpAdminUtil.class)) {
            admin.when(StpAdminUtil::getLogic).thenReturn(logic);
            // 真实执行过滤器和拦截器，模拟 MVC 在 preHandle 返回 false 后直接终止。
            filter.doFilter(request, response, (req, res) -> {
                try {
                    // 一旦进入控制器即为失败。
                    assertFalse(interceptor.preHandle(request, response, handler));
                } catch (Exception failure) {
                    // 将拦截器异常作为测试失败传播。
                    throw new AssertionError(failure);
                }
            });
        }
        // 请求身份必须释放，客户端仍收到原 HTTP 状态和业务错误码。
        assertNull(RequestUtil.getRequestUser());
        assertEquals(200, response.getStatus());
        assertEquals(code, mapper.readTree(response.getContentAsByteArray()).path("code").asInt());
        // 只发布一条操作和一条错误，不得创建业务变更事件。
        assertEquals(2, events.size());
        var operation = (OperateAuditEventCommand) events.getFirst();
        var error = (ErrorAuditEventCommand) events.getLast();
        // 同一个请求及操作人的拒绝结果在客户端和日志中一致。
        assertEquals(42L, operation.context().getUserId());
        assertEquals(operation.context().getRequestId(), error.context().getRequestId());
        assertEquals(String.valueOf(code), operation.responseCode());
        assertEquals(operation.responseCode(), error.responseCode());
        assertFalse(operation.successFlag());
        assertNotNull(operation.failReason());
        assertEquals(category, error.errorType());
        assertEquals(AuditErrorMarker.WARN, error.errorLevel());
        assertFalse(mapper.readTree(operation.response()).path("ok").asBoolean(true));
    }

    /**
     * 执行流程：分别模拟正常文件流、仅有错误标记、直接写出失败 JSON -> 核对操作状态和错误分类。
     * @throws Exception 过滤器写出失败时中止
     */
    @Test
    void missingSummaryOnlySucceedsForUnmarkedSuccessfulStreams() throws Exception {
        // 与生产使用相同的响应序列化工具。
        var mapper = new LegacyJsonConfig().legacyJsonMapper();
        // 对照正常流式响应、已有标记但未写摘要、下载失败三个分支。
        for (String scenario : List.of("stream", "marked", "download")) {
            // 每次请求独立收集事件，不共用身份或请求标识。
            List<AuditEventCommand> events = new ArrayList<>();
            var filter = new AuditHttpFilter(null, events::add, new AuditContentSanitizer(mapper), new JsonUtil(mapper));
            var request = new MockHttpServletRequest("GET", "/admin/download");
            var response = new MockHttpServletResponse();
            // 模拟 MVC 直接写响应时的当前请求绑定。
            RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
            try {
                // 使用已登录用户确保存在操作日志。
                filter.doFilter(request, response, (req, res) -> {
                    // 绑定审计身份，不注册控制器响应增强器。
                    var state = (AuditRequestState) req.getAttribute(AuditRequestState.ATTRIBUTE);
                    state.setRequestUser(new AdminRequestUser());
                    if ("marked".equals(scenario)) {
                        // 缺少响应摘要时，首次权限标记也必须使操作失败。
                        AuditErrorMarker.mark(request, AuditErrorMarker.AUTHORIZATION, AuditErrorMarker.WARN);
                    } else if ("download".equals(scenario)) {
                        // 下载失败响应中的 data 不得被采集。
                        new ResponseUtil(mapper).write(response, ResponseDTO.errorData(UserErrorCode.NO_PERMISSION, "blocked-payload"));
                    } else {
                        // 正常二进制流不提供 JSON 摘要。
                        response.getOutputStream().write(1);
                    }
                });
            } finally {
                // 隔离测试上下文。
                RequestContextHolder.resetRequestAttributes();
            }
            // 除正常流式响应外，拒绝都应同时生成对应错误记录。
            var operation = (OperateAuditEventCommand) events.getFirst();
            if ("stream".equals(scenario)) {
                assertTrue(operation.successFlag());
                assertEquals(1, events.size());
            } else {
                assertFalse(operation.successFlag());
                assertEquals(2, events.size());
                assertEquals(AuditErrorMarker.AUTHORIZATION, ((ErrorAuditEventCommand) events.getLast()).errorType());
                if ("download".equals(scenario)) {
                    // 下载日志只保留拒绝业务码，不返回正文。
                    assertEquals("30005", operation.responseCode());
                    assertFalse(operation.response().contains("blocked-payload"));
                }
            }
        }
    }
}
