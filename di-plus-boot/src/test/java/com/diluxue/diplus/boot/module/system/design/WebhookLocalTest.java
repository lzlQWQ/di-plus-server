package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.boot.module.business.externalrecord.controller.admin.ExternalRecordController;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.dto.ExternalRecordUpdateDTO;
import com.diluxue.diplus.boot.module.business.externalrecord.domain.entity.ExternalRecordEntity;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordModule;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordService;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordService.LocalEdit;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields;
import com.diluxue.diplus.boot.module.system.openapi.OpenRoutes;
import com.diluxue.diplus.boot.module.system.openapi.WebhookOperations;
import com.diluxue.diplus.boot.module.system.openapi.dao.OpenEndpointDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.SocketTimeoutException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronizationUtils;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 真实 MVC 目录、更正提交标记、授权和队列逻辑，外部 IO 均使用测试替身。 */
class WebhookLocalTest {
    private static final String KIND = "partnerBank";
    private static final String APP = "application-a";
    private static final String PATH = "/admin/external-record/{kind}/local";
    private static final String DETAIL = "GET /openapi/external-record/partnerBank/{id}";
    private static final String LEGACY = DETAIL.replace("/openapi/", "/admin/");
    private static final String KEY = "externalRecord.localEdited." + KIND;
    private static final String RESOURCE = WebhookOperations.localResource(KIND);
    private static final String ADDRESS = "https://receiver.invalid";
    private static final LocalEdit EDIT = new LocalEdit(KIND, 71L, 9, APP, 41L, Set.of("title"));
    private final WebhookDao.Config target = new WebhookDao.Config(2L, RESOURCE, "分类", "订阅", "secret", false, 4);
    private final WebhookDao dao = mock(WebhookDao.class);
    private final WebhookTransport transport = mock(WebhookTransport.class);
    private final OpenEndpointDao endpoints = mock(OpenEndpointDao.class);
    private final UserService users = mock(UserService.class);
    private final LoginManager login = mock(LoginManager.class);
    private final RedisService redis = mock(RedisService.class);
    private final FieldAccess fields = mock(FieldAccess.class);
    private final SnowflakeIdGenerator ids = mock(SnowflakeIdGenerator.class);
    private final ExternalRecordService records = mock(ExternalRecordService.class);
    private final WebhookService hooks = new WebhookService(redis, dao, transport, null, null, null, null, null, null, fields, ids);
    private final ObjectMapper json = new ObjectMapper();
    private final MockHttpServletRequest request = new MockHttpServletRequest("PUT", PATH);
    private final JoinPoint point = mock(JoinPoint.class);
    private final UserPermission rights = new UserPermission();
    private final UserEntity receiver = user(41L, "open:" + APP, false);
    private final UserEntity actor = user(91L, "employee", true);
    private WebhookOperationAdvice advice;
    private WebhookOperations operations;
    private OpenRoutes routes;

    /** 使用实际已办控制器注册管理端详情和本地更正，接收应用与实际操作者分别验权。 */
    @BeforeEach
    void prepare() throws Exception {
        var controller = new ExternalRecordController(records);
        var detail = new HandlerMethod(controller, "queryDetail", String.class, Long.class);
        var local = new HandlerMethod(controller, "updateLocal", String.class, ExternalRecordUpdateDTO.class);
        var mapping = mock(RequestMappingHandlerMapping.class);
        when(mapping.getHandlerMethods()).thenReturn(Map.of(
                RequestMappingInfo.paths("/admin/external-record/{kind}/{id}").methods(RequestMethod.GET).build(), detail,
                RequestMappingInfo.paths(PATH).methods(RequestMethod.PUT).build(), local));
        routes = new OpenRoutes(mapping);
        routes.afterSingletonsInstantiated();
        operations = new WebhookOperations(routes);
        ReflectionTestUtils.setField(hooks, "operations", operations);
        ReflectionTestUtils.setField(hooks, "localAccess",
                new WebhookLocal(dao, endpoints, users, login, redis, mock(DataScopeResolver.class), records));
        advice = new WebhookOperationAdvice(operations, hooks);
        var signature = mock(MethodSignature.class);
        when(point.getSignature()).thenReturn(signature);
        when(signature.getMethod()).thenReturn(local.getMethod());
        when(point.getArgs()).thenReturn(new Object[]{KIND, new ExternalRecordUpdateDTO()});
        request.setAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE, local);
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, PATH);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request, new MockHttpServletResponse()));
        var current = mock(RequestUser.class);
        when(current.getUserId()).thenReturn(actor.getId());
        when(current.getAdministratorFlag()).thenReturn(true);
        RequestUtil.setRequestUser(current);
        when(redis.getOrInitLoginGeneration(anyLong())).thenReturn("current");
        when(users.getById(41L)).thenReturn(receiver);
        when(users.getById(91L)).thenReturn(actor);
        rights.setPermissionList(List.of("system:externalRecord:query", "partner:bank:query"));
        rights.setFieldPermissions(grants("title", "lines", "quantity"));
        when(login.getUserPermission(41L, "current")).thenReturn(rights);
        when(dao.receiver(APP)).thenReturn(new WebhookDao.Receiver(27L, APP, 41L, 17));
        when(dao.receiverRoutes()).thenReturn(List.of(new WebhookDao.ReceiverRoute(DETAIL, APP, "甲应用")));
        when(endpoints.findRoute(27L, DETAIL, LEGACY)).thenReturn(List.of(route(DETAIL, "title")));
        when(records.currentLocalEdit(eq(EDIT), any(), any())).thenReturn(true);
        when(fields.canView(anyString(), anyString())).thenReturn(true);
        when(fields.canEdit(anyString(), anyString())).thenReturn(true);
        when(ids.nextLongId()).thenReturn(81L);
        when(dao.subscriptions(RESOURCE)).thenReturn(List.of(target));
        when(dao.get(2L)).thenReturn(target);
        when(transport.keyId()).thenReturn("test");
        when(transport.open("config:2", "secret")).thenReturn(configuration(APP));
        when(transport.seal(eq("event:81"), any())).thenReturn("sealed");
    }

    /** 每个模拟请求独立，调度逻辑也必须能在无请求的环境下运行。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
        RequestContextHolder.resetRequestAttributes();
    }

    /** 构造正常启用身份。 */
    private static UserEntity user(Long id, String uid, boolean administrator) {
        var result = new UserEntity();
        result.setId(id);
        result.setUserUid(uid);
        result.setDeleted(0);
        result.setDisabledFlag(false);
        result.setAdministratorFlag(administrator);
        return result;
    }

    /** 仅授予指定外部已办查询列。 */
    private static List<UserPermission.FieldGrant> grants(String... keys) {
        return Arrays.stream(keys).map(key -> new UserPermission.FieldGrant("externalRecord", key, true, false)).toList();
    }

    /** 刻意区分空白名单与没有配置字段限制的路由。 */
    private static OpenFields.Endpoint route(String key, String... allowed) {
        var row = new OpenFields.Endpoint();
        row.setRoute(key);
        row.setConfigured(true);
        row.setFieldRules(new OpenFields.FieldRules(List.of(new OpenFields.Scope("externalRecord", List.of(allowed), List.of()))));
        return row;
    }

    /** 配置中包含只供 HTTP 请求使用的头，正文不得包含其值。 */
    private byte[] configuration(String app) throws Exception {
        return json.writeValueAsBytes(new WebhookService.Secret(ADDRESS, Map.of("X-Test", "config-only"), List.of(), KEY, false, app));
    }

    /** 触发生产代码的提交回调，事务自身的提交和回滚另由 ExternalRecordLocalTest 覆盖。 */
    private void commit() {
        var row = new ExternalRecordEntity();
        row.setId(EDIT.id());
        row.setKind(KIND);
        row.setAppId(APP);
        row.setAccountId(41L);
        row.setVersion(8);
        var patch = new ExternalRecordEntity();
        patch.setTitle("本地更正的内容绝不可进入回调");
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            ReflectionTestUtils.invokeMethod(ExternalRecordService.class, "onLocalCommit", row, patch);
            TransactionSynchronizationUtils.triggerAfterCommit();
        } finally {
            TransactionSynchronizationManager.clear();
        }
    }

    /** 严格消费一次真实提交标记，并以实际密封前的快照驱动待投递事件。 */
    private WebhookDao.Event queue() {
        commit();
        advice.success(point, ResponseDTO.ok("71"));
        advice.success(point, ResponseDTO.ok("71"));
        var captured = ArgumentCaptor.forClass(WebhookDao.Event.class);
        verify(dao).enqueue(captured.capture());
        var event = captured.getValue();
        assertEquals("PENDING", event.result());
        assertEquals(91L, event.actor());
        assertEquals(2L, event.hookId());
        assertEquals(4, event.hookVersion());
        var body = ArgumentCaptor.forClass(byte[].class);
        verify(transport).seal(eq("event:81"), body.capture());
        when(transport.open("event:81", "sealed")).thenReturn(body.getValue());
        when(dao.pending("test")).thenReturn(List.of(81L));
        when(dao.claim(81L)).thenReturn(1, 0);
        when(dao.event(81L)).thenReturn(event);
        clear();
        return event;
    }

    /** 所有模块均按正式详情登记，不得把本地写入口暴露到网关或混入旧动作。 */
    @Test
    void allModulesUseAnIndependentEventAndAnExplicitSource() {
        assertEquals(ExternalRecordModule.values().size(), operations.localCatalog().size());
        assertTrue(routes.catalog().stream().allMatch(route -> route.key().startsWith("GET ")));
        assertTrue(operations.catalog().isEmpty());
        operations.localCatalog().forEach((resource, local) -> {
            assertEquals(64, resource.length());
            assertEquals("GET /openapi/external-record/" + local.module().name() + "/{id}", local.detail().key());
            assertNotEquals(WebhookOperations.resource("PUT /openapi/external-record/" + local.module().name()), resource);
        });
        var catalog = hooks.operations(false);
        var local = catalog.stream().filter(item -> KEY.equals(item.key())).findFirst().orElseThrow();
        assertTrue(local.bind());
        assertEquals(List.of(new WebhookService.Destination(APP, "甲应用 · " + APP)), local.recipients());
        assertTrue(catalog.stream().filter(item -> !KEY.equals(item.key())).allMatch(item -> item.recipients().isEmpty()));
        when(fields.canView("openApp", "routes")).thenReturn(false);
        assertTrue(hooks.operations(false).stream().noneMatch(WebhookService.Subscription::bind));
        assertThrows(BusinessException.class, () -> hooks.status(2, new WebhookService.Status(4, false)));
        when(dao.status(2L, 4, true, 91L)).thenReturn(1);
        hooks.status(2, new WebhookService.Status(4, true));
    }

    /** 来源应用明确绑定，禁止原地改变来源或把主动通知开关用于本地更正。 */
    @Test
    void configurationRequiresAnImmutableReceiverAndLiveReadGrant() {
        var absent = new WebhookService.Input(0, RESOURCE, "分类", "名称", ADDRESS, List.of(), List.of(), null, null);
        var mixed = new WebhookService.Input(0, RESOURCE, "分类", "名称", ADDRESS, List.of(), List.of(), true, APP);
        var change = new WebhookService.Input(4, RESOURCE, null, null, null, null, null, null, "application-b");
        assertThrows(BusinessException.class, () -> hooks.save(null, absent));
        assertThrows(BusinessException.class, () -> hooks.save(null, mixed));
        assertThrows(BusinessException.class, () -> hooks.save(2L, change));
        when(dao.status(2L, 4, false, 91L)).thenReturn(1);
        hooks.status(2L, new WebhookService.Status(4, false));
        when(dao.receiver(APP)).thenReturn(null);
        assertThrows(BusinessException.class, () -> hooks.status(2L, new WebhookService.Status(4, false)));
        verify(dao).status(2L, 4, false, 91L);
        verify(dao, never()).add(any(), any());
        verify(dao, never()).update(any(), any());
    }

    /** 新建将事件和唯一公开应用标识密封。详情无应用字段查看权时不得泄露标识。 */
    @Test
    void dedicatedBindingIsSealedAndRedactedOnRead() throws Exception {
        var command = new WebhookService.Input(0, RESOURCE, "分类", "名称", ADDRESS, List.of(), List.of(), null, APP);
        when(transport.seal(eq("config:81"), any())).thenReturn("new-sealed");
        when(dao.add(any(), eq(91L))).thenReturn(1);
        // 使用保留域名，模拟静态 DNS 验证边界，核实保存路径确实要求检查指定地址。
        try (var network = mockStatic(WebhookTransport.class)) {
            assertEquals("81", hooks.save(null, command));
            network.verify(() -> WebhookTransport.validate(ADDRESS));
        }
        var bytes = ArgumentCaptor.forClass(byte[].class);
        verify(transport).seal(eq("config:81"), bytes.capture());
        var secret = json.readValue(bytes.getValue(), WebhookService.Secret.class);
        assertEquals(APP, secret.sourceAppId());
        assertEquals(KEY, secret.operation());
        assertFalse(secret.allowOpen());
        assertTrue(secret.mapping().isEmpty());
        assertEquals(APP, hooks.detail(2L).sourceAppId());
        when(fields.canView("openApp", "appId")).thenReturn(false);
        assertNull(hooks.detail(2L).sourceAppId());
        assertThrows(BusinessException.class, () -> hooks.save(null, command));
    }

    /** 旧授权路径和当前路径取交集，明细组和实际更正列均须可读。 */
    @Test
    void endpointFieldRulesCannotRestoreHiddenColumns() {
        var local = operations.localCatalog().get(RESOURCE);
        assertFalse(WebhookOperations.canReceive(local, rights, List.of(route(DETAIL, "title"), route(LEGACY)), EDIT.fields()));
        assertFalse(WebhookOperations.canReceive(local, rights, List.of(route(DETAIL, "lines")), Set.of("quantity")));
        assertFalse(WebhookOperations.canReceive(local, rights, List.of(route(DETAIL, "quantity")), Set.of("quantity")));
        assertFalse(WebhookOperations.canReceive(local, rights, List.of(route(DETAIL, "docNo")), Set.of("docNo")));
        assertTrue(WebhookOperations.canReceive(local, rights, List.of(route(DETAIL, "lines", "quantity")), Set.of("quantity")));
        var invalid = route(DETAIL, "title");
        invalid.setFieldRules(null);
        assertThrows(BusinessException.class, () -> WebhookOperations.canReceive(local, rights, List.of(invalid), EDIT.fields()));
        // 账户回执仅能更正编号和日期，不能靠固定标题获得订阅资格。
        var receipt = operations.localCatalog().get(WebhookOperations.localResource("partnerSupplierAccount"));
        rights.setPermissionList(receipt.detail().permissions());
        rights.setFieldPermissions(grants("title", "docNo"));
        assertFalse(WebhookOperations.canReceive(receipt, rights, List.of(route(receipt.detail().key(), "title")), null));
        assertTrue(WebhookOperations.canReceive(receipt, rights, List.of(route(receipt.detail().key(), "docNo")), null));
    }

    /** 多个接收配置共存时只有原应用入队，传输正文不包含身份、授权、业务字段或配置。 */
    @Test
    void onlySourceReceivesMetadataWithoutImpersonation() throws Exception {
        var other = new WebhookDao.Config(3L, RESOURCE, "分类", "乙", "other", false, 1);
        when(dao.subscriptions(RESOURCE)).thenReturn(List.of(other, target));
        when(transport.open("config:3", "other")).thenReturn(configuration("application-b"));
        var event = queue();
        when(transport.post(any(), any(), any(), any())).thenReturn("HTTP_202");
        hooks.dispatch();
        hooks.dispatch();
        var bytes = ArgumentCaptor.forClass(byte[].class);
        verify(transport).post(eq(ADDRESS), eq(Map.of("X-Test", "config-only")), eq(event.requestId()), bytes.capture());
        verify(dao).finish(81L, "HTTP_202");
        verify(dao, never()).receiver("application-b");
        var notice = json.readValue(bytes.getValue(), WebhookService.Notice.class);
        assertEquals(4, json.readTree(bytes.getValue()).size());
        assertEquals(KEY, notice.operation());
        assertEquals(List.of("71"), notice.ids());
        assertEquals(event.requestId(), notice.requestId());
        assertNotNull(java.time.Instant.parse(notice.occurredAt()));
        assertNull(RequestUtil.getRequestUser());
        assertNull(RequestUtil.getOpenAccount());
    }

    /** 普通用户具有足够权限时也可触发，发出前撤销实际更正列的编辑权会取消排队事件。 */
    @Test
    void editorNeedsCurrentSendAndFieldPermissions() throws Exception {
        actor.setAdministratorFlag(false);
        var current = mock(RequestUser.class);
        when(current.getUserId()).thenReturn(actor.getId());
        when(current.getAdministratorFlag()).thenReturn(false);
        RequestUtil.setRequestUser(current);
        var sender = new UserPermission();
        sender.setPermissionList(List.of("system:externalRecord:query", "partner:bank:query",
                "system:externalRecord:edit", "system:webhook:send"));
        sender.setFieldPermissions(List.of(new UserPermission.FieldGrant("externalRecord", "title", true, true)));
        RequestUtil.setPermissionSource(() -> sender);
        when(login.getUserPermission(91L, "current")).thenReturn(sender);
        queue();
        sender.setFieldPermissions(grants("title"));
        hooks.dispatch();
        verify(dao).finish(81L, "CANCELLED");
        verify(transport, never()).post(any(), any(), any(), any());
    }

    /** 无更正、错误响应、回放、上游调用和无发送权均不产生新事件。 */
    @Test
    void replayOrMissingCommitDoesNotSend() {
        advice.success(point, ResponseDTO.ok("71"));
        commit();
        advice.success(point, ResponseDTO.ok("72"));
        commit();
        request.setAttribute(WebhookOperationAdvice.REPLAYED, true);
        advice.success(point, ResponseDTO.ok("71"));
        request.removeAttribute(WebhookOperationAdvice.REPLAYED);
        commit();
        RequestUtil.setOpenAccount(41L);
        advice.success(point, ResponseDTO.ok("71"));
        RequestUtil.remove();
        commit();
        advice.success(point, ResponseDTO.ok("71"));
        verify(dao, never()).enqueue(any());
    }

    /** 入队逐项核对权限及记录。不能为其他应用、默认旧配置或回传留下事件。 */
    @ParameterizedTest
    @ValueSource(strings = {"app", "identity", "route", "fields", "account", "status", "sender",
            "permission", "visible", "actor", "other", "legacy", "noSubscription", "origin", "disabled", "hookVersion"})
    void deniedBeforeQueue(String reason) throws Exception {
        revoke(reason);
        commit();
        advice.success(point, ResponseDTO.ok("71"));
        verify(dao, never()).enqueue(any());
    }

    /** 授权、账号代次、应用版本或记录状态在入队后变动，一律取消而非继续发送。 */
    @ParameterizedTest
    @ValueSource(strings = {"app", "identity", "route", "fields", "account", "status", "sender", "permission",
            "visible", "actor", "other", "version", "generation", "actorGeneration", "disabled", "hookVersion"})
    void deniedAfterQueue(String reason) throws Exception {
        queue();
        revoke(reason);
        hooks.dispatch();
        verify(transport, never()).post(any(), any(), any(), any());
        verify(dao).finish(81L, "CANCELLED");
    }

    /** 通过不同的后端状态变化验证真实投递器的二次校验。 */
    private void revoke(String reason) throws Exception {
        switch (reason) {
            case "app" -> when(dao.receiver(APP)).thenReturn(null);
            case "identity" -> receiver.setUserUid("open:someone-else");
            case "route" -> when(endpoints.findRoute(27L, DETAIL, LEGACY)).thenReturn(List.of());
            case "fields" -> when(endpoints.findRoute(27L, DETAIL, LEGACY)).thenReturn(List.of(route(DETAIL)));
            case "account" -> when(dao.receiver(APP)).thenReturn(new WebhookDao.Receiver(27L, APP, 42L, 17));
            case "status" -> receiver.setDisabledFlag(true);
            case "sender" -> actor.setDisabledFlag(true);
            case "permission" -> rights.setPermissionList(List.of("system:externalRecord:query"));
            case "visible" -> when(records.currentLocalEdit(eq(EDIT), any(), any())).thenReturn(false);
            case "actor" -> actor.setAdministratorFlag(false);
            case "other" -> when(transport.open("config:2", "secret")).thenReturn(configuration("application-b"));
            case "legacy" -> when(transport.open("config:2", "secret")).thenReturn(configuration(null));
            case "noSubscription" -> when(dao.subscriptions(RESOURCE)).thenReturn(List.of());
            case "origin" -> request.addHeader("X-Webhook-Origin", "already-sent");
            case "version" -> when(dao.receiver(APP)).thenReturn(new WebhookDao.Receiver(27L, APP, 41L, 18));
            case "generation" -> when(redis.getOrInitLoginGeneration(41L)).thenReturn("renewed");
            case "actorGeneration" -> when(redis.getOrInitLoginGeneration(91L)).thenReturn("renewed");
            case "disabled" -> when(dao.get(2L)).thenReturn(new WebhookDao.Config(2L, RESOURCE, "", "", "secret", true, 4));
            case "hookVersion" -> when(dao.get(2L)).thenReturn(new WebhookDao.Config(2L, RESOURCE, "", "", "secret", false, 5));
            default -> fail("未实现的撤权条件");
        }
    }

    /** 接收方超时后保持一次性投递语义，不重复推送或修改已提交的原单。 */
    @Test
    void timedOutClaimIsNeverSentAgain() throws Exception {
        queue();
        when(transport.post(any(), any(), any(), any())).thenThrow(new SocketTimeoutException());
        hooks.dispatch();
        hooks.dispatch();
        verify(dao).finish(81L, "TIMEOUT");
        verify(transport).post(any(), any(), any(), any());
    }
}
