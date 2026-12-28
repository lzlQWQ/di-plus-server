package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.product.item.controller.admin.ProductItemController;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemImporter;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.system.design.PageDesignDao.Event;
import com.diluxue.diplus.boot.module.system.design.PageDesignDao.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 用隔离的事件存储和真实本机接收端验证页面通知，不读取或修改环境中的目标。
 *
 * @author Codex
 * @since 2026/12/25
 */
class PageNotificationsTest {
    /** 测试布局仅发布修改联动和独立按钮，均指向同一预置别名。 */
    private static final Page PAGE = new Page("productItem", 4, """
            {"fields":[],"actions":[
              {"trigger":"update","label":"修改后通知","target":"local"},
              {"trigger":"manual","label":"独立通知","target":"local"}]}
            """);
    /** 每个测试单独模拟事件表，禁止触及共享开发库。 */
    private final PageDesignDao dao = mock(PageDesignDao.class);
    /** 固定事件编号，便于比对从入队到接收端的请求号。 */
    private final SnowflakeIdGenerator ids = mock(SnowflakeIdGenerator.class);

    /** 绑定操作者 -> 提供已发布版本及入队结果 -> 分配测试事件号。 */
    @BeforeEach
    void setUp() {
        // 模拟普通操作者，避免超级管理员跳过权限判断。
        var user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(17L);
        RequestUtil.setRequestUser(user);
        // 当前读与请求内布局使用同一份已发布配置。
        when(dao.current(PAGE.resource())).thenReturn(PAGE);
        when(dao.pages()).thenReturn(List.of(PAGE));
        // 队列写入成功时保留操作者，事件号使用超过 JS 安全整数范围的值。
        when(dao.enqueue(any(), eq(17L))).thenReturn(1);
        when(ids.nextLongId()).thenReturn(9007199254740993L, 9007199254740994L);
    }

    /** 释放模拟会话 -> 清除线程绑定，避免影响后续权限测试。 */
    @AfterEach
    void clearSession() {
        // 同时移除人员、授权缓存和会话复核回调。
        RequestUtil.remove();
    }

    /**
     * 设置有效授权 -> 重置当前请求的权限快照。
     * @param codes 仅当前用例持有的操作权限
     */
    private void grant(String... codes) {
        // 复用服务端取权路径，确保变更授权后不沿用旧结果。
        var permissions = new UserPermission();
        permissions.setPermissionList(List.of(codes));
        RequestUtil.setPermissionSource(() -> permissions);
    }

    /**
     * 注入本机目标配置 -> 使用真实通知服务及模拟数据库创建页面服务。
     * @param notifications 测试投递器
     * @return 与事件表共享同一模拟 DAO 的页面服务
     */
    private PageDesignService service(PageNotifications notifications) {
        // 无业务字段值参与此路径，不需要实际的字段授权库。
        return new PageDesignService(dao, mock(FieldAccess.class), ids, notifications);
    }

    /**
     * 启动本机接收端 -> 触发修改与独立事件 -> 两轮领取 -> 检查载荷及去重 -> 释放端口。
     * @throws IOException 本机接收端启动或请求解析失败
     */
    @Test
    void deliversOnlyPublishedActionsOnceAndNeverFollowsRedirects() throws IOException {
        // 只绑定环回网卡，端口由操作系统分配，测试不读取实际环境配置。
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        // 保存接收到的请求以便在测试线程断言，不在处理线程内吞掉断言异常。
        var received = new ConcurrentLinkedQueue<String>();
        server.createContext("/", exchange -> {
            // 第一个事件确认接收，第二个事件返回本机重定向以核对禁止转发。
            try (exchange) {
                // 记录协议字段及原始正文，便于验证仅发送契约声明的内容。
                received.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath()
                        + " " + exchange.getRequestHeaders().getFirst("X-Request-Id") + " "
                        + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                // 转发到同一接收端的另一条路径也必须被禁止。
                exchange.getResponseHeaders().set("Location", "/redirect");
                exchange.sendResponseHeaders(received.size() == 2 ? 307 : 204, -1);
            }
        });
        // 启动接收端后才构造仅本次测试可用的目标别名。
        server.start();
        try {
            // 限定接收路径，禁止调用方自带目标地址。
            var env = new MockEnvironment().withProperty("diplus.page-hooks.local",
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/receive");
            var notifications = new PageNotifications(dao, ids, env);
            var design = service(notifications);
            // 使用普通账号验证成功联动、记录去重与独立调用的区别。
            grant("product:item:query", "product:item:webhook", "product:item:update");
            design.notifySuccess("productItem", "create", List.of(8L));
            design.notifySuccess("productItem", "update", List.of(8L, 7L, 8L));
            design.manual("productItem", 9L, 4);
            // 未绑定的动作不创建事件，两个成功入队事件均应归属同一操作者。
            var update = new Event(9007199254740993L, "productItem", "update", "local", "8,7");
            var manual = new Event(9007199254740994L, "productItem", "manual", "local", "9");
            verify(dao).enqueue(update, 17L);
            verify(dao).enqueue(manual, 17L);
            verify(dao, times(2)).enqueue(any(), any());
            assertTrue(received.isEmpty());
            // 两轮查询看到同批事件，模拟其他实例抢占或并发扫描后的旧结果。
            when(dao.pending()).thenReturn(List.of(update, manual));
            when(dao.transition(anyLong(), eq("PENDING"), eq("SENDING"))).thenReturn(1, 1, 0, 0);
            notifications.dispatch();
            notifications.dispatch();
            // 只在真实接收端确认后记录状态，不跟随 307、不重发。
            verify(dao).transition(update.id(), "SENDING", "HTTP_204");
            verify(dao).transition(manual.id(), "SENDING", "HTTP_307");
            assertEquals(2, received.size());
            // 精确核对请求号、字符串主键、动作和完整载荷，避免泄漏业务字段。
            var json = new ObjectMapper();
            for (var event : List.of(update, manual)) {
                // 每条消息最多分为方法、路径、请求号和 JSON 四段。
                var parts = received.remove().split(" ", 4);
                assertEquals("POST", parts[0]);
                assertEquals("/receive", parts[1]);
                assertEquals(event.id().toString(), parts[2]);
                assertEquals(json.readTree("""
                        {"eventId":"%s","resource":"productItem","action":"%s","recordIds":%s}
                        """.formatted(event.id(), event.action(), event == update ? "[\"8\",\"7\"]" : "[\"9\"]")),
                        json.readTree(parts[3]));
            }
        } finally {
            // 即使校验失败也立即停止本机服务。
            server.stop(0);
        }
    }

    /** 缺少操作权限或版本过期时拒绝独立调用 -> 会话失效后联动和独立调用均不入队。 */
    @Test
    void checksBothGrantsRevisionAndCurrentSession() {
        // 只触发入队前校验，永不启动外部投递。
        var env = new MockEnvironment().withProperty("diplus.page-hooks.local", "http://127.0.0.1/unused");
        var design = service(new PageNotifications(dao, ids, env));
        // 其他档案的调用权限和设计权限均不能代替款号调用权。
        grant("product:item:query", "material:item:webhook", "design:productItem:buttons");
        assertTrue(design.schema("productItem").buttons().isEmpty());
        assertThrows(BusinessException.class, () -> design.manual("productItem", 9L, 4));
        design.notifySuccess("productItem", "update", List.of(9L));
        // 独立调用还必须具有原档案查询权并匹配有效版本。
        grant("product:item:webhook");
        assertThrows(BusinessException.class, () -> design.manual("productItem", 9L, 4));
        grant("product:item:query", "product:item:webhook", "product:item:update");
        assertEquals(List.of("独立通知"), design.schema("productItem").buttons());
        assertThrows(BusinessException.class, () -> design.manual("productItem", 9L, 3));
        // 模拟业务完成后权限被撤销，联动失败不得将主业务误报为失败。
        RequestUtil.setSessionVerifier(() -> { throw new IllegalStateException("模拟会话失效"); });
        assertThrows(IllegalStateException.class, () -> design.manual("productItem", 9L, 4));
        assertDoesNotThrow(() -> design.notifySuccess("productItem", "update", List.of(9L)));
        verify(dao, never()).enqueue(any(), any());
    }

    /** 业务写入失败或记录不可见 -> 控制器中断 -> 不调用通知服务。 */
    @Test
    void controllerRequiresSuccessfulWriteAndVisibleRecord() {
        // 通过实际控制器验证业务与通知的调用顺序，业务服务和导入器均不接数据库。
        var products = mock(ProductItemService.class);
        var design = mock(PageDesignService.class);
        var controller = new ProductItemController(products, mock(ProductItemImporter.class));
        ReflectionTestUtils.setField(controller, "pageDesign", design);
        // 模拟主档事务失败，原异常应传回，不能追加成功事件。
        var input = new ProductItemAddDTO();
        when(products.create(input)).thenThrow(new IllegalStateException("模拟事务回滚"));
        assertThrows(IllegalStateException.class, () -> controller.create(input));
        // 即使按钮可见，记录范围检查失败也不得进入独立发送。
        when(products.queryDetail(9L, null)).thenThrow(new IllegalStateException("模拟记录不可见"));
        assertThrows(IllegalStateException.class, () -> controller.sendNotification(9L, 4));
        verifyNoInteractions(design);
    }

    /** 执行流程：保留用户操作权但撤销应用别名路由 -> 自动动作被跳过，手动动作拒绝，均不入队。 */
    @Test
    void legacyOpenActionsCheckTheAliasRoute() {
        // 配置本地别名，测试只检查入队，不执行任何网络请求。
        var env = new MockEnvironment().withProperty("diplus.page-hooks.local", "http://127.0.0.1/unused");
        var design = service(new PageNotifications(dao, ids, env));
        grant("product:item:query", "product:item:update", "product:item:webhook");
        // 保留当前代办身份，仅阻断应用的独立通知路由。
        RequestUtil.setOpenAccount(5L);
        RequestUtil.setOpenRouteVerifier(key -> {
            assertEquals("POST /openapi/product/item/{id}/webhook", key);
            throw new BusinessException("应用未获得通知操作");
        });
        // 业务已提交后的动作不影响原业务，手动调用返回权限错误。
        design.notifySuccess("productItem", "update", List.of(8L));
        assertThrows(BusinessException.class, () -> design.manual("productItem", 9L, 4));
        verify(dao, never()).enqueue(any(), any());
    }

    /** 旧布局有联动 -> 新版本解绑 -> 不得使用旧绑定，也不能借成功通知触发独立按钮。 */
    @Test
    void respectsUnpublishedBindingAndSeparatesManualAction() {
        // 本机别名只用于入队检查，不执行轮询。
        var env = new MockEnvironment().withProperty("diplus.page-hooks.local", "http://127.0.0.1/unused");
        var design = service(new PageNotifications(dao, ids, env));
        grant("product:item:query", "product:item:update", "product:item:webhook");
        // 独立动作不能走跳过记录可见性和版本校验的入口。
        design.notifySuccess("productItem", "manual", List.of(9L));
        // 模拟业务提交期间管理员撤销绑定，先前的请求布局不再有效。
        when(dao.current("productItem")).thenReturn(new Page("productItem", 5, "{\"fields\":[],\"actions\":[]}"));
        design.notifySuccess("productItem", "update", List.of(9L));
        assertThrows(BusinessException.class, () -> design.manual("productItem", 9L, 5));
        verify(dao, never()).enqueue(any(), any());
    }

    /** 移除全部地址 -> 拒绝独立发送 -> 回收已领取超时事件 -> 标记待处理事件缺少配置。 */
    @Test
    void retiresPendingEventsEvenAfterLastTargetIsRemoved() {
        // 仅模拟曾经发布过的地址被移除，不创建真实接收端。
        var notifications = new PageNotifications(dao, ids, new MockEnvironment());
        var design = service(notifications);
        grant("product:item:query", "product:item:webhook");
        assertTrue(design.schema("productItem").buttons().isEmpty());
        assertThrows(BusinessException.class, () -> design.manual("productItem", 9L, 4));
        verify(dao, never()).enqueue(any(), any());
        // 下线前的待处理事件必须取得终态，不能在以后重新配置目标时意外重放。
        when(dao.pending()).thenReturn(List.of(new Event(23L, "productItem", "update", "local", "9")));
        when(dao.transition(23L, "PENDING", "SENDING")).thenReturn(1);
        notifications.dispatch();
        verify(dao).expire();
        verify(dao).transition(23L, "SENDING", "NOT_CONFIGURED");
    }

    /** 检查非回环明文地址、带身份信息或片段的地址 -> 不合规目标均拒绝装载。 */
    @Test
    void rejectsUnapprovedDestinations() {
        // 配置阶段校验，不进行 DNS 解析和网络连接。
        for (var uri : List.of("http://example.invalid/hook", "https://user@example.invalid/",
                "https://example.invalid/#x", "file:///callback")) {
            // 使用独立的模拟配置，拒绝不受支持的地址格式。
            var env = new MockEnvironment().withProperty("diplus.page-hooks.local", uri);
            assertThrows(IllegalArgumentException.class, () -> new PageNotifications(dao, ids, env));
        }
    }
}
