package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.config.domain.PageSettings;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;
import org.springframework.objenesis.SpringObjenesis;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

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
}
