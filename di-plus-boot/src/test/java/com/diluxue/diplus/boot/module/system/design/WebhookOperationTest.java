package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.excelimport.domain.vo.ExcelImportResultVO;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.boot.module.business.srm.profile.controller.admin.ProfileController;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileAdmissionDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.review.domain.vo.SrmReviewVO;
import com.diluxue.diplus.boot.module.system.openapi.OpenRoutes;
import com.diluxue.diplus.boot.module.system.openapi.WebhookOperations;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 使用真实供方准入映射和模拟发件箱，严禁创建网络连接或访问数据库。 */
class WebhookOperationTest {
    /** 对应供方准入正式开放入口。 */
    private static final String KEY = "POST /openapi/srm/profile/admissions";
    /** 管理端请求路径。 */
    private static final String PATH = "/admin/srm/profile/admissions";
    /** 配置索引独立于中文标题。 */
    private final String resource = WebhookOperations.resource(KEY);
    /** 模拟认证后的 HTTP 请求和响应。 */
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", PATH);
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    /** 模拟控制器返回点，路由和业务签名使用真实定义。 */
    private final JoinPoint point = mock(JoinPoint.class);
    /** 只读模拟事件传输内容。 */
    private final ObjectMapper json = new ObjectMapper();
    /** 模拟唯一可用的业务订阅。 */
    private final WebhookDao.Config target = new WebhookDao.Config(2L, resource, "分类", "名称", "sealed", false, 1);
    private final WebhookDao dao = mock(WebhookDao.class);
    private final WebhookTransport transport = mock(WebhookTransport.class);
    private final RedisService redis = mock(RedisService.class);
    private final SnowflakeIdGenerator ids = mock(SnowflakeIdGenerator.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final WebhookService hooks = new WebhookService(redis, dao, transport, null, null, null, null, null, null, fields, ids);
    /** 真实写入回调切面。 */
    private WebhookOperationAdvice advice;

    /** 注册实际 MVC 处理器和会话，只在本测试作用域生效。 */
    @BeforeEach
    void prepare() throws Exception {
        // 注册实际供方准入方法，经开放目录自动展开管理端入口。
        var handler = new HandlerMethod(mock(ProfileController.class), "createAdmission", ProfileAdmissionDTO.class);
        var mapping = mock(RequestMappingHandlerMapping.class);
        when(mapping.getHandlerMethods()).thenReturn(Map.of(
                RequestMappingInfo.paths(PATH).methods(RequestMethod.POST).build(), handler));
        var routes = new OpenRoutes(mapping);
        routes.afterSingletonsInstantiated();
        var operations = new WebhookOperations(routes);
        ReflectionTestUtils.setField(hooks, "operations", operations);
        advice = new WebhookOperationAdvice(operations, hooks);
        // 设置签名和 MVC 匹配属性，避免将测试简化为直接调用入队。
        var signature = mock(MethodSignature.class);
        when(point.getSignature()).thenReturn(signature);
        when(signature.getMethod()).thenReturn(handler.getMethod());
        when(point.getArgs()).thenReturn(new Object[]{new ProfileAdmissionDTO()});
        request.setAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE, handler);
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, PATH);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request, response));
        // 模拟本地管理员和应用账号的身份代次。
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(3L);
        when(user.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(user);
        when(ids.nextLongId()).thenReturn(9L);
        when(redis.getOrInitLoginGeneration(anyLong())).thenReturn("same");
        when(dao.applicationVersion(5L)).thenReturn(17);
        when(dao.subscriptions(resource)).thenReturn(List.of(target));
        when(transport.keyId()).thenReturn("local");
        when(transport.seal(eq("event:9"), any())).thenReturn("cipher");
        configure(false);
    }

    /** 配置模拟接收方，绝不通过真实网络投递。 */
    private void configure(boolean external) throws Exception {
        // 地址及人员信息不应出现在投递正文。
        var secret = new WebhookService.Secret("https://receiver.invalid", Map.of(), List.of(), KEY, external);
        when(transport.open("config:2", "sealed")).thenReturn(json.writeValueAsBytes(secret));
    }

    /** 避免本测试身份、请求、应用验证回调影响后续测试。 */
    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
        RequestUtil.remove();
    }

    /** 成功后仅发一次固定元数据，发件箱不存业务正文、地址和人员。 */
    @Test
    void admissionPublishesOnlyMetadataAndUsesExistingQueue() throws Exception {
        // 无需页面发布记录或字段回读。原 MVC 模板始终保持不变。
        advice.success(point, ResponseDTO.ok("1234"));
        assertEquals(PATH, request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE));
        var queued = ArgumentCaptor.forClass(WebhookDao.Event.class);
        verify(dao).enqueue(queued.capture());
        var event = queued.getValue();
        assertEquals("PENDING", event.result());
        assertEquals("cipher", event.envelope());
        assertEquals(0, event.revision());
        // 解读交给模拟密封器的输入，验证唯一的正文结构。
        var sealed = ArgumentCaptor.forClass(byte[].class);
        verify(transport).seal(eq("event:9"), sealed.capture());
        var body = json.readTree(sealed.getValue()).get("body").binaryValue();
        var notice = json.readValue(body, WebhookService.Notice.class);
        assertEquals(4, json.readTree(body).size());
        assertEquals(KEY, notice.operation());
        assertEquals(List.of("1234"), notice.ids());
        assertEquals(event.requestId(), notice.requestId());
        // 传统队列验证身份后调用模拟传输器，接收方失败保留摘要，下一轮不能重复领取。
        when(dao.pending("local")).thenReturn(List.of(9L));
        when(dao.claim(9L)).thenReturn(1, 0);
        when(dao.event(9L)).thenReturn(event);
        when(dao.get(2L)).thenReturn(target);
        when(transport.open("event:9", "cipher")).thenReturn(sealed.getValue());
        when(transport.post(any(), any(), any(), any())).thenReturn("HTTP_503");
        hooks.dispatch();
        hooks.dispatch();
        verify(dao).finish(9L, "HTTP_503");
        verify(transport).post(eq("https://receiver.invalid"), eq(Map.of()), eq(event.requestId()), eq(body));
    }

    /** 开放来源需应用和订阅双方明确允许。回写、同源版本重放和已发事件不得再入队。 */
    @Test
    void openOriginAndReplayCannotRebroadcast() throws Exception {
        // 显式开放入口与会话绑定，目标路由复核沿用网关。
        RequestUtil.setOpenAccount(5L);
        RequestUtil.setOpenRouteVerifier(key -> assertEquals(KEY, key));
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, KEY.substring(5));
        advice.success(point, ResponseDTO.ok("1234"));
        verify(dao, never()).subscriptions(anyString());
        request.addHeader("X-Webhook-Notify", "1");
        advice.success(point, ResponseDTO.ok("1234"));
        verify(dao, never()).enqueue(any());
        configure(true);
        // 目标主动回写及重复返回既有协议数据均不产生新事件。
        request.addHeader("X-Webhook-Origin", "original");
        advice.success(point, ResponseDTO.ok("1234"));
        request.removeHeader("X-Webhook-Origin");
        String issued = "405b9803-3448-45c7-92d9-db7757ab6598";
        request.addHeader("X-Request-Id", issued);
        when(dao.issued(issued)).thenReturn(true);
        advice.success(point, ResponseDTO.ok("1234"));
        request.removeHeader("X-Request-Id");
        request.setAttribute(WebhookOperationAdvice.REPLAYED, true);
        advice.success(point, ResponseDTO.ok("1234"));
        request.removeAttribute(WebhookOperationAdvice.REPLAYED);
        response.setHeader("X-Source-Replayed", "true");
        advice.success(point, ResponseDTO.ok("1234"));
        verify(dao, never()).enqueue(any());
        // 首次正式提交且双向开启，允许入队。
        response.setHeader("X-Source-Replayed", "false");
        advice.success(point, ResponseDTO.ok("1234"));
        verify(dao).enqueue(argThat(event -> "PENDING".equals(event.result())));
    }

    /** 无变化、导入未保存、评分全失败、控制器不匹配和未授权均不触发。 */
    @Test
    void noOpAndFailedRowsNeverBecomeNotifications() throws Exception {
        // 业务试算和失败结果不能当作主键。
        var method = ProfileController.class.getMethod("createAdmission", ProfileAdmissionDTO.class);
        var imported = new ExcelImportResultVO<>();
        imported.setSavedCount(0);
        assertFalse(WebhookOperationAdvice.committed(method, new Object[0], imported));
        assertFalse(WebhookOperationAdvice.committed(method, new Object[0], 0));
        var failed = new SrmReviewVO.Result(2L, false, "错误");
        assertFalse(WebhookOperationAdvice.committed(method, new Object[0], List.of(failed)));
        assertEquals(List.of("3"), WebhookOperationAdvice.records(method, new Object[0],
                List.of(failed, new SrmReviewVO.Result(3L, true, "成功"))));
        assertTrue(WebhookOperationAdvice.records(method, new Object[0], "凭证").isEmpty());
        // 仅绑定在实际请求体的修改主键可用，不能泄露审批意见。
        var input = new ProfileUpdateDTO();
        input.setId(79L);
        input.setOpinion("仅限内部");
        var update = ProfileController.class.getMethod("updateDecision", ProfileUpdateDTO.class);
        assertEquals(List.of("79"), WebhookOperationAdvice.records(update, new Object[]{input}, null));
        advice.success(point, ResponseDTO.ok());
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/admin/srm/profile/changes");
        advice.success(point, ResponseDTO.ok("1234"));
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, PATH);
        RequestUtil.remove();
        advice.success(point, ResponseDTO.ok("1234"));
        verify(dao, never()).enqueue(any());
    }

    /** 目录与保存、启停和投递均要复核当前权限，停用不要求额外的绑定权限。 */
    @Test
    void managementAndDeliveryHonorIndependentPermissions() {
        // 模拟普通管理员仅有管理权限，无供方准入权限时目录不可见。
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(3L);
        RequestUtil.setRequestUser(user);
        var rights = new UserPermission();
        RequestUtil.setPermissionSource(() -> rights);
        rights.setPermissionList(List.of("system:webhook:query", "system:webhook:bind"));
        when(fields.canView("systemWebhook", "ext_mapping")).thenReturn(true);
        when(dao.list(null)).thenReturn(List.of(target));
        assertTrue(hooks.operations(false).isEmpty());
        // 有业务权限但无绑定权限可查看、停用，不可启用或新增，不能触发发送。
        rights.setPermissionList(List.of("srm:profile:admit", "system:webhook:query", "system:webhook:add", "system:webhook:status"));
        assertFalse(hooks.operations(true).getFirst().bind());
        var input = new WebhookService.Input(0, resource, "分类", "名称", null, null, List.of(), true);
        assertThrows(BusinessException.class, () -> hooks.save(null, input));
        when(dao.get(2L)).thenReturn(target);
        assertThrows(BusinessException.class, () -> hooks.status(2L, new WebhookService.Status(1, false)));
        when(dao.status(2L, 1, true, 3L)).thenReturn(1);
        hooks.status(2L, new WebhookService.Status(1, true));
        verify(dao).status(2L, 1, true, 3L);
        advice.success(point, ResponseDTO.ok("1234"));
        verify(dao, never()).subscriptions(any());
        // 获得绑定权后如缺失映射查看权，仍不得编辑订阅。
        rights.setPermissionList(List.of("srm:profile:admit", "system:webhook:query", "system:webhook:bind"));
        assertTrue(hooks.operations(false).getFirst().bind());
        when(fields.canView("systemWebhook", "ext_mapping")).thenReturn(false);
        assertFalse(hooks.operations(false).getFirst().bind());
    }
}
