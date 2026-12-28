package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.config.domain.PageSettings;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportKind;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;
import org.springframework.objenesis.SpringObjenesis;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** 独立 MVC 映射测试，不连接数据库，不执行控制器或调用外部业务。 */
class OpenCatalogTest {
    @Test
    void everyOperationHasAnIsolatedContract() throws Exception {
        try (var context = new StaticWebApplicationContext()) {
            context.setServletContext(new MockServletContext());
            var scan = new ClassPathScanningCandidateComponentProvider(false);
            scan.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
            var instances = new SpringObjenesis();
            for (var candidate : scan.findCandidateComponents("com.diluxue.diplus.boot.module.business")) {
                String name = candidate.getBeanClassName();
                context.getBeanFactory().registerSingleton(name,instances.newInstance(Class.forName(name)));
            }
            context.refresh();
            var mvc = new RequestMappingHandlerMapping();
            mvc.setApplicationContext(context);
            mvc.afterPropertiesSet();
            var routes = new OpenRoutes(mvc);
            routes.afterSingletonsInstantiated();
            var config = mock(ConfigService.class);
            when(config.pageSettings()).thenReturn(new PageSettings(50,List.of(20,50)));
            var docs = new OpenSpecification(routes,config);
            var unique = new HashSet<String>();
            var groups = routes.groups("","");
            assertFalse(groups.isEmpty());
            for (var group : groups) {
                assertFalse(group.category().isBlank());
                var rows = routes.module(group.name(),"","");
                assertEquals(group.count(),rows.size());
                for (var row : rows) {
                    String key = row.key();
                    assertTrue(unique.add(key),key);
                    assertFalse(row.title().isBlank(),key);
                    assertFalse(row.permissions().isEmpty(),key);
                    if (key.equals("POST /openapi/supply/Receipt") || key.equals("PUT /openapi/supply/Receipt")) {
                        assertTrue(row.permissions().containsAll(List.of("supply:receipt:query","supply:receipt:transfer")));
                        assertFalse(row.any());
                        assertFalse(row.allowed(List.of("supply:receipt:query","supply:receipt:add","supply:receipt:update")));
                    }
                    assertTrue(key.contains(" /openapi/"),key);
                    Map<?,?> paths = (Map<?,?>) docs.document(key).get("paths");
                    String[] parts = key.split(" ");
                    assertEquals(Set.of(parts[1]),paths.keySet());
                    Map<?,?> op = (Map<?,?>) ((Map<?,?>)paths.get(parts[1])).get(parts[0].toLowerCase(Locale.ROOT));
                    Map<?,?> request = (Map<?,?>)op.get("x-request-example");
                    assertFalse(request.get("url").toString().contains("{"),key);
                    if (op.containsKey("requestBody")) assertNotEquals(Map.of(),request.get("body"),key);
                    if (request.get("query") instanceof Map<?,?> query && query.containsKey("pageSize")) {
                        assertEquals(50,query.get("pageSize"),key);
                    }
                    if (key.endsWith("/category/parent") && key.contains("/partner/")) {
                        assertEquals(Set.of("id","version","parentId"),((Map<?,?>)request.get("body")).keySet());
                    }
                    if (key.endsWith("/imports") || key.endsWith("/imports/excel")) {
                        var response = (Map<?,?>) op.get("x-response-example");
                        assertEquals("SUCCESS",((Map<?,?>) response.get("data")).get("status"),key);
                    }
                    assertNotNull(op.get("x-response-example"),key);
                }
            }
            assertEquals(routes.catalog().size(),unique.size());
            // 目录枚举只能证明已出现的接口有效，同时逆向核对全部外协入口是否齐全。
            verifyCooperation(routes, docs);
            // 库存有两套动态正则，必须确认真实 MVC 匹配结果与目录权限键一致。
            verifyStock(mvc, routes, docs);
            assertTrue(unique.contains("GET /openapi/basic/warehouse/tree"));
            assertTrue(unique.contains("GET /openapi/basic/location/page"));
            assertTrue(unique.contains("GET /openapi/supply/Inbound/inventory"));
            assertFalse(unique.stream().anyMatch(key -> key.matches(".* /openapi/supply/(Warehouse|Bin|Grant)(/.*)?")));
            assertTrue(routes.module("","","").isEmpty());
            assertThrows(RuntimeException.class,()->docs.document("GET /admin/basic/warehouse/tree"));
            assertTrue(OpenGateway.api(new MockHttpServletRequest("GET","/openapi/product/item/page")));
            assertFalse(OpenGateway.api(new MockHttpServletRequest("GET","/admin/product/item/page")));
        }
    }

    /**
     * 执行流程：匹配请求 -> 验证运行时授权键 -> 对照单据及报表操作 -> 检查批次、工作簿和流水示例。
     * @param mvc 已登记业务及开放入口的 MVC 映射
     * @param routes 开放授权目录
     * @param docs 接口文档生成器
     * @throws Exception MVC 路由解析失败
     */
    private void verifyStock(RequestMappingHandlerMapping mvc, OpenRoutes routes, OpenSpecification docs) throws Exception {
        // 通过实际路径匹配确认正则分组不会使报表落入单据控制器，安全库存不能使用过账。
        for (String key : List.of("GET /openapi/stock/count/page", "GET /openapi/stock/summary/page",
                "POST /openapi/stock/sale/transitions/post", "POST /openapi/stock/safety/transitions/post",
                "GET /openapi/stock/roll/10001/row-fields/export", "GET /openapi/stock/otherin/import-template")) {
            // Mock 请求只调用映射器，不调用业务处理器。
            String[] parts = key.split(" ");
            var request = new MockHttpServletRequest(parts[0], parts[1]);
            ServletRequestPathUtils.parseAndCache(request);
            var chain = mvc.getHandler(request);
            assertNotNull(chain, key);
            var route = routes.resolve(request, (HandlerMethod) chain.getHandler());
            if (key.contains("/safety/")) assertNull(route, key);
            else {
                assertNotNull(route, key);
                assertEquals(key.replace("/10001/", "/{id}/"), route.key());
            }
        }
        // 仅按已展开的接口授权，不能出现正则变量或跨模块共享的动作。
        var categories = routes.groups("", "").stream().filter(g -> "仓储与库存".equals(g.category()))
                .map(OpenRoutes.Group::name).toList();
        assertEquals(8, StockKind.values().length);
        assertEquals(4, StockReportKind.values().length);
        for (var document : StockKind.values()) {
            String path = "/openapi/stock/" + document.name();
            assertTrue(categories.contains(document.title), path);
            var expected = documentKeys(path, document.resource, document != StockKind.safety);
            for (var route : routes.module(document.title, "", "")) {
                String key = route.key();
                assertTrue(expected.remove(key), key);
                // 校验每一项必需权限，不允许错误地添加来源转单权。
                var grants = new HashSet<>(List.of(document.permission + "query", "basic:warehouse:query"));
                if (key.contains("/transitions/")) grants.add(document.permission + key.substring(key.lastIndexOf('/') + 1));
                if (key.contains("/export")) grants.add(document.permission + "export");
                if (key.contains("/import")) grants.add(document.permission + "import");
                if (key.equals("POST " + path) || key.contains(path + "/import")) grants.add(document.permission + "add");
                if (key.startsWith("PUT ") || key.endsWith("/import")) grants.add(document.permission + "update");
                if (key.endsWith("/webhook-events")) grants.addAll(List.of("design:" + document.resource + ":webhook", "system:webhook:send"));
                assertEquals(grants, Set.copyOf(route.permissions()), key);
                assertFalse(route.any(), key);
                assertFalse(route.allowed(List.of(document.permission + "query")), key);
            }
            assertTrue(expected.isEmpty(), expected.toString());
            // 保存示例不能携带派生列，Excel 使用可见编码，盘点事件标识只接受业务接口传入。
            var create = stockRequest(docs, path);
            var line = (Map<?, ?>) ((List<?>) create.get("lines")).getFirst();
            var imported = (Map<?, ?>) ((List<?>) stockRequest(docs, path + "/imports").get("rows")).getFirst();
            var row = (Map<?, ?>) imported.get("data");
            for (String key : document.required) {
                assertInstanceOf(String.class, (document.headers.contains(key) ? create : line).get(key), path + "/" + key);
                assertInstanceOf(String.class, row.get(key), path + "/" + key);
            }
            assertNotEquals(create.get("warehouseId"), row.get("warehouseId"));
            assertFalse(row.containsKey("eventMark"));
            assertEquals(document == StockKind.count, line.containsKey("eventMark"));
            assertEquals(document.lot(), line.containsKey("lotId"));
            if (!document.lot()) assertNotEquals(line.containsKey("materialId"), line.containsKey("styleId"));
            assertTrue(Collections.disjoint(document.derived, line.keySet()));
        }
        for (var report : StockReportKind.values()) {
            // 报表不申请业务单据修改和无关报表授权。
            String path = "/openapi/stock/" + report.name();
            assertTrue(categories.contains(report.title), path);
            assertEquals(4, routes.module(report.title, "", "").size(), path);
            for (String suffix : List.of("/page", "/events", "/exports", "/options/warehouseId")) {
                String key = "GET " + path + suffix;
                var route = routes.binding(key).route();
                assertEquals(report.title, route.group());
                assertFalse(route.any());
                assertFalse(route.allowed(List.of(report.permission + "query")));
                var grants = new HashSet<>(List.of(report.permission + "query", "basic:warehouse:query"));
                if (report == StockReportKind.warning) grants.add("stock:safety:query");
                if (suffix.equals("/exports")) grants.add(report.permission + "export");
                assertEquals(grants, Set.copyOf(route.permissions()), key);
                assertTrue(route.allowed(List.copyOf(grants)), key);
            }
            // 流水示例必须按单批次查询，不能按汇总组查询。
            var paths = (Map<?, ?>) docs.document("GET " + path + "/events").get("paths");
            var operation = (Map<?, ?>) ((Map<?, ?>) paths.get(path + "/events")).get("get");
            var request = (Map<?, ?>) operation.get("x-request-example");
            assertEquals(Set.of("lotId", "pageNum", "pageSize"), ((Map<?, ?>) request.get("query")).keySet());
        }
    }

    /**
     * 执行流程：定位库存 POST 文档 -> 提取示例正文。
     * @param docs 接口文档生成器
     * @param path 库存 POST 路径
     * @return 示例正文
     */
    private Map<?, ?> stockRequest(OpenSpecification docs, String path) {
        var paths = (Map<?, ?>) docs.document("POST " + path).get("paths");
        var operation = (Map<?, ?>) ((Map<?, ?>) paths.get(path)).get("post");
        return (Map<?, ?>) ((Map<?, ?>) operation.get("x-request-example")).get("body");
    }

    /**
     * 执行流程：从业务枚举逐个反查目录 -> 对每个授权点尝试缺一项 -> 验证单据示例及禁止的动作。
     * @param routes 实际 MVC 展开的接口
     * @param docs 与管理端相同的文档生成器
     */
    private void verifyCooperation(OpenRoutes routes, OpenSpecification docs) {
        // 分类只包含外协 14 类单据，页面扩展和按钮不能另起模块。
        var groups = routes.groups("", "").stream().filter(group -> "外协管理".equals(group.category())).toList();
        assertEquals(14, groups.size());
        // 复用同一 MVC 方法，分别验证合法动作、跨类别复用和未登记动作。
        var handler = routes.binding("POST /openapi/cooperation/buyin/transitions/post").handler();
        // 路径变量由 MVC 匹配结果提供，认证时需再次重建精确的授权键。
        var request = new MockHttpServletRequest("POST", "/openapi/cooperation/buyin/transitions/post");
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/openapi/cooperation/{kind}/transitions/{transition}");
        request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("kind", "buyin", "transition", "post"));
        assertEquals("POST /openapi/cooperation/buyin/transitions/post", routes.resolve(request, handler).key());
        request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("kind", "buy", "transition", "post"));
        assertNull(routes.resolve(request, handler));
        request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("kind", "buyin", "transition", "transfer"));
        assertNull(routes.resolve(request, handler));
        request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("kind", "unknown", "transition", "approve"));
        assertNull(routes.resolve(request, handler));
        for (var document : CooperationKind.values()) {
            // 各单据独立登记，不能复用同一条未展开的动态路径。
            String path = "/openapi/cooperation/" + document.name();
            var expected = documentKeys(path, document.resource, document.posting);
            // 任何额外的内部管理或 Webhook 选行入口都应触发失败。
            for (var route : routes.module(document.title, "", "")) {
                // 路径必须唯一，空授权或缺少任意必要权限均拒绝。
                String key = route.key();
                assertTrue(expected.remove(key), key);
                assertFalse(route.any(), key);
                assertTrue(route.permissions().contains(document.permission + "query"), key);
                assertFalse(route.allowed(List.of()), key);
                assertTrue(route.allowed(route.permissions()), key);
                for (String permission : route.permissions()) {
                    assertFalse(route.allowed(route.permissions().stream().filter(p -> !p.equals(permission)).toList()), key);
                }
                if (key.contains("/transitions/")) {
                    assertTrue(route.permissions().contains(document.permission + key.substring(key.lastIndexOf('/') + 1)), key);
                }
                if (key.endsWith("/webhook-events")) {
                    assertTrue(route.permissions().containsAll(List.of("design:" + document.resource + ":webhook", "system:webhook:send")), key);
                }
                if (key.contains("/import")) assertTrue(route.permissions().contains(document.permission + "import"), key);
                if (key.contains("/export")) assertTrue(route.permissions().contains(document.permission + "export"), key);
                if (key.equals("POST " + path) || key.contains(path + "/import")) {
                    assertTrue(route.permissions().contains(document.permission + "add"), key);
                }
                if (key.startsWith("PUT ") || key.endsWith("/import")) {
                    assertTrue(route.permissions().contains(document.permission + "update"), key);
                }
                if (key.equals("POST " + path) || key.startsWith("PUT ") || key.contains("/import")) {
                    assertEquals(document.posting, route.permissions().contains(document.permission + "transfer"), key);
                }
            }
            assertTrue(expected.isEmpty(), expected.toString());
            // 通过公开文档检查根单和下游单据的必填键与类型。
            var paths = (Map<?, ?>) docs.document("POST " + path).get("paths");
            var operation = (Map<?, ?>) ((Map<?, ?>) paths.get(path)).get("post");
            var sampleRequest = (Map<?, ?>) operation.get("x-request-example");
            var body = (Map<?, ?>) sampleRequest.get("body");
            var line = (Map<?, ?>) ((List<?>) body.get("lines")).getFirst();
            // 行和单头字段不能串用；创建请求不带版本、单号或金额。
            for (String key : document.required) {
                assertInstanceOf(String.class, (document.headers.contains(key) ? body : line).get(key), path + "/" + key);
            }
            assertEquals("OUTPUT", line.get("lineType"));
            assertTrue(body.keySet().stream().allMatch(key -> key.equals("lines") || document.headers.contains(key)));
            assertTrue(document.columns.containsAll(line.keySet()));
            if (document == CooperationKind.process) assertTrue(line.containsKey("styleId"));
        }
    }

    /**
     * 执行流程：列出单据基础接口 -> 补齐工作簿和动态字段 -> 按过账能力列出状态动作。
     * @param path 业务前缀
     * @param resource 页面资源键
     * @param posting 是否支持过账和冲销
     * @return 当前单据必须提供的完整接口集合
     */
    private Set<String> documentKeys(String path, String resource, boolean posting) {
        // 动态字段路径使用页面资源名，大小写与业务路径不同。
        String fields = "/openapi/pageFields/" + resource;
        var expected = new HashSet<>(List.of("GET " + path + "/page", "GET " + path + "/{id}",
                "GET " + path + "/options/{field}", "GET " + path + "/{id}/history", "POST " + path, "PUT " + path,
                "GET " + path + "/import-columns", "GET " + path + "/import-template", "GET " + path + "/exports",
                "GET " + path + "/{id}/row-fields/export", "POST " + path + "/{id}/row-fields/import",
                "POST " + path + "/imports/excel", "POST " + path + "/imports", "GET " + fields + "/extensions",
                "GET " + fields + "/page", "GET " + fields + "/export", "POST " + fields + "/import",
                "PUT " + fields + "/values", "POST " + fields + "/webhook-events"));
        // 独立列出合法动作，防止目录与枚举同步误放开过账。
        for (String action : List.of("approve", "unapprove", "void", "delete", "post", "reverse")) {
            if (!posting && Set.of("post", "reverse").contains(action)) continue;
            expected.add("POST " + path + "/transitions/" + action);
        }
        return expected;
    }
}
