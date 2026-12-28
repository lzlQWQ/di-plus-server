package com.diluxue.diplus.base.module.support.audit.web;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.excelimport.enumeration.ExcelImportStatusEnum;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.config.LegacyJsonConfig;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.event.ErrorAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.event.OperateAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.operatelog.annotation.OperateLog;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 授权变更差异审计、30039 清理失败保留已提交标记及密码顶层响应不入日志测试。
 *
 * @author lzl
 * @since 2026/12/21
 */
class AuthorizationAuditTest {

    /** 模拟共享查询模型，子类的绑定参数须继承原字段的审计限制。 */
    private static class ProtectedQuery {
        /** 银行账号查找条件仅限当次业务查询使用。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String bankNumber;
    }

    /** 模拟带分页参数的具体查询模型。 */
    private static class PageQuery extends ProtectedQuery {
        /** 分页信息应仍可定位请求。 */
        private Integer pageNum;
    }

    /** 仅提供 Spring 处理方法元信息，运行测试时不会调用。 */
    private void queryPage(PageQuery query) {}

    /**
     * 模拟动态筛选与多层表头条件 -> 业务可读取原值 -> 分别验证成功操作和拒绝后的两类日志。
     *
     * @throws Exception 处理方法解析或过滤器执行失败时终止测试
     */
    @Test
    void omitFilterValuesFromOperationAndErrorAudit() throws Exception {
        // 复用真实序列化与脱敏路径，校验进入审计队列的最终参数。
        var mapper = new LegacyJsonConfig().legacyJsonMapper();
        for (boolean rejected : List.of(false, true)) {
            // 成功请求使用真实处理方法，拒绝场景覆盖尚未匹配到 Spring 方法的入口。
            var publisher = mock(AuditEventPublisher.class);
            // 真实过滤器必须在业务链完成后单独清洗审计副本。
            var filter = new AuditHttpFilter(ClientIpResolver.directOnly(), publisher,
                    new AuditContentSanitizer(mapper), new JsonUtil(mapper));
            // 模拟采购进度查询中重复、数组、大小写和嵌套参数。
            var request = new MockHttpServletRequest("GET", "/admin/order/purchase-progress/page");
            request.addParameter("pageNum", "2");
            request.addParameter("extensionFilter", "{\"ext_person\":[\"sensitive\"]}", "sensitive");
            request.addParameter("EXTENSIONFILTER[]", "sensitive");
            request.addParameter("query.extensionFilter[0].term", "sensitive");
            request.addParameter("headerFilters[0].term", "sensitive");
            request.addParameter("HEADERFILTERS[1].term", "sensitive");
            request.addParameter("keyword", "sensitive");
            if (!rejected) {
                // 验证绑定 DTO 上继承的 IGNORE 注解也适用于 GET 参数。
                request.setAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE,
                        new HandlerMethod(this, getClass().getDeclaredMethod("queryPage", PageQuery.class)));
                request.addParameter("bankNumber", "sensitive");
            }
            // HTTP 403 同时发布错误与操作事件，成功请求只发布操作事件。
            var response = new MockHttpServletResponse();
            filter.doFilter(request, response, (req, res) -> {
                // 业务处理必须保留所有查询参数及其原始顺序。
                assertEquals(2, req.getParameterValues("extensionFilter").length);
                // 补充操作人，模拟认证完成。
                var state = (AuditRequestState) req.getAttribute(AuditRequestState.ATTRIBUTE);
                state.setRequestUser(mockOperator(1001L, "管理员甲"));
                if (rejected) {
                    // 入口拒绝也必须清洗参数。
                    response.setStatus(403);
                }
            });
            // 验证业务原始参数未删改，审计队列只保留分页条件。
            assertEquals("sensitive", request.getParameter("keyword"));
            var operation = ArgumentCaptor.forClass(OperateAuditEventCommand.class);
            verify(publisher).publish(operation.capture());
            assertEquals("{\"pageNum\":[\"2\"]}", operation.getValue().param());
            if (rejected) {
                // 错误事件与操作事件必须复用同一份清洗后的请求。
                var error = ArgumentCaptor.forClass(ErrorAuditEventCommand.class);
                verify(publisher).publish(error.capture());
                assertEquals(operation.getValue().param(), error.getValue().param());
            }
        }
    }

    /** 校验失败走失败留存，行级纠错结果仍按原接口返回，审计不保留行内容。 */
    @Test
    void recordOpenImportValidationWithoutChangingClientResponse() {
        var advice = new AuditResponseBodyAdvice(mock(AuditContentSanitizer.class));
        for (var status : ExcelImportStatusEnum.values()) {
            var request = new MockHttpServletRequest("POST","/openapi/basic/transport/imports");
            request.addHeader("X-App-Id","test");
            var state = new AuditRequestState("import",null,null,false,null,null,null,"test");
            request.setAttribute(AuditRequestState.ATTRIBUTE,state);
            var result = new ExcelImportResultVO<>();
            result.setStatus(status);
            var body = ResponseDTO.ok(result);
            var original = advice.beforeBodyWrite(body,null,MediaType.APPLICATION_JSON,
                    MappingJackson2HttpMessageConverter.class,new ServletServerHttpRequest(request),
                    new ServletServerHttpResponse(new MockHttpServletResponse()));
            assertTrue(original == body && body.getOk());
            assertEquals(0,body.getCode());
            assertNull(state.getResponseSummary().dataSummary());
            assertEquals(status == ExcelImportStatusEnum.SUCCESS,state.getResponseSummary().ok());
            assertEquals(status == ExcelImportStatusEnum.SUCCESS ? null : status,
                    request.getAttribute(ExcelImportStatusEnum.class.getName()));
        }
    }

    /**
     * 验证授权差异随原有账号操作一起发布，清晰区分已提交、冲突回滚、无变化与 30039 已提交但清理失败。
     *
     * 执行流程：步骤一 -> 装配真实 AuditHttpFilter 与 AuditContentSanitizer ->
     * 步骤二 -> 场景一：已提交 + 账号操作共存，核对来源、对象、前后值与操作者 ->
     * 步骤三 -> 场景二：无变化不虚构差异、回滚绝不记为生效 ->
     * 步骤四 -> 场景三：30039 清理失败绝不覆盖 committed=true 并保留响应码与失败账号。
     *
     * @throws Exception 过滤器执行失败时抛出
     */
    @Test
    void publishesGrantChangesDistinguishingCommittedRolledBackNoOpAnd30039() throws Exception {
        ObjectMapper legacyMapper = new LegacyJsonConfig().legacyJsonMapper();
        AuditContentSanitizer sanitizer = new AuditContentSanitizer(legacyMapper);
        JsonUtil jsonUtil = new JsonUtil(legacyMapper);
        RequestUser operator = mockOperator(1001L, "管理员甲");

        // 1. 正常提交且与 AccountOperationAudit 共存
        AuditEventPublisher publisher1 = mock(AuditEventPublisher.class);
        AuditHttpFilter filter1 = new AuditHttpFilter(ClientIpResolver.directOnly(), publisher1, sanitizer, jsonUtil);
        MockHttpServletRequest req1 = new MockHttpServletRequest("PUT", "/admin/user/direct-permissions");
        MockHttpServletResponse res1 = new MockHttpServletResponse();
        FilterChain chain1 = (request, response) -> {
            AuditRequestState state = (AuditRequestState) request.getAttribute(AuditRequestState.ATTRIBUTE);
            state.setRequestUser(operator);
            state.setAccountOperation(new AccountOperationAudit(
                    List.of(new AccountOperationAudit.Target(2001L, false, false)),
                    AccountOperationAudit.Result.COMMITTED
            ));
            // 相同值不得虚构差异
            state.recordGrantChange("USER_DIRECT", 2001L, "systemUser.email",
                    Map.of("canView", true, "canEdit", false),
                    Map.of("canView", true, "canEdit", false));
            // 真实授权前后差异
            state.recordGrantChange("USER_DIRECT", 2001L, "systemUser.phone",
                    Map.of("canView", false, "canEdit", false),
                    Map.of("canView", true, "canEdit", false));
            state.finishGrantChanges(true, List.of());
            state.setResponseSummary(new AuditResponseSummary(true, 0, "ok", null, false));
        };
        filter1.doFilter(req1, res1, chain1);

        ArgumentCaptor<OperateAuditEventCommand> opCaptor1 = ArgumentCaptor.forClass(OperateAuditEventCommand.class);
        verify(publisher1).publish(opCaptor1.capture());
        OperateAuditEventCommand op1 = opCaptor1.getValue();
        assertEquals(1001L, op1.context().getUserId());
        assertEquals("0", op1.responseCode());
        assertTrue(op1.successFlag());
        assertTrue(op1.param().contains("\"accountOperation\""));
        assertTrue(op1.param().contains("\"grantChanges\""));
        assertTrue(op1.param().contains("USER_DIRECT"));
        assertTrue(op1.param().contains("systemUser.phone"));
        assertFalse(op1.param().contains("systemUser.email"));
        assertTrue(op1.param().contains("\"committed\":true"));
        assertTrue(op1.param().contains("\"COMMITTED\""));

        // 2. 冲突或异常回滚：即使记录过差异，未提交/回滚绝不记为已生效
        AuditEventPublisher publisher2 = mock(AuditEventPublisher.class);
        AuditHttpFilter filter2 = new AuditHttpFilter(ClientIpResolver.directOnly(), publisher2, sanitizer, jsonUtil);
        MockHttpServletRequest req2 = new MockHttpServletRequest("PUT", "/admin/role/field-permissions");
        MockHttpServletResponse res2 = new MockHttpServletResponse();
        FilterChain chain2 = (request, response) -> {
            AuditRequestState state = (AuditRequestState) request.getAttribute(AuditRequestState.ATTRIBUTE);
            state.setRequestUser(operator);
            state.recordGrantChange("ROLE_FIELD", 301L, "systemUser.phone",
                    Map.of("canView", false, "canEdit", false),
                    Map.of("canView", true, "canEdit", true));
            state.finishGrantChanges(false, List.of());
            state.setResponseSummary(new AuditResponseSummary(
                    false, UserErrorCode.AUTHORIZATION_CONFLICT.getCode(), "原值已变", null, false));
        };
        filter2.doFilter(req2, res2, chain2);

        ArgumentCaptor<OperateAuditEventCommand> opCaptor2 = ArgumentCaptor.forClass(OperateAuditEventCommand.class);
        verify(publisher2).publish(opCaptor2.capture());
        OperateAuditEventCommand op2 = opCaptor2.getValue();
        assertEquals("30038", op2.responseCode());
        assertFalse(op2.successFlag());
        assertTrue(op2.param().contains("\"committed\":false"));
        assertTrue(op2.param().contains("\"ROLLED_BACK\""));

        // 3. 30039 已提交但部分账号清理失败：清理失败绝不覆盖已提交标记，同时记录响应码与去重失败账号
        AuditEventPublisher publisher3 = mock(AuditEventPublisher.class);
        AuditHttpFilter filter3 = new AuditHttpFilter(ClientIpResolver.directOnly(), publisher3, sanitizer, jsonUtil);
        MockHttpServletRequest req3 = new MockHttpServletRequest("PUT", "/admin/role/menu");
        MockHttpServletResponse res3 = new MockHttpServletResponse();
        FilterChain chain3 = (request, response) -> {
            AuditRequestState state = (AuditRequestState) request.getAttribute(AuditRequestState.ATTRIBUTE);
            state.setRequestUser(operator);
            state.recordGrantChange("ROLE_MENU", 301L, "menuIdList", List.of(4L), List.of(4L, 107L));
            state.finishGrantChanges(true, List.of());
            // 随后触发清理失败，即使再次调用且传入 false 也不能覆盖已提交标记
            state.finishGrantChanges(false, List.of(90071992547409931L, 202L, 202L));
            state.setResponseSummary(new AuditResponseSummary(
                    false, UserErrorCode.SESSION_CLEANUP_INCOMPLETE.getCode(), "部分清理失败", null, false));
        };
        filter3.doFilter(req3, res3, chain3);

        ArgumentCaptor<OperateAuditEventCommand> opCaptor3 = ArgumentCaptor.forClass(OperateAuditEventCommand.class);
        verify(publisher3).publish(opCaptor3.capture());
        OperateAuditEventCommand op3 = opCaptor3.getValue();
        assertEquals("30039", op3.responseCode());
        assertEquals(1001L, op3.context().getUserId());
        assertTrue(op3.param().contains("\"committed\":true"));
        assertTrue(op3.param().contains("\"COMMITTED_CLEANUP_INCOMPLETE\""));
        assertTrue(op3.param().contains("90071992547409931"));
        assertTrue(op3.param().contains("202"));

        ArgumentCaptor<ErrorAuditEventCommand> errCaptor3 = ArgumentCaptor.forClass(ErrorAuditEventCommand.class);
        verify(publisher3).publish(errCaptor3.capture());
        assertEquals("30039", errCaptor3.getValue().responseCode());
    }

    /**
     * 验证 @OperateLog(recordResponseData = false) 跳过整个响应 data 摘要，创建与重置的密码均不进入日志。
     *
     * 执行流程：步骤一 -> 分别对标记关闭 recordResponseData 的创建与重置端点执行 AuditResponseBodyAdvice ->
     * 步骤二 -> 断言 dataSummary 为 null 且日志不含测试密码，同时保留 ok/code/msg ->
     * 步骤三 -> 对默认 recordResponseData=true 的普通端点验证仍正常记录响应摘要。
     *
     * @throws Exception 反射读取测试控制器方法失败时抛出
     */
    @Test
    void skipsResponseDataSummaryWhenOperateLogDisablesRecordingForPasswords() throws Exception {
        AuditContentSanitizer sanitizer = new AuditContentSanitizer(new LegacyJsonConfig().legacyJsonMapper());
        AuditResponseBodyAdvice advice = new AuditResponseBodyAdvice(sanitizer);

        // 1. 创建员工（方法级关闭 recordResponseData，覆写类级 @OperateLog）
        Method createMethod = SamplePasswordController.class.getMethod("create");
        AuditRequestState createState = invokeAdvice(advice, createMethod, ResponseDTO.ok("CreatePass#2026!"));
        assertNotNull(createState.getResponseSummary());
        assertTrue(createState.getResponseSummary().ok());
        assertEquals(0, createState.getResponseSummary().code());
        assertNull(createState.getResponseSummary().dataSummary());
        assertFalse(createState.getResponseSummary().truncated());

        // 2. 重置密码（方法级关闭 recordResponseData）
        Method resetMethod = SamplePasswordController.class.getMethod("reset");
        AuditRequestState resetState = invokeAdvice(advice, resetMethod, ResponseDTO.ok("ResetPass#9999!"));
        assertNotNull(resetState.getResponseSummary());
        assertTrue(resetState.getResponseSummary().ok());
        assertEquals(0, resetState.getResponseSummary().code());
        assertNull(resetState.getResponseSummary().dataSummary());

        // 3. 普通方法沿用类级默认 recordResponseData=true，保留安全摘要
        Method normalMethod = SamplePasswordController.class.getMethod("normal");
        AuditRequestState normalState = invokeAdvice(advice, normalMethod, ResponseDTO.ok("normal-result"));
        assertNotNull(normalState.getResponseSummary().dataSummary());
        assertTrue(normalState.getResponseSummary().dataSummary().contains("normal-result"));
    }

    /**
     * 调用真实 AuditResponseBodyAdvice.beforeBodyWrite 并返回更新后的请求审计状态。
     *
     * 执行流程：步骤一 -> 构造带 AuditRequestState 的请求与 MethodParameter ->
     * 步骤二 -> 调用 beforeBodyWrite 并返回状态对象供断言。
     *
     * @param advice   待测响应审计增强器
     * @param method   控制器方法
     * @param response 响应体对象
     * @return 更新后的请求审计状态
     */
    private AuditRequestState invokeAdvice(AuditResponseBodyAdvice advice, Method method, ResponseDTO<?> response) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/admin/user");
        AuditRequestState state = new AuditRequestState("req-pwd", null, null, false, null, null, null, "test");
        request.setAttribute(AuditRequestState.ATTRIBUTE, state);
        MethodParameter returnType = new MethodParameter(method, -1);
        advice.beforeBodyWrite(
                response,
                returnType,
                MediaType.APPLICATION_JSON,
                MappingJackson2HttpMessageConverter.class,
                new ServletServerHttpRequest(request),
                new ServletServerHttpResponse(new MockHttpServletResponse())
        );
        return state;
    }

    /**
     * 构造模拟操作者身份对象。
     *
     * 执行流程：步骤一 -> 绑定操作者主键、名称与管理端用户类型并返回。
     *
     * @param userId   操作者主键
     * @param userName 操作者姓名
     * @return 模拟 RequestUser
     */
    private RequestUser mockOperator(Long userId, String userName) {
        RequestUser user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(userId);
        when(user.getUserName()).thenReturn(userName);
        when(user.getUserType()).thenReturn(UserTypeEnum.ADMIN_USER);
        return user;
    }

    /** 演示类级默认开启 @OperateLog、创建与重置密码端点方法级关闭 recordResponseData 的测试控制器。 */
    @OperateLog
    static class SamplePasswordController {

        @OperateLog(recordResponseData = false)
        public ResponseDTO<String> create() {
            return ResponseDTO.ok("CreatePass#2026!");
        }

        @OperateLog(recordResponseData = false)
        public ResponseDTO<String> reset() {
            return ResponseDTO.ok("ResetPass#9999!");
        }

        public ResponseDTO<String> normal() {
            return ResponseDTO.ok("normal-result");
        }
    }
}
