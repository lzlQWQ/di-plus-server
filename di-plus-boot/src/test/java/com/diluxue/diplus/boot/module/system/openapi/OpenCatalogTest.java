package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.config.domain.PageSettings;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.externalrecord.service.ExternalRecordModule;
import com.diluxue.diplus.boot.module.business.finance.service.FinanceKind;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityPlanDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductBatchDTO;
import com.diluxue.diplus.boot.module.business.schedule.domain.dto.ScheduleTeamDTO;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReportKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import io.swagger.v3.core.util.Json;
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
    /** 已登记行可按系数主键导入明细动态列，待填款码不能伪造已保存值或原键。 */
    @Test
    void patternRatioExamplesSeparateStoredAndAvailableSizes() {
        // 单版尺码比查询与更新使用相同路径、不同动词。
        var path = "/openapi/product/pattern/{id}/size-ratios";
        // 按本次详情返回的版单和款号版本检查更新样例。
        var detail = (Map<?, ?>) OpenExamples.select("GET " + path).get("data");
        // 兼有一笔已登记系数和一个未登记的可用尺码。
        var rows = (List<?>) detail.get("rows");
        assertEquals(2, rows.size());
        // 已登记行的系数主键、款码主键和动态列不能混作一个键。
        var saved = (Map<?, ?>) rows.getFirst();
        assertEquals("10004", saved.get("id"));
        assertEquals("10003", saved.get("itemSizeId"));
        assertEquals("1.2500", saved.get("coefficient"));
        assertEquals(saved.get("coefficient"), detail.get("total"));
        assertEquals(Map.of("ext_10005", List.of("标准版")), saved.get("rowExtensions"));
        // 待填行没有原系数主键，空白不能被误读为零。
        var available = (Map<?, ?>) rows.getLast();
        assertEquals("10006", available.get("itemSizeId"));
        assertEquals(1, available.get("itemSizeVersion"));
        assertEquals(false, available.get("disabled"));
        assertFalse(available.containsKey("id"));
        assertFalse(available.containsKey("coefficient"));
        assertFalse(available.containsKey("rowExtensions"));
        // 固定值增量使用真实款码版本，不发送已保存的动态值和系数主键。
        var body = (Map<?, ?>) OpenExamples.select("PUT " + path).get("body");
        assertEquals(detail.get("version"), body.get("version"));
        assertEquals(detail.get("itemVersion"), body.get("itemVersion"));
        // 仅更新选中的一行，待填候选未随详情原样回传。
        var changed = (List<?>) body.get("rows");
        assertEquals(1, changed.size());
        assertEquals(Map.of("itemSizeId", saved.get("itemSizeId"), "itemSizeVersion", saved.get("itemSizeVersion"),
                "coefficient", "1.3750"), changed.getFirst());
    }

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
                    // 每个入口只保留一个句号分隔相邻说明，专用档案同步与普通代办仍分别说明。
                    String description = op.get("description").toString();
                    assertFalse(description.contains("。。"), key);
                    assertTrue(description.contains(row.isArchiveSync() ? "仅限应用自己的账号调用，禁止代办。" : "403 DELEGATE_DENIED。"), key);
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
                    // 拦截所有新入口把表头复杂对象作为普通查询参数发布。
                    if (op.get("parameters") instanceof List<?> params) {
                        // 所有显式代办必须在应用名单内，不能让新业务继续使用旧回退说明。
                        if (!row.isArchiveSync()) {
                            assertTrue(params.stream().map(p -> (Map<?, ?>) p).anyMatch(p -> "X-Act-As".equals(p.get("name"))
                                    && p.get("description").toString().contains("403 DELEGATE_DENIED")), key);
                        }
                        var names = params.stream().map(p -> (Map<?, ?>) p).filter(p -> "query".equals(p.get("in")))
                                .map(p -> p.get("name")).toList();
                        assertTrue(Collections.disjoint(names, Set.of("headerFilters", "headerSort")), key);
                        assertEquals(names.size(), new HashSet<>(names).size(), key);
                    }
                }
            }
            assertEquals(routes.catalog().size(),unique.size());
            verifyBusinessCoverage(mvc, routes);
            verifyExternalRecords(routes, docs);
            verifySourceAndWebhook(routes, docs);
            // 接收和查询必须各自授权，且不能发布代办参数。
            for (String key : List.of("POST /openapi/archive-sync/apply", "GET /openapi/archive-sync/receipt")) {
                assertTrue(unique.contains(key), key);
                var route = routes.binding(key).route();
                assertTrue(route.isArchiveSync());
                assertTrue(route.any());
                assertEquals(Set.of("customer:archive:query", "product:price:query", "material:item:query",
                        "material:accessory:query"), Set.copyOf(route.permissions()));
                var contract = operation(docs, key);
                assertFalse(contract.get("parameters").toString().contains("X-Act-As"));
                assertTrue(contract.get("x-response-example").toString().contains("APPLIED"));
            }
            // 普通表头使用 Spring 索引参数，不能把筛选组当作任意 JSON 参数传给接口。
            for (String page : List.of("mps/order", "sales/order", "stock/transfer", "sample/quote",
                    "notice/fabric", "cooperation/material", "cooperation/outside", "order/material-plan",
                    "stock/finished", "stock/summary", "stock/report", "stock/warning", "stock/month",
                    "stock/material-month", "basic/location", "product/customer-price", "product/customer-price/sku",
                    "order/production-order", "order/task", "order/track", "order/purchase-progress",
                    "quality/plan", "quality/finished", "material/pricing", "mps/cost", "finance/ledger")) {
                var parameters = (List<?>) operation(docs, "GET /openapi/" + page + "/page").get("parameters");
                var names = parameters.stream().map(p -> ((Map<?, ?>) p).get("name")).toList();
                assertTrue(names.containsAll(Set.of("headerFilters[0].field", "headerFilters[0].value",
                        "headerSort.field", "headerSort.asc")), page);
                assertTrue(Collections.disjoint(names, Set.of("headerFilters", "headerSort")), page);
            }
            // 树形仓库不分页，逐件码与仓库表头分别按自己的字段示例展示。
            for (var header : Map.of("basic/warehouse/tree", "identity", "basic/location/exports", "code",
                    "sample/loan/pieces", "pieceCode", "stock/warning/exports", "itemCode",
                    "sample/loan/{id}/returns", "variant", "product/customer-price/sku/page", "itemCode",
                    "product/customer-price/exports", "itemCode",
                    "order/material-plan/page", "orderNo").entrySet()) {
                var op = operation(docs, "GET /openapi/" + header.getKey());
                var params = ((List<?>) op.get("parameters")).stream().map(value -> (Map<?, ?>) value).toList();
                assertTrue(params.stream().anyMatch(value -> "headerSort.field".equals(value.get("name"))
                        && header.getValue().equals(value.get("example"))), header.getKey());
                if (header.getKey().startsWith("basic/")) {
                    assertFalse(params.stream().anyMatch(value -> Set.of("pageNum", "pageSize").contains(value.get("name"))));
                }
                if (header.getKey().contains("material-plan")) {
                    assertTrue(params.stream().anyMatch(value -> "processingMode".equals(value.get("name"))
                            && "LINES".equals(value.get("example"))));
                }
            }
            // 管理端专用配置、文件读取和内部动作没有外部授权键。
            assertFalse(unique.stream().anyMatch(key -> key.matches(".* /openapi/(automation|support/file)(/.*)?")
                    || key.matches(".* /openapi/pageFields/[^/]+/\\{id}/history")
                    || key.matches(".* /openapi/supply/(FabricQuality|AccessoryQuality)/transitions/(submit|unsubmit)")));
            // 目录枚举只能证明已出现的接口有效，同时逆向核对全部外协入口是否齐全。
            assertAll("按业务分别检查授权和单据契约",
                    // 从管理端真实映射反查供应商接口，避免漏登或合并不同操作的权限。
                    () -> verifySupplierManagement(mvc, routes, docs),
                    () -> verifyBusinessExtensions(routes, docs),
                    () -> verifyReferences(routes, docs),
                    () -> verifyBusinessReferenceModels(docs),
                    () -> verifyReferenceMappings(mvc, routes, docs),
                    () -> verifyNumberExamples(docs),
                    () -> verifyCooperation(routes, docs),
                    // 库存有两套动态正则，必须确认真实 MVC 匹配结果与目录权限键一致。
                    () -> verifyStock(mvc, routes, docs),
                    // 共用处理器按具体动作校验批量授权，单张路径不能替代它。
                    () -> verifyStockBatches(routes, docs),
                    // 固定的在外台账和仓库推荐不能按通用单据的动态路径注册。
                    () -> verifyAnnual(routes, docs),
                    () -> verifyWarehouseFlows(routes, docs),
                    // 核对共享控制器和独立控制器的反向覆盖，避免目录遗漏或越权。
                    () -> verifyFinance(routes, docs),
                    () -> verifyInspection(routes, docs),
                    () -> verifyTasksAndPurchases(routes, docs),
                    () -> verifyProcessIncoming(routes),
                    () -> verifyPersonnelGrade(routes, docs),
                    () -> verifyMaterialDevelopment(routes, docs),
                    () -> verifyMaterialTechnique(routes),
                    () -> verifyGallery(routes),
                    () -> verifyMaterialProcess(routes),
                () -> verifyWorkHours(routes),
                    () -> verifyWorkstations(routes),
                    () -> verifyEmployeeSkills(routes, docs),
                    () -> verifyDelivery(routes, docs),
                    () -> verifySales(routes, docs),
                    () -> verifySampleFlows(routes, docs),
                    () -> verifySkuAndMonth(routes, docs),
                    // 下单许可不能继承款号审核权，也不能发布共享 DTO 中其他批量动作的参数。
                    () -> verifyOrderAllowances(routes, docs),
                    () -> verifyItemTechnicalReviews(routes, docs),
                    () -> verifyItemFileReviews(routes, docs),
                    () -> verifyLinkedRecords(routes, docs),
                    // 验证生产、通知及仓月和日历的独立授权与调用示例。
                    () -> verifyProductionAndNotices(routes, docs),
                    () -> verifyProgressAndWorkday(routes, docs),
                    () -> verifyCapacityPlans(routes, docs),
                    // 校验固定报表前缀、制单追溯和锁排各自的外部授权，不依赖应用已有授权。
                    () -> verifyExecutionFlows(routes, docs),
                    // 核对排产档案三档、加工厂节点筛选、外发交接点及生产订单按交期预览。
                    () -> verifyApsAndOrderPreview(mvc, routes, docs));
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
     * 管理端为显示引用补充的定位键不属于原业务开放契约。逐个核对响应类型，同时保留合法的同名业务键。
     * @param docs 实际开放接口说明
     */
    private void verifyBusinessReferenceModels(OpenSpecification docs) {
        verifyProperties(docs, "GET /openapi/basic/freight/page", "BasicFreightVO", "id", "extensions");
        verifyProperties(docs, "GET /openapi/basic/trade/tree", "BasicTradeVO", "id", "extensions");
        verifyProperties(docs, "GET /openapi/basic/pallet/{id}", "Line", "boxCode", "packingId");
        verifyProperties(docs, "GET /openapi/basic/pallet/report", "Report", "warehouseName", "warehouseId", "locationId");
        verifyProperties(docs, "POST /openapi/basic/currency/month", "MonthResult", "code", "sourceId");
        verifyProperties(docs, "GET /openapi/mps/order/suit/candidates", "SuitOption", "partId", "itemId");
        verifyProperties(docs, "GET /openapi/product/label/{id}", "Line", "skuId", "colorId", "sizeId");
        for (var pair : Map.of("barcode", "ProductBarcodeVO", "price", "ProductPriceVO", "customer-price", "ProductCustomerPriceVO").entrySet()) {
            verifyProperties(docs, "GET /openapi/product/" + pair.getKey() + "/page", pair.getValue(), "itemId", "brandId", "sizeId", "colorId");
        }
        // 责任人按岗独立提交，工票打印不返回人员资料。
        for (String role : List.of("loosen", "spread", "cut", "bind")) {
            verifyProperties(docs, "GET /openapi/cutting/plan/{id}", "CuttingVO", role + "EmployeeIds", "mpsId");
            verifyProperties(docs, "GET /openapi/cutting/plan/page", "CuttingVO", role + "EmployeeNames", "mpsId");
            verifyProperties(docs, "GET /openapi/cutting/plan/{id}/ticket-labels", "CuttingVO", "id",
                    role + "EmployeeIds", role + "EmployeeNames");
            verifyProperties(docs, "POST /openapi/cutting/plan", "CuttingDTO", role + "EmployeeIds", role + "EmployeeNames");
            verifyProperties(docs, "PUT /openapi/cutting/plan", "CuttingDTO", role + "EmployeeIds", role + "EmployeeNames");
        }
        for (String route : List.of("GET /openapi/cutting/plan/page", "GET /openapi/cutting/plan/{id}",
                "PUT /openapi/cutting/plan", "POST /openapi/cutting/plan/batches", "PUT /openapi/cutting/plan/approve")) {
            var note = operation(docs, route).get("description").toString();
            assertTrue(note.contains("crewDetails=true") && note.contains("GET /openapi/business/personnel/employees/options"));
        }
        verifyProperties(docs, "GET /openapi/cutting/plan/page", "CuttingVO", "id", "mpsId");
        // 记录组件的 @SerializeAsString 自带字符串模型，@Schema(hidden = true) 放在它后面才能覆盖该模型。
        verifyProperties(docs, "GET /openapi/cutting/plan/sources", "Source", "mpsLineId", "mpsId");
        verifyProperties(docs, "GET /openapi/cutting/plan/tickets", "Ticket", "mpsId", "planId");
        verifyProperties(docs, "GET /openapi/dispatch/jobs/page", "DispatchVO", "id", "planId");
        verifyProperties(docs, "GET /openapi/order/purchase-progress/page", "PurchaseProgressVO", "orderId",
                "supplierId", "materialId", "productionId", "requisitionId");
        verifyProperties(docs, "GET /openapi/quality/physical/{id}", "PhysicalVO", "id", "sourceDocumentId");
        verifyProperties(docs, "GET /openapi/quality/physical/sources", "Candidate", "sourceId", "sourceDocumentId");
        verifyProperties(docs, "GET /openapi/stock/transport/sources", "Source", "value", "sourceParentId", "sourceParentKind", "itemId", "skuId");
        verifyProperties(docs, "GET /openapi/production/schedule/macro-plans", "Plan", "number", "referenceKeys");
        verifyProperties(docs, "GET /openapi/supply/FabricQuality/inspection-sources", "InspectionOptionVO", "value", "referenceKeys");
        verifyProperties(docs, "GET /openapi/supply/Accept/options/{field}", "Option", "label", "referenceKeys");
        assertFalse(operation(docs, "POST /openapi/basic/currency/month").get("x-response-example").toString().contains("sourceId"));
        assertFalse(operation(docs, "GET /openapi/supply/Accept/options/{field}").get("x-response-example").toString().contains("referenceKeys"));
    }

    /** 正向字段必须存在，防止因整个模型消失而误判隔离成功。 */
    private void verifyProperties(OpenSpecification docs, String key, String model, String retained, String... internal) {
        var document = io.swagger.v3.core.util.Json.mapper().valueToTree(docs.document(key));
        var properties = document.path("components").path("schemas").path(model).path("properties");
        assertTrue(properties.has(retained), key + " " + model + "." + retained);
        for (String field : internal) assertFalse(properties.has(field), key + " " + model + "." + field);
    }

    /**
     * 从真实的管理端请求反查开放接口，避免只验证已登记的操作。
     * 执行流程：按请求方法和路径收集实际映射 -> 排除已审定的内部操作 -> 核验同一处理方法和对应的授权键。
     * @param mvc 真实 MVC 映射
     * @param routes 开放业务目录
     */
    private void verifyBusinessCoverage(RequestMappingHandlerMapping mvc, OpenRoutes routes) {
        // 公司策略、页面历史、按钮选行、后台目录和按本地键更正均不授予来源应用。
        var internal = Set.of("GET /admin/automation", "PUT /admin/automation",
                "GET /admin/pageFields/{kind}/{id}/history", "GET /admin/pageFields/{kind}/webhook-sections",
                "GET /admin/pageFields/{kind}/{id}/webhook-rows", "GET /admin/external-record/modules",
                "PUT /admin/external-record/{kind}/local");
        var handlers = new HashMap<String, java.lang.reflect.Method>();
        mvc.getHandlerMethods().forEach((mapping, handler) -> {
            // 动态模板也要单独核验对应的外部 MVC 映射，不能只按控制器类名核对。
            for (var verb : mapping.getMethodsCondition().getMethods()) {
                for (var path : mapping.getPatternValues()) {
                    String key = verb.name() + " " + path;
                    assertNull(handlers.put(key, handler.getMethod()), key);
                }
            }
        });
        // 模板必须至少展开一项并且属于同一请求方法。固定路径必须精确一致。
        var bindings = new HashMap<java.lang.reflect.Method, Set<String>>();
        for (var route : routes.catalog()) {
            var method = routes.binding(route.key()).handler().getMethod();
            bindings.computeIfAbsent(method, ignored -> new HashSet<>()).add(route.key());
        }
        assertTrue(handlers.keySet().containsAll(internal));
        handlers.forEach((key, method) -> {
            if (!key.contains(" /admin/")) return;
            String open = key.replace(" /admin/", " /openapi/");
            if (internal.contains(key)) {
                assertFalse(handlers.containsKey(open), key);
                return;
            }
            assertEquals(method, handlers.get(open), key);
            var keys = bindings.getOrDefault(method, Set.of());
            if (open.matches(".*\\{(kind|transition|review|matchAction|action)(:.*)?}.*")) {
                String verb = open.substring(0, open.indexOf(' ') + 1);
                assertTrue(keys.stream().anyMatch(item -> item.startsWith(verb)), key);
            } else {
                assertTrue(keys.contains(open), key);
            }
        });
    }

    /**
     * 执行流程：按所有页面资源逆向核对六个操作及其独立授权 -> 验证撤销与更正的来源版本。
     * @param routes 实际开放目录
     * @param docs 按授权键生成的契约
     */
    private void verifyExternalRecords(OpenRoutes routes, OpenSpecification docs) {
        // 页面操作权限不能替代外部已办权限，恢复也不能借用撤销权。
        var actions = Map.of("GET /page", "", "GET /{id}", "", "POST ", "add", "PUT ", "edit",
                "PUT /withdrawal", "withdraw", "PUT /restoration", "restore");
        var modules = ExternalRecordModule.values();
        var names = new HashSet<String>();
        for (var module : modules) {
            assertTrue(names.add(module.name()), module.name());
            assertFalse(module.queryPermissions().isEmpty(), module.name());
            String root = " /openapi/external-record/" + module.name();
            assertThrows(BusinessException.class, () -> routes.binding("PUT" + root + "/local"), root);
            for (var entry : actions.entrySet()) {
                String key = entry.getKey().replace(" ", root);
                var grants = new HashSet<>(module.queryPermissions());
                grants.add("system:externalRecord:query");
                if (!entry.getValue().isEmpty()) grants.add("system:externalRecord:" + entry.getValue());
                verifyGrants(routes, key, grants);
                assertTrue(routes.binding(key).route().group().startsWith("外部已办记录·"), key);
            }
        }
        // 验证通用页面和独立维护的非页面字段资源均可同步。
        for (var page : PageModule.values()) assertTrue(names.contains(page.name()), page.name());
        assertTrue(names.containsAll(List.of("partnerBank", "productCustomerPrice", "srmEvidence", "stockMovement")));
        // 已办记录正文独立于原生单据的来源请求头。
        String path = " /openapi/external-record/" + PageModule.values()[0].name();
        for (String key : List.of("POST" + path, "PUT" + path, "PUT" + path + "/withdrawal", "PUT" + path + "/restoration")) {
            var request = (Map<?, ?>) operation(docs, key).get("x-request-example");
            assertFalse(((Map<?, ?>) request.get("headers")).containsKey("X-Source-Id"), key);
            assertEquals("OA-2026-001", ((Map<?, ?>) request.get("body")).get("externalId"), key);
            assertNotNull(((Map<?, ?>) request.get("body")).get("sourceVersion"), key);
        }
        // 回执禁止透传本地账户资料。请求示例与账户白名单保持一致。
        var mapper = io.swagger.v3.core.util.Json.mapper();
        var edit = mapper.valueToTree(docs.document("PUT /openapi/external-record/productItem"))
                .at("/components/schemas/ExternalRecordEditDTO/properties");
        assertTrue(edit.has("version") && edit.has("lines") && edit.has("linePatches"));
        for (var module : modules) {
            if (!module.accountReceipt()) continue;
            var receipt = mapper.valueToTree(docs.document("PUT /openapi/external-record/" + module.name()))
                    .at("/components/schemas/ExternalRecordEditDTO/properties");
            assertTrue(receipt.has("version") && !receipt.has("linePatches") && !receipt.has("lines"));
            String key = "POST /openapi/external-record/" + module.name();
            var request = (Map<?, ?>) operation(docs, key).get("x-request-example");
            var body = (Map<?, ?>) request.get("body");
            assertEquals(Set.of("externalId", "sourceVersion", "docNo", "title", "completedAt"), body.keySet(), key);
            assertEquals(module.title(), body.get("title"), key);
        }
    }

    /**
     * 执行流程：验证来源绑定和版本更正 -> 核对原 POST 空正文回查 -> 排除非写入操作订阅。
     * @param routes 已登记的业务路由
     * @param docs 实际导出的接口契约
     */
    private void verifySourceAndWebhook(OpenRoutes routes, OpenSpecification docs) {
        // 供应商承接需要来源头。原生档案仍可单独提交，不强制绑定。
        for (String path : List.of("/openapi/partner/supplier/external", "/openapi/product/item")) {
            String key = "POST " + path;
            var create = operation(docs, key);
            var update = operation(docs, "PUT " + path);
            var lookup = (Map<?, ?>) ((Map<?, ?>) create.get("x-source-lookup-example")).get("request");
            assertEquals(path, lookup.get("url"));
            assertFalse(lookup.containsKey("body"));
            assertFalse(((Map<?, ?>) lookup.get("headers")).containsKey("X-Source-Version"));
            assertEquals("true", ((Map<?, ?>) lookup.get("headers")).get("X-Source-Lookup"));
            assertFalse(update.containsKey("x-source-lookup-example"));
            var parameters = (List<?>) update.get("parameters");
            assertTrue(parameters.stream().map(p -> (Map<?, ?>) p).anyMatch(p -> "X-Source-Id".equals(p.get("name"))
                    && Boolean.valueOf(path.endsWith("/external")).equals(p.get("required"))), key);
            assertNotNull(create.get("x-webhook-example"), key);
        }
        // 共享单据 DTO 包含 Java record，不能因缺少传统 getId 而静默失去更正能力。
        for (String key : List.of("POST /openapi/accounting/book", "PUT /openapi/accounting/book",
                "POST /openapi/accounting/template", "PUT /openapi/accounting/template",
                "POST /openapi/accounting/voucher/external", "PUT /openapi/accounting/voucher",
                "POST /openapi/finance/prepayment/matches", "PUT /openapi/finance/prepayment/matches",
                "POST /openapi/pieces/stock/cutIn", "PUT /openapi/pieces/stock",
                "POST /openapi/stock/incoming/direct-receipts", "PUT /openapi/stock/incoming",
                "POST /openapi/order/production-order/mps", "PUT /openapi/order/production-order")) {
            assertTrue(OpenSourceAspect.supports(routes.binding(key).handler(), key), key);
            assertTrue(operation(docs, key).get("parameters").toString().contains("X-Source-Version"), key);
        }
        // 查询、上传暂存文件均不能当成正式业务写入。
        for (String key : List.of("GET /openapi/srm/bid/page", "POST /openapi/srm/bid/proofs")) {
            var operation = operation(docs, key);
            assertFalse(operation.containsKey("x-source-lookup-example"), key);
            assertFalse(operation.containsKey("x-webhook-example"), key);
        }
    }

    /**
     * 执行流程：从供应商业务和账户原文映射反查目录 -> 核验代办限制、示例和权限 ->
     * 确认动态列仅供读取定义，并验证选商、改分、定标及明文分别授权。
     * @param mvc 当前控制器实际注册的请求映射
     * @param routes 应用可获授权的接口目录
     * @param docs 根据控制器和目录生成的文档
     */
    private void verifySupplierManagement(RequestMappingHandlerMapping mvc, OpenRoutes routes, OpenSpecification docs) {
        // 用管理端路径推导期望集合，让缺少业务注解导致的漏登也可被发现。
        var expected = new HashSet<String>();
        mvc.getHandlerMethods().forEach((mapping, handler) -> {
            // 账户原文在往来单位模块，不按供应商模块的路径前缀检索。
            for (String path : mapping.getPatternValues()) {
                // 仅覆盖本次新增的业务入口，不重复计入开放平台的映射。
                if (!path.startsWith("/admin/srm/") && !(path.startsWith("/admin/partner/") && path.endsWith("/plaintext"))) {
                    continue;
                }
                // 每种 HTTP 方法均须保留真实处理器，禁止以相似路径共享应用授权。
                for (var verb : mapping.getMethodsCondition().getMethods()) {
                    // 完整授权键必须独立且与真实处理器绑定。
                    String key = verb.name() + path.replace("/admin/", " /openapi/");
                    assertTrue(expected.add(key), key);
                    assertEquals(handler.getMethod(), routes.binding(key).handler().getMethod(), key);
                    // 附件由文档生成器直接给出真实媒体类型，其余操作均有独立脱敏样本。
                    if (handler.getMethod().getReturnType() == void.class && !key.endsWith("/exports")) {
                        assertTrue(operation(docs, key).get("x-response-example").toString().contains("application/pdf"), key);
                    } else {
                        assertFalse(OpenExamples.select(key).isEmpty(), key);
                    }
                }
            }
        });
        // 仅能通过原业务提交扩展值，不允许单独写入、批量导入或外发。
        for (String resource : List.of("Directory", "Profile", "ProfileChange", "Relation", "RelationChange", "Rules",
                "Score", "Review", "Bid", "Migration")) {
            // 固定十个资源，选择统计和评分证据无可写动态列。
            expected.add("GET /openapi/pageFields/srm" + resource + "/extensions");
            expected.add("GET /openapi/pageFields/srm" + resource + "/references");
        }
        // 实际目录只包含业务入口、获准元数据和三个账户原文操作。
        var actual = new HashSet<String>();
        for (var route : routes.catalog()) {
            // 仅统计供方模块、页面扩展和账户原文。外部已办独立授权，即使复用供方查询权也不计入此处。
            String path = route.key().split(" ", 2)[1];
            if (!path.startsWith("/openapi/srm/") && !path.startsWith("/openapi/pageFields/srm")
                    && !(path.startsWith("/openapi/partner/") && path.endsWith("/plaintext"))) continue;
            // 授权为空时必须拒绝，文档须包含拒绝代办的说明。
            actual.add(route.key());
            assertFalse(route.allowed(List.of()), route.key());
            assertTrue(operation(docs, route.key()).get("parameters").toString().contains("DELEGATE_DENIED"), route.key());
        }
        // 正反两个方向核对完整覆盖，避免不应开放的内部操作被注册。
        assertEquals(expected, actual);
        // 公司开关对外必须经过选商授权，不能沿用网页登录即可探测的规则。
        verifyGrants(routes, "GET /openapi/srm/selection/status", Set.of("srm:selection:select"));
        // 查看版本与封存分别授权，查询实时数据不能直接获得任一权限。
        verifyGrants(routes, "GET /openapi/srm/selection/editions", Set.of("srm:selection:editions"));
        verifyGrants(routes, "POST /openapi/srm/selection/editions", Set.of("srm:selection:editions", "srm:selection:seal"));
        // 补扫失败的主键是组合号，提醒失败的主键是评估任务号，两者不可共用重试路径。
        verifyGrants(routes, "GET /openapi/srm/review/incidents/page",
                Set.of("srm:incident:query", "srm:review:query", "srm:review:exceptions", "srm:relation:query"));
        verifyGrants(routes, "POST /openapi/srm/review/scan-retries", Set.of("srm:incident:query", "srm:incident:retry",
                "srm:review:query", "srm:review:exceptions", "srm:review:scan", "srm:relation:query"));
        verifyGrants(routes, "POST /openapi/srm/review/retries", Set.of("srm:incident:query", "srm:incident:retry",
                "srm:review:query", "srm:review:exceptions", "srm:review:scan"));
        // 提交评分不含审批，审批不能用保持评分权限替代。
        verifyGrants(routes, "PUT /openapi/srm/score/approval", Set.of("srm:score:query", "srm:score:approve"));
        // 定标和换标具有独立的应用键和业务权限。
        verifyGrants(routes, "POST /openapi/srm/bid/award", Set.of("srm:bid:query", "srm:bid:award"));
        verifyGrants(routes, "POST /openapi/srm/bid/change", Set.of("srm:bid:query", "srm:bid:change"));
        // 图稿与凭证分别授权，上传响应不向外部应用提供文件键或存储位置。
        verifyGrants(routes, "POST /openapi/srm/bid/artworks", Set.of("srm:bid:query", "srm:bid:add", "support:file:upload"));
        verifyGrants(routes, "POST /openapi/srm/bid/proofs", Set.of("srm:bid:query", "srm:bid:quote", "support:file:upload"));
        verifyGrants(routes, "GET /openapi/srm/bid/{id}/files/{fileId}", Set.of("srm:bid:query"));
        verifyGrants(routes, "DELETE /openapi/srm/bid/files/{fileId}", Set.of("srm:bid:query", "support:file:upload"));
        for (String key : List.of("POST /openapi/srm/bid/artworks", "POST /openapi/srm/bid/proofs")) {
            var upload = operation(docs, key);
            var request = (Map<?, ?>) upload.get("x-request-example");
            var response = (Map<?, ?>) upload.get("x-response-example");
            assertEquals("multipart/form-data", request.get("contentType"), key);
            assertEquals(Set.of("id", "fileName", "fileType", "fileSize"), ((Map<?, ?>) response.get("data")).keySet(), key);
        }
        // 对照领域流程核实实际发布的文字、请求与响应示例，不只检查 Java 模型存在。
        verifySupplierFlows(docs);
        // 主档与变更申请的原文查询各自要求来源操作和敏感查看许可。
        verifyGrants(routes, "GET /openapi/partner/account-change/{id}/plaintext",
                Set.of("partner:accountChange:query", "partner:accountChange:plaintext"));
        for (String kind : List.of("supplier", "factory")) {
            // 档案身份之间不共享收款账户查询权。
            verifyGrants(routes, "GET /openapi/partner/" + kind + "/{id}/accounts/{accountId}/plaintext",
                    Set.of("partner:" + kind + ":accountQuery", "partner:accountChange:plaintext"));
            var key = "POST /openapi/partner/" + kind + "/accounts";
            var create = operation(docs, key);
            assertTrue(create.get("description").toString().contains("按 rows 提交顺序"), key);
            assertEquals(List.of("10002"), ((Map<?, ?>) create.get("x-response-example")).get("data"), key);
            if (create.get("x-webhook-example") instanceof Map<?, ?> event) {
                assertEquals(List.of(), event.get("ids"), key);
            }
        }
    }

    /**
     * 核对供方资料归档、分类联动和各审批分支的开放示例。
     * 执行流程：读取真实接口文档 -> 交叉核对分类版本和审批节点 -> 验证配置与定标路径。
     * @param docs 由实际业务控制器构造的开放目录文档
     */
    private void verifySupplierFlows(OpenSpecification docs) {
        // 列表展示授权后的准入状态，详情按各自的开放契约给出编辑能力。
        for (String kind : List.of("factory", "supplier")) {
            String route = "GET /openapi/partner/" + kind;
            var pageResponse = (Map<?, ?>) operation(docs, route + "/page").get("x-response-example");
            var page = (Map<?, ?>) pageResponse.get("data");
            var row = (Map<?, ?>) ((List<?>) page.get("list")).getFirst();
            assertEquals(true, row.get("admitted"), route);
            assertTrue(Collections.disjoint(row.keySet(), Set.of("basicWritable", "codeWritable", "nameWritable",
                    "supplierTypeWritable", "payTypeWritable", "attachmentWritable", "supplierTypeChangeAllowed")), route);
            var archiveResponse = (Map<?, ?>) operation(docs, route + "/{id}").get("x-response-example");
            var archive = (Map<?, ?>) archiveResponse.get("data");
            assertEquals(row.get("id"), archive.get("id"), route);
            assertEquals(false, archive.get("codeWritable"), route);
            assertFalse(archive.containsKey("supplierTypeChangeAllowed"), route);
            if ("factory".equals(kind)) {
                assertFalse(archive.containsKey("admitted"), route);
                assertEquals(true, archive.get("nameWritable"), route);
            } else {
                assertEquals(true, archive.get("admitted"), route);
                assertEquals(true, archive.get("basicWritable"), route);
                assertEquals(false, archive.get("supplierTypeWritable"), route);
            }
        }
        // 新申请直接生效，历史在途财务复核仍保留单独入口。
        assertTrue(operation(docs, "POST /openapi/srm/profile/admissions").get("description").toString().contains("直接归档"));
        assertTrue(operation(docs, "PUT /openapi/srm/profile/finance").get("description").toString().contains("历史申请"));
        // 申请详情必须展示已归档状态，避免误导客户端继续发起财务审批。
        var response = (Map<?, ?>) operation(docs, "GET /openapi/srm/profile/changes/{id}").get("x-response-example");
        var archived = (Map<?, ?>) response.get("data");
        assertEquals("APPROVED", archived.get("status"));
        assertEquals("ARCHIVE", archived.get("stage"));
        // 原详情含已解除组合版本，恢复时必须完整回传。
        var detail = (Map<?, ?>) operation(docs, "GET /openapi/srm/profile/{id}").get("x-response-example");
        var original = (Map<?, ?>) detail.get("data");
        var request = (Map<?, ?>) operation(docs, "POST /openapi/srm/profile/changes").get("x-request-example");
        var change = (Map<?, ?>) request.get("body");
        assertEquals(Map.of("31", 2, "32", 3), original.get("categoryVersions"));
        assertEquals(original.get("categoryVersions"), change.get("categoryVersions"));
        assertEquals(List.of("31", "32"), change.get("categoryIds"));
        // 合作状态同时转主时，只能指向当前申请的组合。
        var state = (Map<?, ?>) operation(docs, "POST /openapi/srm/relation/changes/state").get("x-request-example");
        var target = (Map<?, ?>) state.get("body");
        assertEquals("42", target.get("relationId"));
        assertEquals(target.get("relationId"), target.get("replacementId"));
        // 演练只允许内部登录，不能用公司配置接口开启。
        var settings = (Map<?, ?>) operation(docs, "PUT /openapi/srm/rules/settings").get("x-request-example");
        var centers = (Map<?, ?>) settings.get("body");
        assertTrue(centers.keySet().containsAll(Set.of("devApproverId", "supplyApproverId")));
        assertFalse(centers.containsKey("adminTrial"));
        // 会签、定标和换标的示例须说明不同审批条件。
        assertTrue(operation(docs, "POST /openapi/srm/profile/statuses").get("description").toString().contains("全员会签"));
        assertTrue(operation(docs, "POST /openapi/srm/bid/award").get("description").toString().contains("总价、开模费"));
        assertTrue(operation(docs, "POST /openapi/srm/bid/change").get("description").toString().contains("最低价也要审批"));
    }

    /**
     * 执行流程：校验定价独立动作、打印白名单和备注资源，确保未登记的动作不能借相同请求模板执行。
     * @param routes 真实业务目录
     * @param docs 开放接口文档
     */
    private void verifyBusinessExtensions(OpenRoutes routes, OpenSpecification docs) {
        // 批量新增和日月冻结仍要求完整来源权限，冻结权不含解冻。
        verifyGrants(routes, "POST /openapi/attendance/record/batch", Set.of("attendance:record:query", "attendance:record:add"));
        for (String action : List.of("freeze", "release")) {
            verifyGrants(routes, "PUT /openapi/attendance/summary/" + action, Set.of("attendance:summary:query",
                    "attendance:summary:" + action, "attendance:record:query", "attendance:rule:query"));
        }
        verifyGrants(routes, "POST /openapi/performance/account/bonus-batches",
                Set.of("performance:account:query", "performance:account:add", "performance:account:batchAdd"));
        verifyGrants(routes, "POST /openapi/performance/account/generation-batches", Set.of("performance:account:query",
                "performance:account:pending", "performance:account:generate", "performance:account:batchGenerate"));
        verifyGrants(routes, "PUT /openapi/performance/account/approval-batches",
                Set.of("performance:account:query", "performance:account:approve", "performance:account:batchApprove"));
        // 节点审批不复用整单审核入口，报价工费重算不允许只有查询权限。
        for (String action : List.of("approveNode", "unapproveNode")) {
            verifyGrants(routes, "PUT /openapi/product/pattern/" + action, Set.of("product:pattern:query", "product:pattern:" + action));
            verifyGrants(routes, "PUT /openapi/product/craft-bank/" + action, Set.of("product:craftBank:query", "product:craftBank:" + action));
        }
        // 复制到已有目标不能借用新增复制。仅传两端版本与原行键，不能隐式覆盖或夹带展示值。
        var ieCopy = "POST /openapi/product/pattern/ie-copies";
        verifyGrants(routes, ieCopy, Set.of("product:pattern:query", "product:pattern:copy", "product:pattern:update",
                "product:pattern:copyIe", "product:item:query"));
        // 工时复制需源、目标各自的版本以及旧行保护，例子不能缺失这些输入。
        var ieBody = (Map<?, ?>) OpenExamples.select(ieCopy).get("body");
        assertEquals(Set.of("id", "version", "sourceId", "sourceVersion", "lineIds", "replace", "targetLineIds"), ieBody.keySet());
        assertEquals(false, ieBody.get("replace"));
        assertEquals(List.of("10005", "10006"), ieBody.get("lineIds"));
        assertEquals(List.of("10003"), ieBody.get("targetLineIds"));
        assertEquals(ieBody.get("id"), OpenExamples.select(ieCopy).get("data"));
        assertTrue(operation(docs, ieCopy).get("description").toString().contains("targetLineIds"));
        // 版单尺码比另走本款尺码真实行键，导入不借用明细动态列权限。
        var ratioPath = "/openapi/product/pattern/{id}/size-ratios";
        // 只读申请核款号和版单查询，写入额外需要版单修改权。
        verifyGrants(routes, "GET " + ratioPath, Set.of("product:pattern:query", "product:item:query"));
        verifyGrants(routes, "PUT " + ratioPath, Set.of("product:pattern:query", "product:item:query", "product:pattern:update"));
        // 导入另核独立操作，不能用原行动态字段导入授权代替。
        var ratioGrants = Set.of("product:pattern:query", "product:item:query", "product:pattern:update", "product:pattern:importSizeRatios");
        // 模板、文件与整批纠错共享两份并发控制版本。
        for (var route : List.of("GET " + ratioPath + "/import-template", "POST " + ratioPath + "/imports/excel",
                "POST " + ratioPath + "/imports")) {
            // 逐项验证业务权限、两份版本参数及其说明。
            verifyGrants(routes, route, ratioGrants);
            assertEquals(Map.of("version", 3, "itemVersion", 5), OpenExamples.select(route).get("query"));
            assertTrue(operation(docs, route).get("description").toString().contains("itemVersion"));
        }
        // 手工保存传版单和款号版本，目标版单键只由路径提供。
        var coefficientBody = (Map<?, ?>) OpenExamples.select("PUT " + ratioPath).get("body");
        assertEquals(Set.of("version", "itemVersion", "rows"), coefficientBody.keySet());
        // 按本款尺码键与版本定位真实行，系数示例采用小数文本。
        var coefficientRow = (Map<?, ?>) ((List<?>) coefficientBody.get("rows")).getFirst();
        assertEquals(Map.of("itemSizeId", "10003", "itemSizeVersion", 2, "coefficient", "1.3750"), coefficientRow);
        // 清空需显式 remove，不能因遗漏参数擦除旧行。
        assertTrue(operation(docs, "PUT " + ratioPath).get("description").toString().contains("remove=true"));
        // 整批纠错必须保留原行号与文本，不能换成手工接口的主键结构。
        var ratioImportBody = (Map<?, ?>) OpenExamples.select("POST " + ratioPath + "/imports").get("body");
        // 首行字段和页面纠错列、下载模板各列保持一致。
        var ratioImportRow = (Map<?, ?>) ((List<?>) ratioImportBody.get("rows")).getFirst();
        assertEquals(Set.of("itemCode", "patternCode", "revision", "sizeCode", "coefficient", "total"),
                ((Map<?, ?>) ratioImportRow.get("data")).keySet());
        // 转外协不能借用送厂登记、转生产单或普通加工单新增权限。
        for (String key : List.of("GET /openapi/sample/order/{id}/processing-source",
                "POST /openapi/sample/order/processing-drafts")) {
            verifyGrants(routes, key, Set.of("sample:order:query","sample:order:transferProcess","cooperation:process:query",
                    "cooperation:process:add","cooperation:process:transfer","product:item:query",
                    "partner:factory:query","process:outsource:query"));
            var example = OpenExamples.select(key);
            var source = example.get(key.startsWith("GET") ? "data" : "body").toString();
            assertTrue(source.contains("version=2") && source.contains("10004") && source.contains("version=1"));
            assertFalse(source.contains("productionId") || source.contains("autoTriggerId") || source.contains("sampleLineId"));
            if (key.startsWith("POST")) {
                assertTrue(source.contains("processId") && source.contains("lineType=OUTPUT"));
                // 样单只提供配码引用，嵌套的加工单须保留产出、用料两类明细。
                var nested = io.swagger.v3.core.util.Json.mapper().valueToTree(operation(docs, key))
                        .at("/requestBody/content/application~1json/schema/properties/draft/properties/lines/items");
                assertEquals(List.of("OUTPUT", "BOM"), io.swagger.v3.core.util.Json.mapper()
                        .convertValue(nested.at("/properties/lineType/enum"), List.class));
                assertFalse(nested.path("properties").has("productionLineId"));
                assertEquals(2, nested.path("oneOf").size());
            }
        }
        // 生产单刷新为独立操作。读取预览与保存均须明确的来源和目标操作权。
        for (String key : List.of("GET /openapi/sample/quote/{id}/production-materials",
                "PUT /openapi/sample/quote/production-materials")) {
            verifyGrants(routes, key, Set.of("sample:quote:query", "sample:quote:update", "sample:quote:refreshProduction",
                    "order:productionorder:query", "order:productionorder:transfer", "product:item:query"));
            var example = OpenExamples.select(key);
            assertTrue(example.toString().contains("bomVersion") && example.toString().contains("productionOrderVersion"));
            if (key.startsWith("PUT")) {
                assertTrue(example.get("body").toString().contains("replace=true"));
                assertFalse(example.get("body").toString().contains("price"));
            }
        }
        verifyGrants(routes, "PUT /openapi/sample/quote/labor-cost", Set.of("sample:quote:query", "sample:quote:update", "sample:quote:applyLabor"));
        // 原节点跟踪入口继续要求三类查询和独立跟踪权限。
        String sampleProgress = "GET /openapi/sample/schedule/orders/{id}/progress";
        verifyGrants(routes, sampleProgress,
                Set.of("sample:progress:track", "sample:progress:query", "sample:schedule:query", "sample:order:query"));
        // 显式查看逐次报工才附带单号。原接入方只查汇总时不新增必传参数。
        var progressOperation = operation(docs, sampleProgress);
        // 省略 details 的旧请求无需附带查询参数。
        var details = ((List<?>) progressOperation.get("parameters")).stream().map(p -> (Map<?, ?>) p)
                .filter(p -> "details".equals(p.get("name")) && "query".equals(p.get("in"))).findFirst().orElseThrow();
        assertEquals(false, details.get("required"));
        assertEquals(true, details.get("example"));
        assertEquals(Map.of("details", true), OpenExamples.select(sampleProgress).get("query"));
        assertTrue(progressOperation.get("description").toString().contains("进度单号查看权"));
        // 取本次接口示例返回的第一个节点与人员分组。
        var progressData = (List<?>) ((Map<?, ?>) progressOperation.get("x-response-example")).get("data");
        // 报工示例应覆盖两个业务日，仅含本次允许展示的五个字段。
        var reports = (List<?>) ((Map<?, ?>) progressData.getFirst()).get("reports");
        assertEquals(2, reports.size());
        assertEquals(Set.of("id", "date", "number", "seq", "quantity"), ((Map<?, ?>) reports.getFirst()).keySet());
        assertEquals("4", ((Map<?, ?>) reports.getFirst()).get("quantity"));
        verifyGrants(routes, "GET /openapi/production/schedule/macro-plans",
                Set.of("supply:schedule:query", "supply:schedule:capacityQuery"));
        verifyGrants(routes, "PUT /openapi/order/custom/technical-snapshot",
                Set.of("order:custom:query", "order:custom:update", "order:custom:technical"));
        verifyGrants(routes, "POST /openapi/order/production-order/sample-transfers", Set.of("sample:order:query",
                "sample:order:transferProduction", "order:productionorder:query", "order:productionorder:add"));
        // 投标立项、合同及保证金的批复主体与必需的来源权限各自独立。
        verifyGrants(routes, "PUT /openapi/project/bid/special-approval", Set.of("project:bid:query", "project:bid:special"));
        verifyGrants(routes, "PUT /openapi/project/bid/contract", Set.of("project:bid:query", "project:bid:contract"));
        verifyGrants(routes, "POST /openapi/project/bid/deposit-returns",
                Set.of("project:bid:query", "project:bid:deposit", "support:file:upload"));
        verifyGrants(routes, "PUT /openapi/project/bid/deposit-returns/reversal",
                Set.of("project:bid:query", "project:bid:reverseDeposit"));
        verifyGrants(routes, "PUT /openapi/project/design/allocations", Set.of("project:design:query", "project:design:allocate"));
        verifyGrants(routes, "POST /openapi/order/material-plan/reservations", Set.of("order:materialplan:query",
                "order:materialplan:transfer", "order:productionorder:query", "order:productionorder:transfer"));
        // 件码三个动作都核对装箱查询权，预览不能取得发码或撤回能力。
        verifyGrants(routes, "GET /openapi/sales/order/{id}/piece-codes",
                Set.of("sales:order:query", "sales:order:previewCodes", "stock:packing:query"));
        verifyGrants(routes, "POST /openapi/sales/order/issue-codes",
                Set.of("sales:order:query", "sales:order:issueCodes", "stock:packing:query"));
        verifyGrants(routes, "POST /openapi/sales/order/discard-codes",
                Set.of("sales:order:query", "sales:order:discardCodes", "stock:packing:query"));
        String price = "PUT /openapi/material/pricing/reviews/";
        for (var name : List.of("submit", "withdraw", "approve", "unapprove", "finance", "unfinance", "sync", "unsync")) {
            verifyGrants(routes, price + name, Set.of("material:pricing:query", "material:pricing:" + name));
        }
        var req = new MockHttpServletRequest("PUT", "/openapi/material/pricing/reviews/disable");
        req.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/openapi/material/pricing/reviews/{action}");
        req.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("action", "disable"));
        assertNull(routes.resolve(req, routes.binding(price + "approve").handler()));
        assertThrows(BusinessException.class, () -> routes.binding("POST /openapi/stock/sale/reviews/approve"));
        assertThrows(BusinessException.class, () -> routes.binding("POST /openapi/supply/AccessoryQuality/transitions/shortageCount"));
        assertThrows(BusinessException.class, () -> routes.binding("PUT /openapi/stock/tool/notes"));
        // 检验参数可单独预览打印；此授权不能开启通用读写和工作簿入口。
        String criterion = "/openapi/pageFields/qualityCriterion";
        verifyGrants(routes, "GET " + criterion + "/print-preview", Set.of("quality:criterion:query", "quality:criterion:print"));
        assertThrows(BusinessException.class, () -> routes.binding("GET " + criterion + "/page"));
        assertThrows(BusinessException.class, () -> routes.binding("GET " + criterion + "/export"));
        var tradePrint = "GET /openapi/pageFields/financeTradeFee/print-preview";
        verifyGrants(routes, tradePrint, Set.of("finance:tradefee:query", "finance:tradefee:print"));
        assertTrue(operation(docs, tradePrint).get("description").toString().contains("逐行复核销售出库"));
        assertThrows(BusinessException.class, () -> routes.binding("PUT /openapi/pageFields/financeTradeFee/values"));
        var mapper = io.swagger.v3.core.util.Json.mapper();
        var create = mapper.valueToTree(docs.document("POST /openapi/quality/criterion"))
                .at("/components/schemas/QualityCriterionDTO");
        assertEquals(1, create.at("/properties/copyTree/minItems").asInt());
        assertEquals(200, create.at("/properties/copyTree/maxItems").asInt());
        assertEquals(2, create.at("/oneOf/1/maxProperties").asInt());
        assertTrue(mapper.valueToTree(docs.document("PUT /openapi/quality/criterion"))
                .at("/components/schemas/QualityCriterionDTO/properties/copyTree").isMissingNode());
        for (var module : com.diluxue.diplus.boot.module.system.design.PageModule.values()) {
            String path = "/openapi/pageFields/" + module.name();
            if (module.extensionOnly()) {
                assertThrows(BusinessException.class, () -> routes.binding("PUT " + path + "/values"));
                assertThrows(BusinessException.class, () -> routes.binding("POST " + path + "/import"));
                assertThrows(BusinessException.class, () -> routes.binding("POST " + path + "/webhook-events"));
            }
            String key = "GET " + path + "/print-preview";
            if (com.diluxue.diplus.boot.module.system.design.PrintPreviewService.MODULES.contains(module)) {
                var permissions = new HashSet<>(Set.of(module.queryPermission(), module.prefix + "print"));
                if (module.stock() != null) permissions.add("basic:warehouse:query");
                verifyGrants(routes, key, permissions);
                assertTrue(operation(docs, key).get("x-response-example").toString().contains("documents"));
            } else assertThrows(BusinessException.class, () -> routes.binding(key));
        }
    }

    /**
     * 独立核对引用读取的授权键、参数和示例。备注依赖原报表的组合键，不得接受备注记录主键。
     * @param routes 实际开放目录
     * @param docs 按控制器生成的文档
     */
    private void verifyReferences(OpenRoutes routes, OpenSpecification docs) {
        Set<String> notes = Set.of("stockFinishedNote", "stockMaterialMonthNote", "stockMonthNote", "stockReportNote",
                "stockSummaryNote", "stockWarningNote", "orderTrackNote", "purchaseProgressNote", "cooperationOutsideNote",
                "mpsCostNote", "financeLedgerNote", "financeMonthCost");
        var mapper = io.swagger.v3.core.util.Json.mapper();
        for (PageModule module : PageModule.values()) {
            String path = "/openapi/pageFields/" + module.name() + "/references";
            String key = "GET " + path;
            assertThrows(BusinessException.class, () -> routes.binding("PUT " + path));
            if (notes.contains(module.name())) {
                assertThrows(BusinessException.class, () -> routes.binding(key));
                continue;
            }
            Set<String> required = new HashSet<>(Set.of(module.queryPermission()));
            if (module.projection()) required.add(PageModule.valueOf(module.source).queryPermission());
            if (module.stock() != null || module == PageModule.basicLocation) required.add("basic:warehouse:query");
            if (Set.of(PageModule.productItemRoute, PageModule.productLabel, PageModule.productPattern,
                    PageModule.supplyBom, PageModule.supplySubstitute).contains(module)) required.add("product:item:query");
            if (module == PageModule.productLabel) required.add("product:barcode:query");
            if (module == PageModule.partnerSupplierAddress) required.add("partner:supplier:query");
            if (module == PageModule.annualAllocation) required.add("annual:plan:query");
            if (module == PageModule.productPriceRatio) required.addAll(Set.of("product:category:query", "basic:warehouse:query"));
            if (Set.of(PageModule.attendanceRecord, PageModule.workpaySheet, PageModule.workHours, PageModule.dispatchJob).contains(module))
                required.add("personnel:employee:query");
            if (module == PageModule.personnelCapacity) required.add("personnel:team:query");
            if (Set.of(PageModule.stockIncoming, PageModule.supplyInventory, PageModule.pieceStock).contains(module))
                required.add("basic:warehouse:query");
            if (module == PageModule.stockIncoming) required.add("customer:archive:query");
            if (module == PageModule.pieceStock) required.add("cutting:plan:query");
            if (module == PageModule.workstationPlan) required.add("mps:order:query");
            if (module == PageModule.dispatchJob) required.addAll(Set.of("cutting:plan:query", "process:operation:query"));
            if (module == PageModule.cuttingPlan)
                required.addAll(Set.of("mps:order:query", "order:productionorder:query", "product:item:query"));
            verifyGrants(routes, key, required);
            if (module == PageModule.basicLocation || module == PageModule.partnerSupplierAddress) {
                // 只读行和导出均要求同一关联操作，不扩大定义或写入路径的授权。
                String base = "/openapi/pageFields/" + module.name();
                String owner = module == PageModule.basicLocation ? "basic:warehouse:query" : "partner:supplier:query";
                verifyGrants(routes, "GET " + base + "/page", Set.of(module.queryPermission(), owner));
                verifyGrants(routes, "GET " + base + "/export", Set.of(module.queryPermission(), module.prefix + "export", owner));
                verifyGrants(routes, "GET " + base + "/extensions", Set.of(module.queryPermission()));
                verifyGrants(routes, "PUT " + base + "/values", Set.of(module.queryPermission(), module.updatePermission()));
            }
            var definition = mapper.valueToTree(operation(docs, key));
            assertEquals("10001,10002", definition.at("/x-request-example/query/ids").asText(), key);
            assertEquals("list", definition.at("/x-request-example/query/view").asText(), key);
            var data = definition.at("/x-response-example/data");
            assertTrue(data.at("/rows/0/id").isTextual(), key);
            assertEquals("已核对", data.at("/rows/0/values").path(data.at("/columns/0/code").asText()).asText(), key);
            assertFalse(data.toString().contains("options"), key);
            assertFalse(data.toString().contains("extensions"), key);
            // 每份授权说明须能单独核对人员权限和额外来源。
            String text = definition.get("description").asText();
            assertTrue(text.contains("独立授权") && text.contains("/extensions"), key);
            assertTrue(text.contains("system:user:query") && text.contains("systemUser.realName"), key);
            assertTrue(text.contains("含重复项") && text.contains("list") && text.contains("detail") && text.contains("主表字段"), key);
            if (module.stock() != null) assertTrue(text.contains("basicWarehouse.name"), key);
            // 确认依赖的真实字段和独立接口出现在对应文档中。
            var expected = switch (module) {
                case annualPlan -> List.of("GET /openapi/product/item/options", "GET /openapi/product/category/list");
                case annualAllocation -> List.of("GET /openapi/annual/plan/{id}");
                case attendanceRecord -> List.of("GET /openapi/business/personnel/employees/{id}", "personnelEmployee.name");
                case workHours -> List.of("GET /openapi/business/personnel/employees/options", "workHours.employeeId");
                case workpaySheet -> List.of("GET /openapi/performance/account/page", "workpaySheet.employeeId");
                case personnelCapacity -> List.of("personnelCapacity.teamId", "personnelTeam.name");
                case basicLocation -> List.of("basic:warehouse:query", "所属仓库");
                case partnerSupplierAddress -> List.of("partner:supplier:query", "partnerSupplier.name", "partnerSupplierAddress.supplierId");
                case partnerFactory, partnerSupplier -> List.of("身份扩展", "冲突身份");
                case pieceStock -> List.of("GET /openapi/basic/warehouse/tree", "GET /openapi/cutting/plan/tickets", "GET /openapi/partner/factory/page");
                case workstationPlan -> List.of("GET /openapi/mps/order/{id}");
                case workstationEquipment -> List.of("GET /openapi/workstation/equipment/{id}");
                case dispatchJob -> List.of("GET /openapi/cutting/plan/tickets", "GET /openapi/process/operation/options", "GET /openapi/business/personnel/employees/options");
                case costShare -> List.of("GET /openapi/cost/share/{id}");
                case financeBook, financeTemplate, financeVoucher -> List.of("GET /openapi/accounting/" + module.kind + "/{id}");
                case financeTradeFee -> List.of("GET /openapi/finance/tradefee/{id}");
                case productPriceRatio -> List.of("GET /openapi/basic/warehouse/tree", "GET /openapi/product/category/list");
                case srmRelation, srmRelationChange, srmScore, partnerAccountChange -> List.of("GET /openapi/partner/supplier/page", "GET /openapi/partner/factory/page");
                case materialPlan -> List.of("materialPlan.orderNo", "productionOrder.orderNo", "productionOrder.status");
                case supplyInventory -> List.of("supplyInbound.warehouseId", "supplyInbound.materialId", "basicWarehouse.code",
                        "basicWarehouse.name", "已过账", "创建人或部门范围", "在用可见");
                case productBarcode, productPrice -> List.of(module.name() + ".itemId", "productItem.code", "productItem.skus");
                case productItemRoute, supplyBom, supplySubstitute -> List.of("productItem.code", "productItem.name");
                case orderTask -> List.of("orderTask.productionId", "order:productionorder:query", "adjustmentStatus");
                case mpsOrder -> List.of("mpsOrder.lines", "mpsOrder.productionId", "productionOrderLine.itemId", "productItem.code");
                case materialPricing -> List.of("materialPricing.materialId", "供应商", "币种");
                case finishedInspection -> List.of("mps:order:query", "sample:order:query", "productItem.code", "productItem.name");
                case qualityPlan -> List.of("qualityPlan.brandId", "qualityPlan.categoryId");
                case noticeFabric, noticeAccessory -> List.of("sourceType", "sourceId", "物料计划", "加工");
                case supplyFabricDelivery, supplyAccessoryDelivery -> List.of("采购单", "物料编码");
                case supplyFabricQuality, supplyAccessoryQuality -> List.of("独立物料", "送货", "收货", "入库");
                default -> List.<String>of();
            };
            // 缺失关联字段或路径时，同时报告被测入口和具体依赖。
            for (String note : expected) assertTrue(text.contains(note), key + " " + note);
        }
    }

    /**
     * 执行流程：从真实 MVC 请求解析每一项来源 -> 区分组合备注与可授权路径 -> 复核说明中的依赖路径。
     * @param mvc 已登记业务处理器的映射
     * @param routes 实际开放目录
     * @param docs 单项接口文档
     * @throws Exception MVC 匹配失败
     */
    private void verifyReferenceMappings(RequestMappingHandlerMapping mvc, OpenRoutes routes, OpenSpecification docs) throws Exception {
        // 禁止使用报表备注主键，非模块的表名、未登记的大小写别名也不能变成授权键。
        var names = new ArrayList<>(Arrays.stream(PageModule.values()).map(Enum::name).toList());
        names.addAll(List.of("report_note", "ProductSize", "unknown"));
        var dependencies = java.util.regex.Pattern.compile("GET /openapi/[a-zA-Z0-9_/{}-]+");
        for (String name : names) {
            // 使用 MVC 实际提取的路径变量，不向处理器传入预选模块。
            String path = "/openapi/pageFields/" + name + "/references";
            var request = new MockHttpServletRequest("GET", path);
            ServletRequestPathUtils.parseAndCache(request);
            var chain = mvc.getHandler(request);
            assertNotNull(chain, path);
            var matched = routes.resolve(request, (HandlerMethod) chain.getHandler());
            if (Arrays.stream(PageModule.values()).noneMatch(module -> module.name().equals(name) && module.references())) {
                assertNull(matched, path);
                continue;
            }
            // 解析结果必须为该资源自己的 GET，文档披露的每个关联接口也须真实存在。
            assertNotNull(matched, path);
            assertEquals("GET " + path, matched.key());
            var text = operation(docs, matched.key()).get("description").toString();
            var related = dependencies.matcher(text);
            while (related.find()) {
                String key = related.group();
                assertEquals(key, routes.binding(key).route().key(), path);
            }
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
        for (String key : List.of("PUT /openapi/material/pricing/reviews/finance", "POST /openapi/stock/sale/reviews/priceReview",
                "POST /openapi/stock/transfer/batch-transitions/post", "POST /openapi/stock/sale/transitions/forceapprove",
                "POST /openapi/stock/transfer/frame-previews", "POST /openapi/stock/otherout/frame-previews",
                "POST /openapi/stock/count/scan-previews", "POST /openapi/stock/incoming/direct-receipts",
                "PUT /openapi/stock/packing/actions/combine", "PUT /openapi/stock/packing/actions/uncombine",
                "POST /openapi/cutting/plan/batches", "POST /openapi/pieces/stock/cutIn/batches",
                "GET /openapi/pageFields/stockRoll/print-preview", "POST /openapi/supply/FabricQuality/transitions/shortageCount",
                "GET /openapi/stock/count/page", "GET /openapi/stock/summary/page",
                "GET /openapi/cooperation/outside/page", "GET /openapi/cooperation/outside/events",
                "POST /openapi/cooperation/refund", "POST /openapi/cooperation/consume/transitions/post",
                "GET /openapi/basic/warehouse-rule/recommendation", "GET /openapi/basic/warehouse-rule/options",
                "POST /openapi/stock/selfin", "GET /openapi/stock/selfin/options/progressId",
                "GET /openapi/stock/allocate/10001/ratios", "PUT /openapi/stock/allocate/ratios",
                "POST /openapi/stock/allocate/ratio-dispatches",
                "POST /openapi/stock/factoryreject", "GET /openapi/stock/allocate/page",
                "POST /openapi/stock/salereturn/transitions/post", "GET /openapi/stock/month/page",
                "POST /openapi/stock/month/closures", "POST /openapi/stock/month/reversals",
                "POST /openapi/supply/FabricQuality", "POST /openapi/supply/AccessoryQuality/transitions/approve",
                "POST /openapi/finance/payableopening/transitions/post", "GET /openapi/finance/advance/partnerId/options",
                "POST /openapi/finance/receivableadjust/imports", "PUT /openapi/product/barcode/status",
                "POST /openapi/finance/advance/matches/transitions/confirm", "POST /openapi/finance/payableexpense/matches/transitions/void",
                "POST /openapi/stock/allocate/transitions/close", "POST /openapi/stock/allocate/transitions/reopen",
                "POST /openapi/supply/FabricQuality/batches", "GET /openapi/supply/AccessoryQuality/inspection-sources",
                "GET /openapi/supply/Receipt/10001/links", "GET /openapi/sample/loan/10001/returns",
                "PUT /openapi/product/barcode/approval", "GET /openapi/product/customer-price/quote",
                "GET /openapi/product/item/10001/usage", "GET /openapi/order/production-order/10001/transfer-preview",
                "PUT /openapi/product/price/revocation",
                "GET /openapi/stock/selfin/10001/row-fields/export", "GET /openapi/stock/selfin/import-template",
                "POST /openapi/stock/sale/transitions/post", "POST /openapi/stock/safety/transitions/post",
                "GET /openapi/sales/order/page", "POST /openapi/sales/order/transitions/approve",
                "GET /openapi/sales/order/10001/quotas", "POST /openapi/sales/order/imports",
                "GET /openapi/supply/AccessoryQuality/aql", "POST /openapi/supply/FabricDelivery/deliveries",
                "GET /openapi/finance/receipt/origins", "POST /openapi/finance/payablestatement/transitions/settle",
                "POST /openapi/sample/quote/batches", "POST /openapi/sample/schedule/plans", "GET /openapi/sample/loan/pieces",
                "GET /openapi/stock/roll/10001/row-fields/export", "GET /openapi/stock/otherin/import-template",
                "GET /openapi/mps/order/options", "POST /openapi/mps/order/transitions/approve",
                "GET /openapi/mps/order/suit/candidates", "POST /openapi/mps/order/suit",
                "GET /openapi/cooperation/material/10001/approval-plan", "POST /openapi/notice/accessory/transitions/autoAllot",
                "POST /openapi/sample/loan/10001/row-fields/import", "GET /openapi/sales/order/10001/row-fields/export",
                "POST /openapi/notice/fabric/transitions/allocate", "POST /openapi/notice/accessory/transitions/transfer",
                "POST /openapi/notice/fabric/10001/row-fields/import", "GET /openapi/mps/order/10001/row-fields/export",
                "GET /openapi/notice/accessory/import-columns", "POST /openapi/finance/prepayment/matches/transitions/confirm",
                "GET /openapi/order/purchase-progress/page", "GET /openapi/stock/material-month/page", "GET /openapi/workday/estimates",
                "GET /openapi/mps/order/executions", "GET /openapi/order/track/page", "GET /openapi/finance/ledger/page",
                "GET /openapi/cooperation/material/10001/progress", "POST /openapi/cooperation/process/adjustments/approve",
                "POST /openapi/cooperation/buy/adjustments", "GET /openapi/supply/Receipt/statistics",
                "GET /openapi/supply/FabricQuality/statistics", "GET /openapi/order/task/options",
                "GET /openapi/quality/finished/preview", "GET /openapi/quality/plan/baselines", "GET /openapi/material/pricing/matches",
                "GET /openapi/stock/warning/purchases/10001", "POST /openapi/order/accessory-purchase/warnings/10001",
                "GET /openapi/finance/ledger/exports", "POST /openapi/production/schedule/splits", "POST /openapi/mps/cost/confirm")) {
            // Mock 请求只调用映射器，不调用业务处理器。
            String[] parts = key.split(" ");
            var request = new MockHttpServletRequest(parts[0], parts[1]);
            // 文件预览注册了 multipart/form-data 限制，缺失请求类型时 MVC 在进入授权解析前便会拒绝。
            if (key.endsWith("/row-fields/import")) request.setContentType("multipart/form-data");
            ServletRequestPathUtils.parseAndCache(request);
            var chain = mvc.getHandler(request);
            assertNotNull(chain, key);
            var route = routes.resolve(request, (HandlerMethod) chain.getHandler());
            if (key.contains("/safety/") || key.contains("/buy/adjustments") || key.endsWith("/Receipt/statistics")) assertNull(route, key);
            else {
                assertNotNull(route, key);
                // 实际主键和选择字段由同一业务处理器校验，授权目录只保留路径模板。
                assertEquals(key.replace("/10001", "/{id}").replace("/options/progressId", "/options/{field}")
                        .replace("/partnerId/options", "/{field}/options"), route.key());
            }
        }
        // 销售出库的整组凭图沿用原路径，不公开附图预览、存储列或改变入库单约定。
        for (var verb : List.of("POST", "PUT")) {
            var body = operation(docs, verb + " /openapi/stock/sale").get("requestBody").toString();
            assertTrue(body.contains("receiptImages"));
            assertFalse(body.contains("receiptImageExtras") || body.contains("receiptPreviews"));
            assertFalse(operation(docs, verb + " /openapi/stock/selfin").get("requestBody").toString().contains("receiptImages"));
        }
        var proof = operation(docs, "GET /openapi/stock/sale/{id}").get("x-response-example").toString();
        assertTrue(proof.contains("receiptImages") && proof.contains("10019"));
        assertFalse(proof.contains("receiptPreviews") || proof.contains("receiptImageExtras"));
        assertFalse(operation(docs, "GET /openapi/stock/sale/page").get("x-response-example").toString().contains("receiptImages"));
        // 仅按已展开的接口授权，不能出现正则变量或跨模块共享的动作。
        var categories = routes.groups("", "").stream().filter(g -> "仓储与库存".equals(g.category()))
                .map(OpenRoutes.Group::name).toList();
        assertEquals(21, StockKind.values().length);
        assertEquals(6, StockReportKind.values().length);
        for (var document : StockKind.values()) {
            String path = "/openapi/stock/" + document.name();
            assertTrue(categories.contains(document.title), path);
            var expected = documentKeys(path, document.resource, document != StockKind.safety);
            if (document == StockKind.count) {
                expected.add("POST " + path + "/transitions/submit");
                expected.add("POST " + path + "/transitions/withdraw");
            }
            if (document == StockKind.transfer || document == StockKind.sale) {
                expected.add("POST " + path + "/transitions/forceapprove");
            }
            if (document == StockKind.roll || document == StockKind.otherin) {
                expected.add("POST " + path + "/transitions/stopcode");
                expected.add("POST " + path + "/transitions/startcode");
            }
            if (document == StockKind.allocate) {
                // 配货关闭、重开均为独立动作，不能给销售等其他单据注册。
                expected.add("POST " + path + "/transitions/close");
                expected.add("POST " + path + "/transitions/reopen");
            }
            for (var route : routes.module(document.title, "", "")) {
                String key = route.key();
                if (!OpenRoutes.stockController(routes.binding(key).handler().getBeanType()) && !key.contains("/pageFields/")) {
                    // 专用复核和工作簿使用自己的动作，逐个验证必要授权。
                    verifyDedicatedAction(routes, key);
                    continue;
                }
                if (key.endsWith("/print-preview")) {
                    verifyGrants(routes, key, Set.of(document.permission + "query", "basic:warehouse:query", document.permission + "print"));
                    continue;
                }
                assertTrue(expected.remove(key), key);
                // 校验每一项必需权限，不允许错误地添加来源转单权。
                var grants = new HashSet<>(List.of(document.permission + "query", "basic:warehouse:query"));
                if (key.contains("/transitions/")) grants.add(document.permission + key.substring(key.lastIndexOf('/') + 1));
                if (key.contains("/export")) grants.add(document.permission + "export");
                if (key.contains("/import")) grants.add(document.permission + "import");
                if (key.equals("POST " + path) || key.contains(path + "/import")) grants.add(document.permission + "add");
                if (key.startsWith("PUT ") || key.endsWith("/import")) grants.add(document.permission + "update");
                // 固定来源单据写入与导入缺转单权必须拒绝。销售可选承接配货，由业务服务逐行核验。
                if (Set.of(StockKind.selfin, StockKind.factoryreject, StockKind.salereturn).contains(document)
                        && (key.equals("POST " + path) || key.startsWith("PUT ") || key.contains("/import"))) {
                    grants.add(document.permission + "transfer");
                    // 去掉转单权后，即使持有新增或修改权也必须拒绝。
                    assertFalse(route.allowed(route.permissions().stream().filter(p -> !p.endsWith(":transfer")).toList()), key);
                }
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
            assertEquals(document.stocktake(), line.containsKey("eventMark"));
            assertEquals(document.lot() && document != StockKind.salereturn, line.containsKey("lotId"));
            // 区分入库规格候选、销售行规格筛选和调拨扫码，不能因共用 Lookup 跨单据发布。
            var option = operation(docs, "GET " + path + "/options/{field}");
            var query = verifyReceiptOptions(option, document == StockKind.selfin || document == StockKind.otherin, path);
            var notes = option.get("description").toString();
            assertFalse(query.contains("editingId"), path);
            assertEquals(document == StockKind.sale || document == StockKind.allocate, query.contains("skuId"), path);
            assertEquals(document == StockKind.transfer, query.contains("materialCode"), path);
            assertEquals(document == StockKind.transfer, notes.contains("不得同时传 barcode、parent 或 keyword"), path);
            assertEquals(document == StockKind.selfin, notes.contains("GET /openapi/dispatch/jobs/options"), path);
            assertEquals(document.warehouseTransfer(), notes.contains("targetBinId 的 warehouseId"), path);
            assertEquals(document == StockKind.safety || document == StockKind.otherin, optionSelectors(option).contains("color"), path);
            if (document == StockKind.safety) assertTrue(query.contains("parent") && notes.contains("color 的 parent"), path);
            if (document == StockKind.salereturn || document == StockKind.factoryreject) {
                // 退货接口用主键，Excel 用标签。候选示例必须锁定对应仓和客户或工厂。
                String field = document == StockKind.salereturn ? "sourceLineId" : "factoryId";
                assertNotEquals(row.get(field), (document == StockKind.salereturn ? line : create).get(field));
                // 真实查询示例需要同时提供父记录和仓库。
                var request = (Map<?, ?>) option.get("x-request-example");
                assertEquals(Map.of("parent", "10003", "warehouseId", "10005"), request.get("query"));
                assertTrue(request.get("url").toString().endsWith(document == StockKind.salereturn ? "/sourceLineId" : "/lotId"));
            }
            if (document == StockKind.selfin) {
                // 自制入库导入按报工号识别，界面按报工主键，款号与尺码等从来源取得。
                assertNotEquals(row.get("progressId"), line.get("progressId"));
                assertEquals(Set.of("progressId", "skuId", "binId", "quantity"), line.keySet());
                assertFalse(row.containsKey("materialId"));
            } else if (!document.lot()) assertNotEquals(line.containsKey("materialId"), line.containsKey("styleId"));
            assertTrue(Collections.disjoint(document.derived, line.keySet()));
        }
        for (var report : StockReportKind.values()) {
            // 报表不申请业务单据修改和无关报表授权。
            String path = "/openapi/stock/" + report.name();
            assertTrue(categories.contains(report.title), path);
            boolean notes = Set.of("warning", "report", "summary", "finished").contains(report.name());
            assertEquals(notes, routes.module(report.title, "", "").stream().anyMatch(r -> r.key().equals("PUT " + path + "/notes")), path);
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
            // 只有收发存支持秒级截止，必须示范如何携带对应的结束日期。
            assertEquals(report == StockReportKind.report ? Set.of("lotId", "pageNum", "pageSize", "dateEnd", "endTime")
                    : Set.of("lotId", "pageNum", "pageSize"), ((Map<?, ?>) request.get("query")).keySet());
            for (String suffix : List.of("/page", "/events", "/exports")) {
                // 同一查询模型下的其他报表不应收到无效选项。
                assertEquals(report == StockReportKind.report, operation(docs, "GET " + path + suffix)
                        .get("parameters").toString().contains("name=endTime"), path + suffix);
            }
        }
    }

    /**
     * 执行流程：核对调拨白名单及拒绝分支 -> 对照分箱、扫码、工票、来料的独立权限和版本样例。
     * @param routes 真实应用授权目录
     * @param docs 独立业务接口契约
     */
    private void verifyStockBatches(OpenRoutes routes, OpenSpecification docs) {
        // 批量权限以实际动作展开，不继承同一单据的全部单张动作。
        String prefix = "/openapi/stock/transfer/batch-transitions/";
        for (String action : List.of("approve", "post", "reverse", "void")) {
            // 对照每个授权键中的单据、仓库和独立动作。
            verifyGrants(routes, "POST " + prefix + action, Set.of("stock:transfer:query", "basic:warehouse:query", "stock:transfer:" + action));
            assertEquals(2, ((List<?>) stockRequest(docs, prefix + action).get("documents")).size());
        }
        // 单张强审不能借用批量路径执行，即使实际请求能够匹配路径变量。
        var rejected = new MockHttpServletRequest("POST", prefix + "forceapprove");
        rejected.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, prefix + "{transition}");
        rejected.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("transition", "forceapprove"));
        assertNull(routes.resolve(rejected, routes.binding("POST " + prefix + "approve").handler()));
        assertThrows(BusinessException.class, () -> routes.binding("POST " + prefix + "forceapprove"));
        // 保护冲销确认与原流转的授权边界，版本必传，禁止混入来源单号或库存。
        var impactKey = "GET /openapi/stock/transfer/{id}/reverse-impact";
        verifyGrants(routes, impactKey, Set.of("stock:transfer:query", "stock:transfer:reverse", "basic:warehouse:query"));
        var impact = operation(docs, impactKey);
        assertTrue(impact.get("description").toString().contains("GET /openapi/stock/transfer/{id}"));
        assertTrue(((List<?>) impact.get("parameters")).stream().anyMatch(p -> p instanceof Map<?, ?> param
                && "version".equals(param.get("name")) && "query".equals(param.get("in")) && Boolean.TRUE.equals(param.get("required"))));
        var impactExample = OpenExamples.select(impactKey);
        assertEquals(Map.of("version", 3), impactExample.get("query"));
        assertEquals(Map.of("id", "10001", "version", 3, "statusAfter", "APPROVED", "lineCount", 2,
                "followUp", "VOID_TO_RELEASE"), impactExample.get("data"));
        assertThrows(BusinessException.class, () -> routes.binding("POST /openapi/stock/transfer/{id}/reverse-impact"));
        // 扫码和整框、销售分箱和直接收货各自授权。
        verifyGrants(routes, "POST /openapi/stock/count/scan-previews", Set.of("stock:count:query", "stock:count:scan"));
        verifyGrants(routes, "POST /openapi/stock/count/frame-previews", Set.of("stock:count:query", "stock:count:scanFrame", "stock:frame:query"));
        verifyGrants(routes, "POST /openapi/stock/transfer/scan-previews", Set.of("stock:transfer:query", "stock:transfer:scan"));
        verifyGrants(routes, "POST /openapi/stock/transfer/frame-previews", Set.of("stock:transfer:query", "stock:transfer:scan", "stock:frame:query"));
        verifyGrants(routes, "POST /openapi/stock/otherout/frame-previews", Set.of("stock:otherout:query", "stock:frame:query", "basic:warehouse:query"));
        // 配比读取、编辑和按保存配比转出分别授权，临时箱容无法替代原方案。
        var readRatio = "GET /openapi/stock/allocate/{id}/ratios";
        var editRatio = "PUT /openapi/stock/allocate/ratios";
        var dispatchRatio = "POST /openapi/stock/allocate/ratio-dispatches";
        verifyGrants(routes, readRatio, Set.of("stock:allocate:query", "basic:warehouse:query"));
        verifyGrants(routes, editRatio, Set.of("stock:allocate:query", "basic:warehouse:query", "stock:allocate:update", "stock:allocate:ratio"));
        verifyDedicatedAction(routes, dispatchRatio);
        var example = (Map<?, ?>) OpenExamples.select(editRatio).get("body");
        assertEquals(false, example.get("clear"));
        assertEquals(2, ((List<?>) example.get("groups")).size());
        assertEquals(Set.of("id", "version"), stockRequest(docs, "/openapi/stock/allocate/ratio-dispatches").keySet());
        assertTrue(operation(docs, editRatio).get("description").toString().contains("stockAllocate.ratios"));
        assertTrue(operation(docs, dispatchRatio).get("description").toString().contains("POST /openapi/stock/sale"));
        assertEquals(true, stockRequest(docs, "/openapi/stock/allocate/packages").get("combineAllocations"));
        assertFalse(stockRequest(docs, "/openapi/stock/allocate/shipments").containsKey("combineAllocations"));
        verifyGrants(routes, "POST /openapi/stock/incoming/direct-receipts", Set.of("stock:incoming:query", "stock:incoming:directReceive"));
        verifyGrants(routes, "PUT /openapi/stock/packing/actions/combine", Set.of("stock:packing:query", "stock:packing:combine", "stock:packing:post"));
        verifyGrants(routes, "PUT /openapi/stock/packing/actions/uncombine", Set.of("stock:packing:query", "stock:packing:uncombine", "stock:packing:reverse"));
        // 单张和批办的授权键单独登记，不能默认共享给外部应用。
        verifyGrants(routes, "POST /openapi/cutting/plan/batches", Set.of("cutting:plan:query", "cutting:plan:add", "cutting:plan:batch"));
        for (String action : List.of("cutIn", "semiIn", "approve", "unapprove", "post", "reverse", "void")) {
            // 只有创建入库专账用 POST，状态处理采用 PUT。
            String method = action.endsWith("In") ? "POST" : "PUT";
            verifyGrants(routes, method + " /openapi/pieces/stock/" + action + "/batches", Set.of("pieces:stock:query", "pieces:stock:" + action));
        }
    }

    /**
     * 执行流程：逐个枚举财务单据 -> 核对真实路径和互斥权限 -> 对照写入、选项和账务示例。
     * @param routes MVC 授权目录
     * @param docs 单接口文档
     */
    private void verifyFinance(OpenRoutes routes, OpenSpecification docs) {
        // 财务独立于样衣工资和应付结算，不能再使用未展开的动态类型。
        assertEquals(12, FinanceKind.values().length);
        // 独立校验合并来源、跨期余额、分票及凭据，避免共用单头契约遗漏专用操作。
        verifyAccountingActions(routes, docs);
        // 真实处理器使用独立的 matchAction。跨单据及伪造的原单动作不得复用同一个核销授权。
        var handler = routes.binding("POST /openapi/finance/advance/matches/transitions/confirm").handler();
        var request = new MockHttpServletRequest("POST", "/openapi/finance/advance/matches/transitions/confirm");
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/openapi/finance/{kind}/matches/transitions/{matchAction}");
        request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("kind", "receivableopening", "matchAction", "confirm"));
        assertNull(routes.resolve(request, handler));
        request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("kind", "advance", "matchAction", "approve"));
        assertNull(routes.resolve(request, handler));
        for (var document : FinanceKind.values()) {
            // 对照整单、明细、流转和页面字段，不允许开放删除动作。
            String path = "/openapi/finance/" + document.name();
            var expected = documentKeys(path, document.resource, true);
            expected.remove("POST " + path + "/transitions/delete");
            expected.remove("GET " + path + "/options/{field}");
            expected.add("GET " + path + "/{field}/options");
            expected.add("GET " + path + "/partners/{id}/subject");
            if (document != FinanceKind.payout && document != FinanceKind.receipt) {
                expected.add("GET " + path + "/{id}/matches");
                expected.add("GET " + path + "/{id}/matches/exports");
            } else {
                assertThrows(RuntimeException.class, () -> routes.binding("GET " + path + "/{id}/matches"));
            }
            boolean statement = document == FinanceKind.payablestatement || document == FinanceKind.receivablestatement;
            boolean linked = statement || document == FinanceKind.payout || document == FinanceKind.receipt || document == FinanceKind.prepayment;
            if (linked) expected.add("GET " + path + "/origins");
            if (statement) {
                expected.add("POST " + path + "/transitions/settle");
                expected.add("POST " + path + "/transitions/unsettle");
            }
            // 仅异常费用、预收和预付款可发起，关闭任何一个动作都应阻止对应路由。
            var matching = new LinkedHashMap<String, String>();
            if (document == FinanceKind.payableexpense || document == FinanceKind.advance || document == FinanceKind.prepayment) {
                matching.put("GET " + path + "/{id}/matches/candidates", "matchAdd");
                matching.put("POST " + path + "/matches", "matchAdd");
                matching.put("PUT " + path + "/matches", "matchUpdate");
                matching.put("POST " + path + "/matches/transitions/confirm", "matchConfirm");
                matching.put("POST " + path + "/matches/transitions/withdraw", "matchWithdraw");
                matching.put("POST " + path + "/matches/transitions/void", "matchVoid");
                expected.addAll(matching.keySet());
                // 独立核销动作不得提交整张财务单。
                var input = stockRequest(docs, path + "/matches");
                assertEquals(Set.of("sourceId", "targetId", "sourceVersion", "targetVersion", "amount"), input.keySet());
                assertNotEquals(input.get("sourceId"), input.get("targetId"));
                // 双向历史示例须匹配发起凭据，避免把预付款错当成异常费用。
                var result = (Map<?, ?>) operation(docs, "GET " + path + "/{id}/matches/candidates").get("x-response-example");
                assertEquals(document.name(), ((Map<?, ?>) ((List<?>) result.get("data")).getFirst()).get("sourceKind"));
                assertEquals(Set.of("id", "version"), stockRequest(docs, path + "/matches/transitions/confirm").keySet());
            }
            // 各单据使用独立权限前缀，去除任一必要项都应拒绝。
            for (var route : routes.module(document.title, "", "")) {
                // 由具体路径反推必要权限，避免复用注册逻辑造成同错同过。
                String key = route.key();
                if (!OpenRoutes.financeController(routes.binding(key).handler().getBeanType()) && !key.contains("/pageFields/")) {
                    verifyDedicatedAction(routes, key);
                    continue;
                }
                if (key.endsWith("/print-preview")) {
                    verifyGrants(routes, key, Set.of(document.permission + "query", document.permission + "print"));
                    continue;
                }
                assertTrue(expected.remove(key), key);
                var grants = new HashSet<>(List.of(document.permission + "query"));
                if (key.endsWith("/subject")) grants.add("supply:subject:query");
                if (key.contains("/matches")) {
                    // 原单的 update、void 等权限不能替代核销授权。
                    grants.add(document.permission + "matchQuery");
                    if (matching.containsKey(key)) grants.add(document.permission + matching.get(key));
                    if (key.endsWith("/exports")) grants.add(document.permission + "export");
                    verifyGrants(routes, key, grants);
                    continue;
                }
                if (key.endsWith("/webhook-events")) grants.addAll(List.of("design:" + document.resource + ":webhook", "system:webhook:send"));
                if (key.contains("/transitions/")) grants.add(document.permission + key.substring(key.lastIndexOf('/') + 1));
                if (key.contains("/export")) grants.add(document.permission + "export");
                if (key.contains("/import")) grants.add(document.permission + "import");
                if (key.startsWith("PUT ") || key.endsWith("/import")) grants.add(document.permission + "update");
                if (key.equals("POST " + path) || key.contains(path + "/import")) grants.add(document.permission + "add");
                if (linked && (key.endsWith("/origins") || grants.contains(document.permission + "add")
                        || grants.contains(document.permission + "update"))) grants.add(document.permission + "source");
                // 目录漏项、额外操作和放宽为任一权限均须报告具体授权键。
                verifyGrants(routes, key, grants);
            }
            assertTrue(expected.isEmpty(), expected.toString());
            // 业务输入不能带上只读合计或未经授权的收款账户。
            var create = stockRequest(docs, path);
            var line = (Map<?, ?>) ((List<?>) create.get("lines")).getFirst();
            assertEquals(document == FinanceKind.advance || document == FinanceKind.payout || document == FinanceKind.receipt
                            || document == FinanceKind.prepayment,
                    create.containsKey("accountId"));
            assertEquals(document.payable ? "SUPPLIER" : "CUSTOMER", create.get("partnerType"));
            // 分期销售预收的来源定位与额度版本由独立字段接收，其他单据不得附带。
            var headers = new HashSet<>(document.headers);
            if (document == FinanceKind.advance) {
                headers.addAll(List.of("advanceSalesId", "advanceSalesVersion", "advancePoolVersion", "contractNo"));
                assertEquals("10001", create.get("advanceSalesId"));
                assertEquals(0, create.get("advanceSalesVersion"));
                assertEquals(1, create.get("advancePoolVersion"));
                assertEquals("HT-01", create.get("contractNo"));
            }
            assertTrue(create.keySet().stream().allMatch(k -> "lines".equals(k) || headers.contains(k)), path);
            var allowed = new HashSet<>(document.columns);
            if (linked) {
                allowed.add("sourceVersion");
                assertInstanceOf(Integer.class, line.get("sourceVersion"));
                assertTrue(document.sourceTypes().contains(line.get("sourceType")));
                var origins = (Map<?, ?>) operation(docs, "GET " + path + "/origins").get("x-response-example");
                var source = (Map<?, ?>) ((List<?>) origins.get("data")).getFirst();
                for (String property : List.of("sourceType", "sourceId", "sourceVersion")) assertEquals(source.get(property), line.get(property));
            }
            assertTrue(allowed.containsAll(line.keySet()));
            // Excel 与业务输入分别使用标签和主键。
            var imported = (Map<?, ?>) ((List<?>) stockRequest(docs, path + "/imports").get("rows")).getFirst();
            var row = (Map<?, ?>) imported.get("data");
            for (String key : document.required) {
                assertInstanceOf(String.class, (document.headers.contains(key) ? create : line).get(key), path + "/" + key);
                assertInstanceOf(String.class, row.get(key), path + "/" + key);
            }
            assertNotEquals(row.get("partnerId"), create.get("partnerId"));
            // 展示示例中的往来类型需与实际选择器一致。
            var options = operation(docs, "GET " + path + "/{field}/options");
            assertEquals(Map.of("partnerType", create.get("partnerType")), ((Map<?, ?>) options.get("x-request-example")).get("query"));
            var selectors = new ArrayList<>(List.of("partnerId", "currencyId", "subjectId"));
            if (document.hasAccount()) selectors.add("accountId");
            if (document == FinanceKind.payableexpense) {
                selectors.addAll(List.of("fabricPurchaseId", "accessoryPurchaseId", "processId", "processInId"));
                String upload = "POST " + path + "/{field}/uploads";
                String read = "GET " + path + "/{field}/files/{fileId}";
                verifyGrants(routes, upload, Set.of(document.permission + "query", "support:file:upload"));
                verifyGrants(routes, read, Set.of(document.permission + "query"));
                var write = operation(docs, upload);
                var stream = operation(docs, read);
                for (var entry : List.of(write, stream)) {
                    assertEquals(List.of("imageFileId1", "imageFileId2"), optionSelectors(entry));
                    var example = (Map<?, ?>) entry.get("x-request-example");
                    assertEquals(Map.of("documentId", "10001"), example.get("query"));
                    assertTrue(example.get("url").toString().contains("/imageFileId1/"));
                }
                var post = (Map<?, ?>) write.get("x-request-example");
                assertEquals("multipart/form-data", post.get("contentType"));
                assertEquals(Map.of("file", "@receipt.png"), post.get("body"));
                var data = (Map<?, ?>) ((Map<?, ?>) write.get("x-response-example")).get("data");
                assertEquals(Map.of("id", "10008", "fileName", "receipt.png", "fileSize", 2048, "fileType", "png"), data);
                assertEquals(path + "/imageFileId1/files/" + data.get("id"), ((Map<?, ?>) stream.get("x-request-example")).get("url"));
                assertTrue(stream.get("x-response-example").toString().contains("image/png"));
                assertFalse(stream.toString().contains("demo.xlsx"));
            }
            assertEquals(selectors, optionSelectors(options));
            assertEquals(Map.of("id", "10001", "version", 1), stockRequest(docs, path + "/transitions/post"));
        }
    }

    /**
     * 执行流程：逐项去除费用和分摊权限验证拒绝 -> 核对私有图片格式与主键 ->
     * 对照合并来源、按方数分摊、发票及截至时点请求，防止示例混用不兼容的单笔字段。
     * @param routes 实际控制器生成的授权目录
     * @param docs 每个操作独立生成的契约
     */
    private void verifyAccountingActions(OpenRoutes routes, OpenSpecification docs) {
        // 累计分摊只读，不借用重算或过账权限。上传凭据须同时有文件上传权。
        verifyGrants(routes, "GET /openapi/cost/share/{id}/allocations", Set.of("cost:share:query"));
        verifyGrants(routes, "POST /openapi/finance/tradefee/attachments/uploads",
                Set.of("finance:tradefee:query", "support:file:upload"));
        verifyGrants(routes, "GET /openapi/finance/tradefee/attachments/files/{fileId}", Set.of("finance:tradefee:query"));
        // 预览文件须与上传成功后取得的主键关联，不可使用普通 Excel 下载响应。
        var upload = operation(docs, "POST /openapi/finance/tradefee/attachments/uploads");
        // 取实际预览操作，避免用硬编码文件 URL 验证另一个附件入口。
        var stream = operation(docs, "GET /openapi/finance/tradefee/attachments/files/{fileId}");
        // 上传结果只允许传递四项脱敏元数据。
        var file = (Map<?, ?>) ((Map<?, ?>) upload.get("x-response-example")).get("data");
        assertEquals(Set.of("id", "fileName", "fileSize", "fileType"), file.keySet());
        assertEquals("/openapi/finance/tradefee/attachments/files/" + file.get("id"),
                ((Map<?, ?>) stream.get("x-request-example")).get("url"));
        assertTrue(stream.get("x-response-example").toString().contains("image/png"));
        assertTrue(upload.get("requestBody").toString().contains("multipart/form-data"));
        // 合并来源和进口费用拆分均不能夹带单笔来源字段。
        var voucher = stockRequest(docs, "/openapi/accounting/voucher/generate");
        assertEquals(Set.of("templateId", "templateVersion", "sources"), voucher.keySet());
        assertEquals(2, ((List<?>) voucher.get("sources")).size());
        var schemaMapper = io.swagger.v3.core.util.Json.mapper();
        var optionExample = schemaMapper.valueToTree(operation(docs, "GET /openapi/basic/country/options").get("x-response-example"));
        assertEquals("10001", optionExample.at("/data/0/value").asText());
        var updateVoucher = schemaMapper.valueToTree(docs.document("PUT /openapi/accounting/voucher"))
                .at("/components/schemas/VoucherUpdateDTO/properties");
        assertTrue(updateVoucher.has("bookId") && !updateVoucher.has("externalNo"));
        assertTrue(schemaMapper.valueToTree(docs.document("POST /openapi/accounting/voucher/external"))
                .at("/components/schemas/VoucherUpdateDTO/properties").has("externalNo"));
        // 按体积分摊生成独立申请，不能在批量生成阶段代绑附件。
        var trade = stockRequest(docs, "/openapi/finance/tradefee");
        assertFalse(trade.containsKey("sourceId") || trade.containsKey("sourceVersion") || trade.containsKey("attachments"));
        assertEquals(2, ((List<?>) trade.get("allocations")).size());
        // 来源主键在查询和正文均使用字符串。建票携带出库版本，编辑不能通过回填来源改绑。
        var sources = operation(docs, "GET /openapi/finance/tradefee/sources");
        var sourceQuery = schemaMapper.valueToTree(sources.get("x-request-example")).path("query");
        assertTrue(sourceQuery.path("itemized").asBoolean());
        assertEquals("54", sourceQuery.at("/sourceLineIds/1").textValue());
        var keys = schemaMapper.valueToTree(sources.get("parameters")).findParents("name").stream()
                .filter(node -> node.path("name").asText().equals("sourceLineIds")).findFirst().orElseThrow();
        assertFalse(keys.path("required").asBoolean());
        assertEquals("string", keys.at("/schema/items/type").asText());
        assertEquals(50, keys.at("/schema/maxItems").asInt());
        assertTrue(sources.get("description").toString().contains("GET /openapi/basic/currency/page"));
        var createTrade = schemaMapper.valueToTree(docs.document("POST /openapi/finance/tradefee")).at("/components/schemas");
        var editTrade = schemaMapper.valueToTree(docs.document("PUT /openapi/finance/tradefee")).at("/components/schemas");
        var createdItems = createTrade.at("/TradeFeeUpdateDTO/properties/invoiceItems");
        var editedItems = editTrade.at("/TradeFeeUpdateDTO/properties/invoiceItems");
        assertEquals(2, createdItems.path("minItems").asInt());
        assertEquals(1, editedItems.path("minItems").asInt());
        assertEquals(50, editedItems.path("maxItems").asInt());
        assertEquals("54", createdItems.at("/example/1/sourceLineId").textValue());
        assertEquals("54", editedItems.at("/example/0/sourceLineId").textValue());
        assertEquals(4, createTrade.at("/InvoiceItem/required").size());
        assertEquals("string", createTrade.at("/InvoiceItem/properties/sourceId/type").asText());
        assertEquals("string", editTrade.at("/InvoiceItem/properties/declarePrice/type").asText());
        assertEquals("sourceLineId", editTrade.at("/InvoiceItem/required/0").asText());
        assertEquals(2, editTrade.at("/InvoiceItem/anyOf").size());
        assertFalse(editTrade.at("/InvoiceItem/additionalProperties").asBoolean(true));
        for (String key : List.of("sourceId", "sourceVersion", "currencyCode")) {
            assertTrue(createTrade.at("/InvoiceItem/properties").has(key));
            assertFalse(editTrade.at("/InvoiceItem/properties").has(key));
            assertFalse(editedItems.at("/example/0").has(key));
        }
        // 合票按原出库单的多条货品行返回，附件只随详情回显。
        var detail = operation(docs, "GET /openapi/finance/tradefee/{id}");
        // 列表与详情都提供合票行号，详情另外附带已授权的文件元数据。
        var invoiceDetail = (Map<?, ?>) ((Map<?, ?>) detail.get("x-response-example")).get("data");
        assertEquals(List.of("52", "53"), invoiceDetail.get("sourceLineIds"));
        assertEquals(2, ((List<?>) invoiceDetail.get("invoiceLines")).size());
        assertEquals(List.of(file), invoiceDetail.get("attachments"));
        assertFalse(docs.document("GET /openapi/finance/tradefee/page").toString().contains("attachments"));
        assertFalse(docs.document("GET /openapi/cost/share/{id}").toString().contains("cumulativeAllocated"));
        assertTrue(docs.document("GET /openapi/cost/share/{id}/allocations").toString().contains("cumulativeAllocated"));
        // 应收与应付定位方式不同，分票都不接受同层票号与金额。
        for (String resource : List.of("advance", "receivablestatement", "payablestatement/reviews", "prepayment/reviews", "payout/reviews")) {
            // 按实际的动作模板逐条验证，拒绝混用两类单据的定位字段。
            var request = (Map<?, ?>) operation(docs, "PUT /openapi/finance/" + resource + "/invoice").get("x-request-example");
            // 请求中只保留本种单据的定位字段及分票数组。
            var invoice = (Map<?, ?>) request.get("body");
            assertEquals(resource.endsWith("/reviews") ? Set.of("id", "version", "invoiceParts") : Set.of("documents", "invoiceParts"),
                    invoice.keySet());
            assertEquals(2, ((List<?>) invoice.get("invoiceParts")).size());
        }
        // 历史未结额需明确查询时点，不能把同一参数带入季度视图。
        var request = (Map<?, ?>) operation(docs, "GET /openapi/finance/ledger/exports").get("x-request-example");
        // 精度至秒，不携带浏览器本地时区。
        var query = (Map<?, ?>) request.get("query");
        assertEquals("OPEN", query.get("view"));
        assertEquals("2026-12-28 23:59:59", query.get("openAsOf"));
    }

    /**
     * 执行流程：核对指派与本人操作的组合授权 -> 验证预警测算和面辅料转单 -> 反查动态字段。
     * @param routes 业务操作目录
     * @param docs 与应用接入端相同的操作文档
     */
    private void verifyTasksAndPurchases(OpenRoutes routes, OpenSpecification docs) {
        // 任务新增和选单均需指派权，本人办理不继承创建者的权限。
        for (var key : List.of("POST /openapi/order/task", "GET /openapi/order/task/options")) {
            verifyGrants(routes, key, Set.of("order:task:query", "order:task:add", "order:task:assign"));
        }
        Map.of("assignments", "assign", "receipts", "receive", "completions", "complete", "reminders", "remind",
                "cancellations", "cancel").forEach((action, grant) -> verifyGrants(routes, "PUT /openapi/order/task/" + action,
                Set.of("order:task:query", "order:task:" + grant)));
        // 批量任务分别使用本动作授权，只有完成允许带结果。
        Map.of("receipts", "receive", "completions", "complete", "reminders", "remind").forEach((action, grant) -> {
            String key = "PUT /openapi/order/task/batch/" + action;
            verifyGrants(routes, key, Set.of("order:task:query", "order:task:" + grant));
            var request = (Map<?, ?>) operation(docs, key).get("x-request-example");
            var body = (Map<?, ?>) request.get("body");
            assertEquals(action.equals("completions") ? Set.of("tasks", "result") : Set.of("tasks"), body.keySet(), key);
            assertEquals(2, ((List<?>) body.get("tasks")).size(), key);
        });
        verifyGrants(routes, "GET /openapi/material/pricing/history", Set.of("material:pricing:query", "material:pricing:history"));
        verifyGrants(routes, "PUT /openapi/material/pricing/approvals", Set.of("material:pricing:query", "material:pricing:approve"));
        // 五类原单均可查待审草稿，加工来源仍限采购。
        for (String kind : List.of("production-order", "fabric-purchase", "accessory-purchase", "fabric-requisition", "accessory-requisition")) {
            for (String action : List.of("page", "exports")) {
                String key = "GET /openapi/order/" + kind + "/" + action;
                assertTrue(((List<?>) operation(docs, key).get("parameters")).stream()
                        .anyMatch(p -> "approvalOnly".equals(((Map<?, ?>) p).get("name"))), key);
            }
        }
        // 选款版本与订单版本分别传递，不能随共享单据模型出现在采购或来源转产接口。
        for (var verb : List.of("POST", "PUT")) {
            var key = verb + " /openapi/order/production-order";
            var request = (Map<?, ?>) operation(docs, key).get("x-request-example");
            var body = (Map<?, ?>) request.get("body");
            assertEquals(1, body.get("itemVersion"), key);
            assertEquals("PUT".equals(verb), body.containsKey("version"), key);
            var line = (Map<?, ?>) ((List<?>) body.get("lines")).getFirst();
            assertEquals("10001", line.get("itemId"), key);
            assertEquals("藏青", line.get("color"), key);
            assertEquals("M", line.get("sizeName"), key);
            assertTrue(docs.document(key).toString().contains("itemVersion"), key);
            assertTrue(docs.document(key).toString().contains("skuVersion"), key);
        }
        for (var path : List.of("fabric-purchase", "accessory-requisition", "production-order/mps",
                "production-order/sample-transfers")) {
            var key = "POST /openapi/order/" + path;
            assertFalse(docs.document(key).toString().contains("itemVersion"), key);
            assertFalse(docs.document(key).toString().contains("skuVersion"), key);
        }
        for (var action : List.of("page", "exports")) {
            var key = "GET /openapi/order/track/" + action;
            assertTrue(((List<?>) operation(docs, key).get("parameters")).stream()
                    .anyMatch(p -> "skuDetail".equals(((Map<?, ?>) p).get("name"))), key);
        }
        assertFalse(docs.document("POST /openapi/order/production-order").toString().contains("processingLineId"));
        assertFalse(docs.document("GET /openapi/order/accessory-requisition/{id}").toString().contains("processingLineId"));
        assertTrue(docs.document("POST /openapi/order/accessory-purchase").toString().contains("processingLineId"));
        // 采购尾数、申购关闭标识与生产订单字段相互隔离。
        for (String action : List.of("approve", "unapprove", "confirm", "unconfirm")) {
            verifyGrants(routes, "PUT /openapi/order/material-plan/" + action,
                    Set.of("order:materialplan:query", "order:productionorder:query", "order:materialplan:" + action));
            var request = (Map<?, ?>) operation(docs, "PUT /openapi/order/material-plan/" + action).get("x-request-example");
            assertEquals(List.of(Map.of("sourceBomId", "10003", "sourceLineId", "10004")),
                    ((Map<?, ?>) request.get("body")).get("rows"));
        }
        assertFalse(docs.document("POST /openapi/order/production-order").toString().contains("autoCloseOddments"));
        assertFalse(docs.document("POST /openapi/order/fabric-requisition").toString().contains("autoCloseOddments"));
        assertTrue(docs.document("POST /openapi/order/accessory-purchase").toString().contains("autoCloseOddments"));
        assertFalse(docs.document("GET /openapi/order/accessory-purchase/{id}").toString().contains("requisitionClosed"));
        // 试算必须携带数量、日期和单位，不能把纯物料档案误当采购历史。
        var match = (Map<?, ?>) operation(docs, "GET /openapi/material/pricing/matches").get("x-request-example");
        assertTrue(((Map<?, ?>) match.get("query")).keySet().containsAll(Set.of("materialId", "supplierId", "unitName", "quantity", "date")));
        // 停用资格只在授权读模型返回，办理时不能作为输入。
        for (String priceRead : List.of("/page", "/{id}", "/matches")) {
            var priceRow = operation(docs, "GET /openapi/material/pricing" + priceRead);
            assertTrue(priceRow.get("description").toString().contains("PUT /openapi/material/pricing/disables"));
            var data = (Map<?, ?>) ((Map<?, ?>) priceRow.get("x-response-example")).get("data");
            var row = priceRead.equals("/page") ? (Map<?, ?>) ((List<?>) data.get("list")).getFirst() : data;
            assertEquals(Boolean.TRUE, row.get("disableAllowed"));
        }
        assertFalse(stockRequest(docs, "/openapi/material/pricing").containsKey("disableAllowed"));
        String imports = "/openapi/material/pricing/purchase-imports";
        verifyGrants(routes, "POST " + imports + "/preview", Set.of("material:pricing:query", "material:pricing:add", "material:pricing:importPrice"));
        for (String suffix : List.of("", "/preview")) {
            var route = imports + suffix;
            assertEquals(List.of(Map.of("orderId", "10003", "lineId", "10004", "version", 1)), stockRequest(docs, route).get("rows"));
            var schema = io.swagger.v3.core.util.Json.mapper().valueToTree(docs.document("POST " + route))
                    .at("/components/schemas/MaterialPricingImportDTO");
            assertEquals(!suffix.isEmpty(), schema.path("required").toString().contains("\"rows\""));
            assertEquals(100, schema.at("/properties/rows/maxItems").asInt());
            assertEquals("string", schema.at("/properties/rows/items/properties/lineId/type").asText());
        }
        var preview = operation(docs, "POST " + imports + "/preview");
        assertEquals(List.of("ADD"), ((Map<?, ?>) preview.get("x-response-example")).get("data"));
        // 汇总前的台账条件与汇总后的两层窗口查排分别绑定，不能互相覆盖。
        for (String suffix : List.of("", "/lots")) {
            // 只统计本操作的查询参数，排除通用请求头。
            var op = operation(docs, "GET /openapi/stock/finished/skc" + suffix);
            var params = ((List<?>) op.get("parameters")).stream().map(p -> (Map<?, ?>) p)
                    .filter(p -> "query".equals(p.get("in"))).toList();
            var names = params.stream().map(p -> p.get("name")).toList();
            assertTrue(names.containsAll(Set.of("headerFilters[0].field", "headerSort.field", "viewFilters[0].field",
                    "viewFilters[0].value", "viewSort.field", "viewSort.asc")), names::toString);
            assertEquals(names.size(), new HashSet<>(names).size());
            // 总表不接收分组键，批次必须指定分组。两个层级均要求分页，且都没有预警、收发存期间条件。
            assertTrue(Collections.disjoint(names, Set.of("warningStatus", "dateStart", "dateEnd", "endTime")));
            assertEquals(!suffix.isEmpty(), names.contains("groupKey"));
            assertEquals(suffix.isEmpty() ? Set.of("pageNum", "pageSize") : Set.of("pageNum", "pageSize", "groupKey"),
                    new HashSet<>(params.stream().filter(p -> Boolean.TRUE.equals(p.get("required"))).map(p -> p.get("name")).toList()));
            // 两个控制器分别注册，均须给出可查的商品编码和真实合计列，不能退回默认的单号示例。
            assertTrue(params.stream().anyMatch(p -> "headerFilters[0].field".equals(p.get("name")) && "itemCode".equals(p.get("example"))));
            var request = (Map<?, ?>) ((Map<?, ?>) op.get("x-request-example")).get("query");
            assertEquals("itemCode", request.get("viewFilters[0].field"));
            assertEquals("K001", request.get("viewFilters[0].value"));
            assertEquals("balance", request.get("viewSort.field"));
            assertEquals(suffix.isEmpty() ? null : "10", request.get("groupKey"));
        }
        var warning = Set.of("stock:warning:purchase", "stock:warning:query", "stock:safety:query",
                "basic:warehouse:query", "supply:inbound:inventory");
        verifyGrants(routes, "GET /openapi/stock/warning/purchases/{id}", warning);
        for (String category : List.of("fabric", "accessory")) {
            // 两种采购都必须具备对应档案权、采购权和预警转单权。
            var path = "/openapi/order/" + category + "-purchase/warnings/{id}";
            var grants = new HashSet<>(warning);
            grants.add("order:" + category + "purchase:query");
            grants.add("order:" + category + "purchase:add");
            grants.add(category.equals("fabric") ? "material:item:query" : "material:accessory:query");
            verifyGrants(routes, "POST " + path, grants);
            String transfer = "POST /openapi/order/" + category + "-requisition/purchases";
            verifyGrants(routes, transfer, Set.of("order:" + category + "requisition:query",
                    "order:" + category + "requisition:transfer", "order:" + category + "purchase:query",
                    "order:" + category + "purchase:add"));
            var parameters = (List<?>) operation(docs, "POST " + path).get("parameters");
            assertTrue(parameters.stream().map(p -> (Map<?, ?>) p).anyMatch(p -> "additionalIds".equals(p.get("name"))
                    && Boolean.FALSE.equals(p.get("explode")) && Boolean.FALSE.equals(p.get("required"))
                    && Integer.valueOf(49).equals(((Map<?, ?>) p.get("schema")).get("maxItems"))));
            var lines = (List<?>) stockRequest(docs, path).get("lines");
            assertEquals(1, lines.size());
            assertEquals(Set.of("itemId", "quantity", "unitName"), ((Map<?, ?>) lines.getFirst()).keySet());
        }
        // 各业务的动态字段与操作按钮各自授权，不得自动带出应用发送权限。
        Map.of("orderTask", "order:task:", "materialPricing", "material:pricing:", "finishedInspection", "quality:finished:",
                "qualityPlan", "quality:plan:").forEach((resource, prefix) -> {
            String path = "/openapi/pageFields/" + resource;
            verifyGrants(routes, "PUT " + path + "/values", Set.of(prefix + "query", prefix + "update"));
            verifyGrants(routes, "POST " + path + "/webhook-events", Set.of(prefix + "query",
                    "design:" + resource + ":webhook", "system:webhook:send"));
        });
    }

    /**
     * 检查临时档案及按行办理的独立授权，按同一份合成资料核对来源主键、行键和正式档案键。
     * @param routes 当前 MVC 路由
     * @param docs 本次操作的文档生成器
     */
    private void verifyMaterialDevelopment(OpenRoutes routes, OpenSpecification docs) {
        String path = "/openapi/material/development";
        String temp = path + "/temporaries";
        String query = "material:development:query";
        String item = "material:item:query";
        // 临时料能单独维护，转正必须另有正式面料新增权。
        verifyGrants(routes, "GET " + path + "/sources/{id}", Set.of(query, item));
        verifyGrants(routes, "GET " + temp + "/page", Set.of(query, item));
        verifyGrants(routes, "GET " + temp + "/{id}", Set.of(query, item));
        verifyGrants(routes, "POST " + temp, Set.of(query, item, "material:category:query", "material:development:temporary"));
        verifyGrants(routes, "PUT " + temp, Set.of(query, item, "material:development:temporaryEdit"));
        verifyGrants(routes, "PUT " + path + "/lines/approvals", Set.of(query, "material:development:lineApprove"));
        verifyGrants(routes, "PUT " + path + "/lines/rejections", Set.of(query, "material:development:lineReject"));
        verifyGrants(routes, "PUT " + path + "/lines/archives", Set.of(query, "material:development:archive", item, "material:item:add"));
        verifyGrants(routes, "GET " + path + "/{id}/row-fields/export", Set.of(query, "material:development:export"));
        verifyGrants(routes, "POST " + path + "/{id}/row-fields/import",
                Set.of(query, "material:development:import", "material:development:update"));
        verifyGrants(routes, "GET /openapi/pageFields/materialDevelopment/extensions", Set.of(query));
        assertFalse(routes.catalog().stream().anyMatch(route -> route.key().equals("PUT /openapi/pageFields/materialDevelopment/values")));
        // 来源回查仅适用于两个真实新增入口，正式建档和行审批不能被解析为普通修改。
        for (String prefix : List.of(path, temp)) {
            var create = operation(docs, "POST " + prefix);
            var update = operation(docs, "PUT " + prefix);
            var lookup = (Map<?, ?>) create.get("x-source-lookup-example");
            var response = (Map<?, ?>) create.get("x-response-example");
            assertEquals(response.get("data"), ((Map<?, ?>) ((Map<?, ?>) lookup.get("response")).get("data")).get("id"));
            assertEquals(prefix, ((Map<?, ?>) lookup.get("request")).get("url"));
            assertTrue(update.get("parameters").toString().contains("X-Source-Version"));
            assertTrue(update.containsKey("x-webhook-example"));
            assertFalse(update.containsKey("x-source-lookup-example"));
        }
        var json = io.swagger.v3.core.util.Json.mapper();
        var source = json.valueToTree(operation(docs, "GET " + path + "/sources/{id}"));
        assertTrue(source.path("description").asText().contains("GET /openapi/material/item/{id}"));
        assertEquals(path + "/sources/13001", source.at("/x-request-example/url").asText());
        assertFalse(source.at("/x-request-example/query/editing").asBoolean(true));
        var create = json.valueToTree(operation(docs, "POST " + path));
        assertEquals(source.at("/x-response-example/data/materialId"), create.at("/x-material-reference-example/materialId"));
        assertEquals(source.at("/x-response-example/data/materialVersion"), create.at("/x-material-reference-example/materialVersion"));
        assertFalse(create.path("x-independent-example").has("lines"));
        assertFalse(create.at("/x-request-example/body").has("materialId"));
        var saved = json.valueToTree(operation(docs, "GET " + temp + "/{id}"));
        var original = saved.at("/x-response-example/data");
        assertTrue(original.path("temporaryEditable").asBoolean());
        assertEquals(temp + "/" + original.path("id").asText(), saved.at("/x-request-example/url").asText());
        assertEquals(2, original.path("colors").size());
        assertFalse(original.at("/colors/0").has("id"));
        assertEquals(original.path("id"), create.at("/x-request-example/body/lines/0/temporaryId"));
        assertEquals(original.path("version"), create.at("/x-request-example/body/lines/0/temporaryVersion"));
        var temporary = json.valueToTree(docs.document("GET " + temp + "/{id}")).at("/components/schemas/DevelopmentLineVO/properties");
        assertTrue(temporary.has("temporaryEditable"));
        assertFalse(temporary.has("qualityState") || temporary.has("archived") || temporary.has("temporaryId"));
        assertEquals("string", temporary.at("/costPrice/type").asText());
        var detail = json.valueToTree(operation(docs, "GET " + path + "/{id}")).at("/x-response-example/data");
        var line = detail.at("/lines/0");
        assertEquals(original.path("id"), line.path("temporaryId"));
        assertNotEquals(original.path("id"), line.path("id"));
        assertTrue(line.path("qualityAvailable").asBoolean() && line.path("archiveAvailable").asBoolean());
        for (String action : List.of("approvals", "rejections", "archives")) {
            String key = "PUT " + path + "/lines/" + action;
            var operation = json.valueToTree(operation(docs, key));
            var models = json.valueToTree(docs.document(key)).at("/components/schemas");
            var schema = models.path("DevelopmentLineActionDTO");
            var body = operation.at("/x-request-example/body");
            assertEquals(detail.path("id"), body.path("id"), key);
            assertEquals(line.path("id"), body.at("/lines/0/id"), key);
            assertEquals("string", models.at("/Target/properties/id/type").asText(), key);
            assertEquals(100, schema.at("/properties/lines/maxItems").asInt(), key);
            assertEquals(action.equals("rejections"), schema.path("properties").has("reason"), key);
            assertEquals(action.equals("rejections"), schema.path("required").toString().contains("reason"), key);
            assertEquals(action.equals("rejections"), body.has("reason"), key);
            assertEquals(action.equals("archives"), models.at("/Target/properties").has("extensions"), key);
            assertEquals(!action.equals("archives"), schema.path("properties").has("dimensions"), key);
            assertEquals(!action.equals("archives"), schema.path("required").toString().contains("dimensions"), key);
            assertEquals(!action.equals("archives"), body.has("dimensions"), key);
            assertFalse(operation.path("parameters").toString().contains("X-Source-Id"), key);
            assertTrue(operation.has("x-webhook-example"), key);
        }
        // 导入预览不外发、不直接写入，原工作簿按开发行键合并。
        String upload = "POST " + path + "/{id}/row-fields/import";
        var preview = json.valueToTree(operation(docs, upload));
        assertFalse(preview.has("x-webhook-example"));
        assertEquals("lines", preview.at("/x-request-example/query/section").asText());
        assertEquals("@development.xlsx", preview.at("/x-request-example/body/file").asText());
        var update = json.valueToTree(operation(docs, "PUT " + path));
        assertEquals(preview.at("/x-response-example/data").get(line.path("id").asText()),
                update.at("/x-request-example/body/lines/0/rowExtensions"));
        for (String key : List.of(upload, "GET " + path + "/{id}/row-fields/export")) {
            var params = (List<?>) operation(docs, key).get("parameters");
            var group = params.stream().map(value -> (Map<?, ?>) value).filter(entry -> "section".equals(entry.get("name")))
                    .findFirst().orElseThrow();
            assertEquals("lines", group.get("example"));
            assertEquals(json.valueToTree(List.of("lines")), json.valueToTree(group.get("schema")).path("enum"));
        }
    }

    /** 仅提取路径字段，避免候选枚举误用查询参数或图片槽位。 */
    private List<String> optionSelectors(Map<?, ?> operation) {
        var field = ((List<?>) operation.get("parameters")).stream().map(v -> (Map<?, ?>) v)
                .filter(v -> "field".equals(v.get("name"))).findFirst().orElseThrow();
        var result = io.swagger.v3.core.util.Json.mapper().valueToTree(field.get("schema")).path("enum");
        var names = new ArrayList<String>();
        result.forEach(v -> names.add(v.asText()));
        return names;
    }

    /**
     * 执行流程：核对本单可选规格 -> 校验款号父级、授权检索与返回标签 -> 提取实际查询参数。
     * @param option 候选接口说明
     * @param receipt 是否为支持选择货品规格的四种入库单之一
     * @param path 当前单据路径
     * @return 查询参数名称，不含路径字段
     */
    private List<String> verifyReceiptOptions(Map<?, ?> option, boolean receipt, String path) {
        // 规格主键作为路径选项时，必须说明父级和可见编码。派生规格不可作为可选字段。
        var notes = option.get("description").toString();
        assertEquals(receipt, optionSelectors(option).contains("skuId"), path);
        var query = ((List<?>) option.get("parameters")).stream().map(p -> (Map<?, ?>) p)
                .filter(p -> "query".equals(p.get("in"))).map(p -> p.get("name").toString()).toList();
        if (receipt) assertTrue(query.containsAll(List.of("parent", "keyword")), path);
        for (String term : List.of("skuId 的 parent 传款号主键", "product:item:query", "product:barcode:query",
                "productBarcode.barcode", "productBarcode.externalBarcode", "保留前导零", "筛选后最多返回 100 条", "skuName")) {
            assertEquals(receipt, notes.contains(term), path + "/" + term);
        }
        return query;
    }

    /**
     * 执行流程：逐项检查分档检验单写入和动作 -> 验证同源操作不能借用旧质检或另一分档授权。
     * @param routes MVC 授权目录
     * @param docs 单接口文档
     */
    private void verifyInspection(OpenRoutes routes, OpenSpecification docs) {
        // 成品复检必须独立授权，以原单和原版本定位，不能重选配码或上送计算字段。
        verifyGrants(routes, "POST /openapi/quality/finished/rechecks", Set.of("quality:finished:query", "quality:finished:recheck"));
        verifyGrants(routes, "PUT /openapi/quality/finished/approvals", Set.of("quality:finished:query", "quality:finished:approve"));
        verifyGrants(routes, "PUT /openapi/quality/plan/publications", Set.of("quality:plan:query", "quality:plan:publish"));
        verifyGrants(routes, "GET /openapi/quality/plan/{id}/history", Set.of("quality:plan:query", "quality:plan:history"));
        var recheck = stockRequest(docs, "/openapi/quality/finished/rechecks");
        assertTrue(recheck.keySet().containsAll(Set.of("parentId", "parentVersion", "date", "batchQty", "inspectionQty", "badQty",
                "mpsVersion", "expectedPlanId")));
        assertTrue(Collections.disjoint(recheck.keySet(), Set.of("mpsId", "mpsLineId", "passed", "goodQty")));
        var preview = (Map<?, ?>) operation(docs, "GET /openapi/quality/finished/preview").get("x-response-example");
        var source = (Map<?, ?>) preview.get("data");
        assertEquals(source.get("gradeVersion"), recheck.get("gradeVersion"));
        assertTrue(Collections.disjoint(recheck.keySet(), Set.of("sampleId", "sampleLineId")));
        assertEquals(source.get("mpsVersion"), recheck.get("mpsVersion"));
        assertEquals(source.get("planId"), recheck.get("expectedPlanId"));
        var aql = (List<?>) operation(docs, "GET /openapi/supply/AccessoryQuality/aql").get("parameters");
        assertTrue(aql.stream().map(p -> (Map<?, ?>) p).anyMatch(p -> "bizDate".equals(p.get("name")) && Boolean.FALSE.equals(p.get("required"))));
        // 共享 MVC 处理器不能把检验和批量录入挂到任意供应链单据。
        for (var kind : SupplyKind.values()) {
            String path = "/openapi/supply/" + kind.name();
            if (Set.of(SupplyKind.Receipt, SupplyKind.Quality, SupplyKind.FabricQuality, SupplyKind.AccessoryQuality,
                    SupplyKind.FabricDelivery, SupplyKind.AccessoryDelivery, SupplyKind.Inbound, SupplyKind.Reject).contains(kind)) {
                verifyGrants(routes, "GET " + path + "/{id}/links", Set.of(kind.permission + "query"));
            } else {
                assertThrows(RuntimeException.class, () -> routes.binding("GET " + path + "/{id}/links"));
            }
            if (kind != SupplyKind.FabricQuality && kind != SupplyKind.AccessoryQuality) {
                assertThrows(RuntimeException.class, () -> routes.binding("GET " + path + "/statistics"));
                assertThrows(RuntimeException.class, () -> routes.binding("POST " + path + "/{id}/row-fields/import"));
                assertThrows(RuntimeException.class, () -> routes.binding("GET " + path + "/{id}/row-fields/export"));
                if (kind != SupplyKind.Hold && kind != SupplyKind.Transit) {
                    assertThrows(RuntimeException.class, () -> routes.binding("POST " + path + "/batches"));
                }
                assertThrows(RuntimeException.class, () -> routes.binding("POST " + path + "/inspection-approvals"));
                assertThrows(RuntimeException.class, () -> routes.binding("GET " + path + "/inspections"));
                assertThrows(RuntimeException.class, () -> routes.binding("GET " + path + "/inspection-sources"));
            }
        }
        // 下游采购入库和不良退货转入质检行时，查询来源和库位均需转单权，列表仍按查询权控制。
        for (var target : List.of(SupplyKind.Inbound, SupplyKind.Reject)) {
            // 只限定来源选项，不改变仅查询历史记录的可用性。
            verifyGrants(routes, "GET /openapi/supply/" + target.name() + "/options/{field}",
                    Set.of(target.permission + "query", target.permission + "transfer"));
            verifyGrants(routes, "GET /openapi/supply/" + target.name() + "/page", Set.of(target.permission + "query"));
        }
        // 业务路径保留大小写，权限前缀全小写。
        for (var kind : List.of(SupplyKind.FabricQuality, SupplyKind.AccessoryQuality)) {
            // 入口名称与业务枚举一致，按本模块单独授权。
            String path = "/openapi/supply/" + kind.name();
            String prefix = "supply:" + kind.name().toLowerCase(Locale.ROOT) + ":";
            verifyGrants(routes, "GET " + path + "/inspection-sources", Set.of(prefix + "query", prefix + "transfer"));
            verifyGrants(routes, "GET " + path + "/inspections", Set.of(prefix + "query"));
            verifyGrants(routes, "GET " + path + "/statistics", Set.of(prefix + "query", prefix + "statistics"));
            verifyGrants(routes, "GET " + path + "/{id}/row-fields/export", Set.of(prefix + "query", prefix + "export"));
            verifyGrants(routes, "POST " + path + "/{id}/row-fields/import",
                    Set.of(prefix + "query", prefix + "import", prefix + "update", prefix + "transfer"));
            var workbook = (Map<?, ?>) operation(docs, "POST " + path + "/{id}/row-fields/import").get("x-request-example");
            assertEquals(Map.of("section", "tests"), workbook.get("query"));
            assertEquals(Map.of("file", "@demo.xlsx"), workbook.get("body"));
            var extensions = operation(docs, "GET /openapi/pageFields/" + kind.resource + "/extensions").get("x-response-example");
            assertTrue(extensions.toString().contains("rows.tests"));
            assertFalse(extensions.toString().contains("rows.lines"));
            var counts = (Map<?, ?>) operation(docs, "GET " + path + "/statistics").get("x-response-example");
            assertEquals(kind == SupplyKind.FabricQuality, ((Map<?, ?>) ((List<?>) counts.get("data")).getFirst()).containsKey("dyeLots"));
            // 只有可检索的已登记来源和方式可进入 API 筛选说明。
            var filters = (List<?>) operation(docs, "GET " + path + "/page").get("parameters");
            for (String key : List.of("sourceType", "inspectionType")) {
                assertTrue(filters.stream().anyMatch(p -> key.equals(((Map<?, ?>) p).get("name"))), path + "/" + key);
            }
            verifyGrants(routes, "POST " + path + "/batches", Set.of(prefix + "query", prefix + "transfer", prefix + "add", prefix + "batch"));
            verifyGrants(routes, "POST " + path + "/inspection-approvals", Set.of(prefix + "query", prefix + "approve", prefix + "batch"));
            assertEquals(List.of(Map.of("id", "10001", "version", 1)), stockRequest(docs, path + "/inspection-approvals").get("rows"));
            // 批量新增与单张创建接受同一行结构，返回主键列表。
            assertEquals(List.of(stockRequest(docs, path)), stockRequest(docs, path + "/batches").get("rows"));
            var batch = (Map<?, ?>) operation(docs, "POST " + path + "/batches").get("x-response-example");
            assertInstanceOf(List.class, batch.get("data"));
            verifyGrants(routes, "POST " + path, Set.of(prefix + "query", prefix + "add", prefix + "transfer"));
            verifyGrants(routes, "PUT " + path, Set.of(prefix + "query", prefix + "update", prefix + "transfer"));
            // 检验员与收货批次两种选项都要转单权，不能只凭查询权限枚举关联记录。
            verifyGrants(routes, "GET " + path + "/options/{field}", Set.of(prefix + "query", prefix + "transfer"));
            verifyGrants(routes, "PUT /openapi/pageFields/" + kind.resource + "/values",
                    Set.of(prefix + "query", prefix + "update", prefix + "transfer"));
            // 质检非入库，不得登记过账。
            for (var action : List.of("approve", "void", "reverse")) {
                verifyGrants(routes, "POST " + path + "/transitions/" + action, Set.of(prefix + "query", prefix + action));
            }
            assertThrows(RuntimeException.class, () -> routes.binding("POST " + path + "/transitions/post"));
            // 合格数和结果只能由系统生成。
            var values = (Map<?, ?>) stockRequest(docs, path).get("values");
            assertEquals("FULL", values.get("inspectionType"));
            assertTrue(values.keySet().containsAll(kind.required));
            assertTrue(Collections.disjoint(values.keySet(), Set.of("sampleQuantity", "accepted", "result")));
            var detail = (Map<?, ?>) operation(docs, "GET " + path + "/{id}").get("x-response-example");
            assertEquals("合格", ((Map<?, ?>) detail.get("data")).get("result"));
            // 档案主键与版本在理化项目的 JSON 字符串内成对传输。
            var tests = ((Map<?, ?>) detail.get("data")).get("tests").toString();
            assertTrue(tests.contains("\"criterionId\":\"10001\"") && tests.contains("\"criterionVersion\":\"0\""));
        }
        // 生产订单色行按候选主键和来源单头版本创建待转记录。
        var physical = stockRequest(docs, "/openapi/quality/physical");
        assertEquals("OrderColor", physical.get("sourceType"));
        assertTrue(physical.keySet().containsAll(Set.of("sourceId", "sourceVersion")));
        // 候选使用来源类型和可选关键字，不能借报告分页参数伪造候选查询。
        var sources = operation(docs, "GET /openapi/quality/physical/sources");
        assertEquals(Map.of("sourceType", "OrderColor", "keyword", "MO-01"),
                ((Map<?, ?>) sources.get("x-request-example")).get("query"));
        assertTrue(((List<?>) sources.get("parameters")).stream().map(item -> (Map<?, ?>) item)
                .anyMatch(item -> "sourceType".equals(item.get("name")) && Boolean.TRUE.equals(item.get("required"))));
        // 合报通过两个有序数组传参，版本可重复，输出保持报告顺序且没有文件地址。
        var printKey = "GET /openapi/quality/physical/order-color-prints";
        verifyGrants(routes, printKey, Set.of("quality:physical:query", "quality:physical:print"));
        var prints = operation(docs, printKey);
        assertTrue(prints.get("description").toString().contains("GET /openapi/quality/physical/{id}/print"));
        var printParams = ((List<?>) prints.get("parameters")).stream().map(item -> (Map<?, ?>) item)
                .filter(item -> "query".equals(item.get("in"))).toList();
        assertEquals(2, printParams.size());
        for (var parameter : printParams) {
            // 参数顺序不影响调用，每个参数内部的元素次序必须保留。
            assertTrue(Set.of("ids", "versions").contains(parameter.get("name")));
            assertEquals(Boolean.TRUE, parameter.get("required"));
            assertEquals(Boolean.TRUE, parameter.get("explode"));
            var array = (Map<?, ?>) parameter.get("schema");
            assertEquals("array", array.get("type"));
            assertEquals(2, array.get("minItems"));
            assertEquals(50, array.get("maxItems"));
            assertEquals("ids".equals(parameter.get("name")), array.get("uniqueItems"));
        }
        assertEquals(Map.of("ids", List.of("7101", "7102"), "versions", List.of(2, 3)),
                ((Map<?, ?>) prints.get("x-request-example")).get("query"));
        var reports = (List<?>) ((Map<?, ?>) prints.get("x-response-example")).get("data");
        assertEquals(List.of("7101", "7102"), reports.stream().map(report -> ((Map<?, ?>) report).get("id")).toList());
        // 工票不是派工单，示例需传已扫工票键并标出各个授权入口。
        var ticketKey = "GET /openapi/dispatch/jobs/tickets/{id}/processes";
        verifyGrants(routes, ticketKey, Set.of("dispatch:job:query"));
        var tickets = operation(docs, ticketKey);
        assertEquals("/openapi/dispatch/jobs/tickets/103/processes", ((Map<?, ?>) tickets.get("x-request-example")).get("url"));
        for (String prerequisite : List.of("cutting/plan/tickets", "process/operation/options",
                "business/personnel/employees/options", "mps/order/{id}")) {
            assertTrue(tickets.get("description").toString().contains("GET /openapi/" + prerequisite), prerequisite);
        }
        var steps = (List<?>) ((Map<?, ?>) tickets.get("x-response-example")).get("data");
        assertEquals(Set.of("stepId", "processId", "processName", "processCode", "workHours", "price"),
                ((Map<?, ?>) steps.getFirst()).keySet());
        // 交接送出、签收与冲销沿用各自原操作权，不能从审批路径传入交接字段。
        String dispatchPath = "/openapi/dispatch/jobs/";
        verifyGrants(routes, "PUT " + dispatchPath + "handover", Set.of("dispatch:job:query", "dispatch:job:handover"));
        verifyGrants(routes, "PUT " + dispatchPath + "receipt", Set.of("dispatch:job:query", "dispatch:job:receive"));
        verifyGrants(routes, "PUT " + dispatchPath + "reversal", Set.of("dispatch:job:query", "dispatch:job:reverse"));
        verifyProperties(docs, "PUT " + dispatchPath + "handover", "DispatchActionDTO", "sendTeamId", "receiptQuantity");
        verifyProperties(docs, "PUT " + dispatchPath + "receipt", "DispatchActionDTO", "warehouseId", "sendTeamId", "receiveTeamId");
        verifyProperties(docs, "PUT " + dispatchPath + "reversal", "DispatchActionDTO", "reason", "locationId", "warehouseId");
        // 谨防隐藏源路由或把字段退化为无来源文字。
        var details = operation(docs, "GET " + dispatchPath + "{id}");
        for (var handoverSource : List.of("business/personnel/employees/{id}", "business/personnel/teams/{id}", "basic/warehouse/tree", "basic/location/page")) {
            assertTrue(details.get("description").toString().contains("GET /openapi/" + handoverSource), handoverSource);
        }
        assertTrue(details.get("description").toString().contains("handoverDetails=true"));
        // 工价审批流只允许传单据定位字段，拒绝把工价动作拼在其他业务路径上。
        for (String action : List.of("submit", "unsubmit", "reject", "financeApprove", "financeReverse")) {
            // 完整方法与路径各自授权，不能用原审核权限替代。
            String rate = "/openapi/supply/Rate/transitions/" + action;
            verifyGrants(routes, "POST " + rate, Set.of("supply:rate:query", "supply:rate:" + action));
            assertEquals(Set.of("id", "version"), stockRequest(docs, rate).keySet());
            assertThrows(BusinessException.class, () -> routes.binding("POST /openapi/supply/Receipt/transitions/" + action));
        }
    }

    /** 送货只向本品类开放，送货批次、收货和检验的操作权限分别核验。 */
    private void verifyDelivery(OpenRoutes routes, OpenSpecification docs) {
        for (var kind : List.of(SupplyKind.FabricDelivery, SupplyKind.AccessoryDelivery)) {
            String path = "/openapi/supply/" + kind.name();
            String prefix = kind.permission;
            verifyGrants(routes, "GET " + path + "/page", Set.of(prefix + "query"));
            verifyGrants(routes, "GET " + path + "/options/{field}", Set.of(prefix + "query", prefix + "transfer"));
            verifyGrants(routes, "POST " + path + "/deliveries", Set.of(prefix + "query", prefix + "add", prefix + "transfer"));
            // 待签候选走签收权，已签候选和撤销操作共用撤签权。
            verifyGrants(routes, "GET " + path + "/{id}/delivery-lots", Set.of(prefix + "query", prefix + "sign"));
            verifyGrants(routes, "POST " + path + "/delivery-signatures", Set.of(prefix + "query", prefix + "sign"));
            verifyGrants(routes, "GET " + path + "/{id}/delivery-signatures", Set.of(prefix + "query", prefix + "unsign"));
            verifyGrants(routes, "POST " + path + "/delivery-cancellations", Set.of(prefix + "query", prefix + "unsign"));
            // 多批撤签传所选入库主键和签收后的送货单版本。
            assertEquals(Map.of("id", "10001", "version", 2, "inboundId", "10002"),
                    stockRequest(docs, path + "/delivery-cancellations"));
            assertEquals(List.of(stockRequest(docs, path)), stockRequest(docs, path + "/deliveries").get("rows"));
            assertThrows(RuntimeException.class, () -> routes.binding("POST " + path + "/transitions/post"));
            verifyGrants(routes, "GET " + path + "/exports", Set.of(prefix + "query", prefix + "export"));
            for (var key : List.of("GET " + path + "/import-columns", "GET " + path + "/import-template",
                    "POST " + path + "/imports/excel", "POST " + path + "/imports")) {
                verifyGrants(routes, key, Set.of(prefix + "query", prefix + "import", prefix + "add", prefix + "transfer"));
            }
            var row = (Map<?, ?>) ((List<?>) stockRequest(docs, path + "/imports").get("rows")).getFirst();
            assertTrue(((Map<?, ?>) row.get("data")).keySet().containsAll(List.of("purchaseNo", "lineNo", "quantity", "batch")));
        }
        verifyGrants(routes, "GET /openapi/supply/AccessoryQuality/aql", Set.of("supply:accessoryquality:query"));
        assertThrows(RuntimeException.class, () -> routes.binding("GET /openapi/supply/FabricQuality/aql"));
        assertThrows(RuntimeException.class, () -> routes.binding("POST /openapi/supply/Receipt/deliveries"));
        assertThrows(BusinessException.class, () -> routes.binding("GET /openapi/supply/Receipt/{id}/delivery-signatures"));
        // 仅采购入库使用多框扫码，普通收货接口不能借用。
        String frames = "/openapi/supply/Inbound/frame-receipts";
        verifyGrants(routes, "POST " + frames, Set.of("supply:inbound:query", "supply:inbound:add", "supply:inbound:transfer"));
        assertThrows(BusinessException.class, () -> routes.binding("POST /openapi/supply/Receipt/frame-receipts"));
        // 验证框号的前导零在真实开放接口示例中保留。
        var frame = (Map<?, ?>) ((List<?>) stockRequest(docs, frames).get("rows")).getFirst();
        assertEquals("FRAME", ((Map<?, ?>) frame.get("values")).get("inboundMode"));
        assertEquals("00178", ((Map<?, ?>) frame.get("values")).get("materialBarcode"));
    }

    /**
     * 执行流程：验证制单来源与动作 -> 分别检查两类通知 -> 排除跨品类和直接过账入口。
     * @param routes 实际 MVC 授权键
     * @param docs 对外请求和响应
     */
    private void verifyProductionAndNotices(OpenRoutes routes, OpenSpecification docs) {
        // 两边的转单权缺一不可。编辑需要制单修改，不额外要求新增。
        String mps = "/openapi/mps/order";
        verifyGrants(routes, "POST " + mps, Set.of("mps:order:query", "mps:order:add", "mps:order:transfer",
                "order:productionorder:query", "order:productionorder:transfer", "product:item:query"));
        verifyGrants(routes, "PUT " + mps, Set.of("mps:order:query", "mps:order:update", "order:productionorder:query", "product:item:query"));
        verifyGrants(routes, "GET " + mps + "/operations", Set.of("mps:order:query", "process:operation:query", "order:productionorder:query", "product:item:query"));
        verifyGrants(routes, "GET " + mps + "/exports", Set.of("mps:order:query", "mps:order:export", "order:productionorder:query", "product:item:query"));
        verifyGrants(routes, "GET " + mps + "/{id}/row-fields/export", Set.of("mps:order:query", "mps:order:export",
                "order:productionorder:query", "product:item:query"));
        verifyGrants(routes, "POST " + mps + "/{id}/row-fields/import", Set.of("mps:order:query", "mps:order:import",
                "mps:order:update", "order:productionorder:query", "product:item:query"));
        for (String key : List.of("GET " + mps + "/suit/candidates", "POST " + mps + "/suit")) {
            verifyGrants(routes, key, Set.of("mps:order:query", "mps:order:add", "mps:order:transfer",
                    "mps:order:suit", "order:productionorder:query", "order:productionorder:transfer", "product:item:query"));
        }
        // 拆单仅选择套装组成，不接收客户端改写后端计算的数量和配码。
        var split = stockRequest(docs, mps + "/suit");
        assertEquals(Set.of("productionId", "productionVersion", "billGenType", "partIds", "autoApprove"), split.keySet());
        assertEquals(false, split.get("autoApprove"));
        assertTrue(operation(docs, "GET /openapi/pageFields/mpsOrder/extensions")
                .get("x-response-example").toString().contains("rows.steps"));
        // 公司开关仅作为管理端按钮提示。应用可查许可，但不能在保存请求中写入。
        for (String suffix : List.of("/page", "/{id}")) {
            var example = operation(docs, "GET " + mps + suffix).get("x-response-example").toString();
            assertTrue(example.contains("cutAllowedFlag=false"));
            assertFalse(example.contains("cutAllowanceRequired"));
        }
        assertFalse(stockRequest(docs, mps).containsKey("cutAllowedFlag"));
        for (String action : List.of("allowCut", "cancelCut")) {
            String target = mps + "/transitions/" + action;
            assertEquals(Set.of("id", "version"), stockRequest(docs, target).keySet());
            assertTrue(operation(docs, "POST " + target).get("description").toString().contains("cutAllowedFlag"));
        }
        for (String key : List.of("GET /openapi/cutting/plan/sources", "POST /openapi/cutting/plan", "POST /openapi/cutting/plan/batches")) {
            assertTrue(operation(docs, key).get("description").toString().contains("mpsToCut"));
        }
        for (String action : List.of("approve", "unapprove", "void", "delete", "close", "reopen", "allowCut", "cancelCut")) {
            // 任一动作授权不可替代其他动作。
            verifyGrants(routes, "POST " + mps + "/transitions/" + action, Set.of("mps:order:query", "mps:order:" + action,
                    "order:productionorder:query", "product:item:query"));
        }
        // 单据只提交来源行键和数量，工艺快照、款号和状态必须由后端派生。
        var draft = stockRequest(docs, mps);
        assertInstanceOf(Integer.class, draft.get("productionVersion"));
        assertEquals(Set.of("productionLineId", "quantity"), ((Map<?, ?>) ((List<?>) draft.get("lines")).getFirst()).keySet());
        assertTrue(Collections.disjoint(draft.keySet(), Set.of("materials", "status", "totalQuantity", "number")));
        for (String kind : List.of("fabric", "accessory")) {
            // 按面料和辅料的实际路径反推固定权限前缀。
            String path = "/openapi/notice/" + kind;
            // 构造目标授权时不复用服务端枚举，避免同错同过。
            String prefix = "notice:" + kind + ":";
            verifyGrants(routes, "GET " + path + "/options", Set.of(prefix + "query"));
            verifyGrants(routes, "GET " + path + "/{id}/history", Set.of(prefix + "query", prefix + "history"));
            verifyGrants(routes, "POST " + path, Set.of(prefix + "query", prefix + "add"));
            verifyGrants(routes, "PUT " + path, Set.of(prefix + "query", prefix + "update"));
            verifyGrants(routes, "GET " + path + "/exports", Set.of(prefix + "query", prefix + "export"));
            verifyGrants(routes, "POST " + path + "/imports", Set.of(prefix + "query", prefix + "import", prefix + "add"));
            // 预览更新只能使用编辑权，同时校验导入权；不能借整单新增授权操作旧行。
            verifyGrants(routes, "GET " + path + "/{id}/row-fields/export", Set.of(prefix + "query", prefix + "export"));
            verifyGrants(routes, "POST " + path + "/{id}/row-fields/import", Set.of(prefix + "query", prefix + "import", prefix + "update"));
            for (String action : List.of("approve", "unapprove", "allocate", "release", "transfer", "void", "delete", "autoAllot")) {
                // 直接调用配库、取消配库和转领料都要单独授权。
                verifyGrants(routes, "POST " + path + "/transitions/" + action, Set.of(prefix + "query", prefix + action));
            }
            assertThrows(RuntimeException.class, () -> routes.binding("POST " + path + "/transitions/post"));
            // 草稿不能预先填入配库信息，配库动作必须定位已保存通知行。
            var notice = stockRequest(docs, path);
            assertEquals("plan", notice.get("sourceType"));
            assertFalse(notice.containsKey("allocations"));
            assertEquals(Set.of("demand", "quantity"), ((Map<?, ?>) ((List<?>) notice.get("lines")).getFirst()).keySet());
            assertTrue(stockRequest(docs, path + "/transitions/allocate").containsKey("allocations"));
            assertEquals(Set.of("id", "version"), stockRequest(docs, path + "/transitions/transfer").keySet());
        }
        // 公司设计权限不能替代业务修改、导入、导出和按钮发送权限。
        for (var module : Map.of("mpsOrder", "mps:order:", "noticeFabric", "notice:fabric:",
                "noticeAccessory", "notice:accessory:", "workday", "basic:workday:").entrySet()) {
            // 动态字段按页面资源键独立授权。
            String base = "/openapi/pageFields/" + module.getKey();
            // 操作前缀使用具体业务类型，不能跨品类使用。
            String prefix = module.getValue();
            verifyGrants(routes, "PUT " + base + "/values", Set.of(prefix + "query", prefix + "update"));
            verifyGrants(routes, "POST " + base + "/import", Set.of(prefix + "query", prefix + "update", prefix + "import"));
            verifyGrants(routes, "GET " + base + "/export", Set.of(prefix + "query", prefix + "export"));
            verifyGrants(routes, "POST " + base + "/webhook-events", Set.of(prefix + "query", "system:webhook:send", "design:" + module.getKey() + ":webhook"));
        }
    }

    /**
     * 按各自权限生成预览和写入文档，再将同一批示例反序列化为生产 DTO，验证选中行及版本。
     * @param routes 当前应用的真实控制器映射
     * @param docs 每个接口独立生成的文档
     */
    private void verifyCapacityPlans(OpenRoutes routes, OpenSpecification docs) {
        var mapper = io.swagger.v3.core.util.Json.mapper();
        // 联动复用单日人力和手工工时入口，但不得将来源标志作为普通可写字段。
        String single = "/openapi/business/personnel/capacities";
        var edit = mapper.valueToTree(docs.document("PUT " + single));
        var input = edit.at("/components/schemas/CapacityUpdateDTO/properties");
        assertFalse(input.has("inheritHours"));
        assertTrue(input.at("/hours/nullable").asBoolean());
        assertEquals("string", input.at("/hours/type").asText());
        assertEquals(1, input.at("/version/minimum").asInt());
        for (var suffix : List.of("/page", "/{id}")) {
            var value = mapper.valueToTree(docs.document("GET " + single + suffix)).at("/components/schemas/CapacityVO/properties");
            assertEquals("boolean", value.at("/inheritHours/type").asText());
            for (var key : List.of("id", "teamId", "hours", "extraHours", "personHours")) {
                assertEquals("string", value.path(key).path("type").asText(), key);
            }
        }
        var manual = mapper.valueToTree(docs.document("PUT /openapi/production/schedule/workloads"));
        assertEquals(93, manual.at("/components/schemas/Workloads/properties/days/maxItems").asInt());
        assertFalse(manual.at("/components/schemas/Labor/properties").has("source"));
        assertEquals(93, manual.at("/components/schemas/ResponseDTOInteger/properties/data/maximum").asInt());
        for (boolean schedule : List.of(false, true)) {
            var path = schedule ? "/openapi/production/schedule/workloads/personnel"
                    : "/openapi/business/personnel/capacities/standards";
            var grants = schedule
                    ? Set.of("supply:schedule:query", "supply:schedule:capacityQuery", "supply:schedule:workload",
                            "supply:schedule:refreshTeam", "personnel:team:query", "personnel:capacity:query")
                    : Set.of("personnel:capacity:query", "personnel:capacity:update", "personnel:capacity:applyStandards",
                            "personnel:team:query");
            verifyGrants(routes, "GET " + path, grants);
            verifyGrants(routes, "PUT " + path, grants);
            var preview = mapper.valueToTree(docs.document("GET " + path));
            var update = mapper.valueToTree(docs.document("PUT " + path));
            var get = preview.path("paths").path(path).path("get");
            var put = update.path("paths").path(path).path("put");
            for (var op : List.of(get, put)) {
                var notes = op.path("description").asText();
                assertTrue(notes.contains("GET /openapi/business/personnel/teams/{id}"), path);
                assertTrue(notes.contains("GET /openapi/business/personnel/capacities/page"), path);
                assertEquals(schedule, notes.contains("GET /openapi/production/schedule/capacities"));
                assertEquals(!schedule, notes.contains("personnelTeam.hours"));
                assertFalse(notes.contains("锁排"), path);
            }
            assertTrue(put.path("description").asText().contains(schedule
                    ? "PUT /openapi/production/schedule/workloads" : "PUT /openapi/business/personnel/capacities"));
            var query = get.at("/x-request-example/query");
            var keys = new HashSet<String>();
            for (var parameter : get.path("parameters")) {
                if (!"query".equals(parameter.path("in").asText())) continue;
                String key = parameter.path("name").asText();
                assertTrue(keys.add(key));
                assertTrue(parameter.path("required").asBoolean());
                assertEquals("string", parameter.at("/schema/type").asText(), key);
                assertEquals(query.path(key), parameter.path("example"), key);
            }
            assertEquals(schedule ? Set.of("teamId", "factoryId", "lineId", "startDate", "endDate")
                    : Set.of("teamId", "startDate", "endDate"), keys);
            var rows = get.at("/x-response-example/data");
            var body = put.at("/x-request-example/body");
            var count = put.at("/x-response-example/data");
            var models = update.at("/components/schemas");
            var fields = models.path(schedule ? "Refresh" : "Apply").path("properties");
            assertEquals(2, rows.size());
            assertEquals(body, put.at("/requestBody/content/application~1json/example"));
            assertTrue(count.isInt());
            assertEquals(schedule ? 2 : 1, count.asInt());
            assertEquals("string", models.at("/Source/properties/id/type").asText());
            assertEquals(1, models.at("/Source/properties/version/minimum").asInt());
            assertEquals(1, fields.at("/teamVersion/minimum").asInt());
            assertEquals(1, fields.at("/days/minItems").asInt());
            assertEquals(31, fields.at("/days/maxItems").asInt());
            assertEquals(31, models.at("/ResponseDTOInteger/properties/data/maximum").asInt());
            assertEquals(!schedule, preview.at("/components/schemas/CapacityPlanVO/properties").has("teamHours"));
            for (var key : schedule ? List.of("teamId", "factoryId", "lineId") : List.of("teamId")) {
                assertEquals("string", fields.path(key).path("type").asText());
                assertEquals(query.path(key), body.path(key));
            }
            // 标准应用只选继承行。排程允许读取手工日，但不要求班组标准的查看权。
            if (!schedule) {
                var apply = mapper.convertValue(body, CapacityPlanDTO.Apply.class);
                assertTrue(rows.at("/0/inheritHours").asBoolean());
                assertFalse(rows.at("/1/inheritHours").asBoolean(true));
                assertTrue(rows.at("/0/teamHours").isTextual());
                assertEquals(1, apply.days().size());
                assertEquals(rows.at("/0/teamVersion").asInt(), apply.teamVersion());
                assertEquals(rows.at("/0/id").asLong(), apply.days().getFirst().id());
                assertEquals(rows.at("/0/version").asInt(), apply.days().getFirst().version());
                continue;
            }
            var refresh = mapper.convertValue(body, ScheduleTeamDTO.Refresh.class);
            assertEquals(2, refresh.days().size());
            assertEquals(2, models.at("/Target/oneOf").size());
            assertEquals(0, models.at("/Target/properties/version/minimum").asInt(-1));
            var pattern = fields.at("/minutesPerPiece/pattern").asText();
            assertTrue(refresh.minutesPerPiece().toPlainString().matches(pattern));
            for (var invalid : List.of("0", "0.0", "-1", "1.00001", "1000000")) assertFalse(invalid.matches(pattern));
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.path(i);
                var day = refresh.days().get(i);
                assertFalse(row.path("source").has("teamHours"));
                assertEquals(row.at("/source/teamVersion").asInt(), refresh.teamVersion());
                assertEquals(row.at("/source/id").asLong(), day.source().id());
                assertEquals(row.at("/source/version").asInt(), day.source().version());
                assertEquals(row.at("/source/workDate"), row.at("/target/bizDate"));
                assertEquals(row.path("linked").asBoolean(), day.id() != null);
            }
            assertNull(refresh.days().getFirst().id());
            assertNull(refresh.days().getFirst().version());
            assertEquals(rows.at("/1/target/id").asLong(), refresh.days().getLast().id());
            assertEquals(0, refresh.days().getLast().version());
        }
    }

    /**
     * 执行流程：核验执行选单与各只读报表 -> 区分试排和正式拆分 -> 比对确认和撤销核算的示例。
     * @param routes 由真实业务映射展开的目录
     * @param docs 每个授权键独立生成的示例
     */
    private void verifyExecutionFlows(OpenRoutes routes, OpenSpecification docs) {
        // 下游选制单不能同时获得转单能力。
        verifyGrants(routes, "GET /openapi/mps/order/executions",
                Set.of("mps:order:query", "order:productionorder:query", "product:item:query"));
        // 固定报表与共享财务单据前缀不能混淆。
        verifyGrants(routes, "GET /openapi/finance/ledger/page", Set.of("finance:ledger:query"));
        verifyGrants(routes, "GET /openapi/finance/ledger/exports", Set.of("finance:ledger:query", "finance:ledger:export"));
        verifyGrants(routes, "GET /openapi/mps/cost/page", Set.of("mps:cost:query"));
        verifyGrants(routes, "GET /openapi/mps/cost/exports", Set.of("mps:cost:query", "mps:cost:export", "mps:order:export"));
        // 分码明细、期初和期末只能按当前账户有权查看的来源查询。
        verifyGrants(routes, "GET /openapi/order/track/page", Set.of("order:track:query", "order:productionorder:query"));
        verifyGrants(routes, "GET /openapi/order/track/{id}", Set.of("order:track:query", "order:productionorder:query"));
        verifyGrants(routes, "GET /openapi/order/track/exports", Set.of("order:track:query", "order:track:export",
                "order:productionorder:query", "order:productionorder:export"));
        // 进度详情的用料示例必须能关联同一次响应内的生产配码行。
        var track = (Map<?, ?>) operation(docs, "GET /openapi/order/track/{id}").get("x-response-example");
        // 读取示例单头，区分订单、配码行和用料各自的标识。
        var detail = (Map<?, ?>) track.get("data");
        // 只用示例中真实列出的配码行核对用料归属。
        var lineId = ((Map<?, ?>) ((List<?>) detail.get("lines")).getFirst()).get("id");
        // 长整型关联键按字符串返回，防止两边缺值时比较误通过。
        assertInstanceOf(String.class, lineId);
        assertEquals(lineId, ((Map<?, ?>) ((List<?>) detail.get("materials")).getFirst()).get("productionLineId"));
        // 同一生产行分两批入库。可选开关只存在于进度详情，原来的查询不要求附带该参数。
        var receiptOption = ((List<?>) operation(docs, "GET /openapi/order/track/{id}").get("parameters")).stream()
                .map(p -> (Map<?, ?>) p).filter(p -> "selfReceipts".equals(p.get("name"))).findFirst().orElseThrow();
        assertEquals("query", receiptOption.get("in"));
        assertEquals(false, receiptOption.get("required"));
        assertEquals(true, receiptOption.get("example"));
        // 入库原行不能用订单主键代替配码行，也不能附带仓库、价格或金额。
        var selfReceipts = (List<?>) detail.get("selfReceipts");
        assertEquals(2, selfReceipts.size());
        for (var value : selfReceipts) {
            // 每个示例仅公开查看核对表所需的来源编号、业务日期、行序和件数。
            var receipt = (Map<?, ?>) value;
            assertEquals(lineId, receipt.get("productionLineId"));
            assertInstanceOf(String.class, receipt.get("id"));
            assertInstanceOf(String.class, receipt.get("quantity"));
            assertEquals(Set.of("id", "productionLineId", "date", "number", "sequence", "progressNumber",
                    "mpsNumber", "mpsSeq", "quantity"), receipt.keySet());
        }
        // 列表及导出不允许选择明细模式。
        for (var action : List.of("page", "exports")) {
            assertFalse(operation(docs, "GET /openapi/order/track/" + action).get("parameters").toString().contains("selfReceipts"));
        }
        var ledger = (Map<?, ?>) operation(docs, "GET /openapi/finance/ledger/page").get("x-request-example");
        assertEquals("QUARTER", ((Map<?, ?>) ledger.get("query")).get("view"));
        // 锁排和解锁互相独立，拆分回传试排计算的天数和数量，不能携带任意排产结果。
        String schedule = "/openapi/production/schedule";
        // 产能保存按提交的日期另验新增或修改权限，查询能力本身不能代替日期写权限。
        for (String method : List.of("GET", "PUT")) {
            verifyGrants(routes, method + " " + schedule + "/capacities",
                    Set.of("supply:schedule:query", "supply:schedule:capacityQuery"));
        }
        // 试排不会落库，但同样读取产能、制单与生产明细，只向能拆单的调用人开放。
        for (String action : List.of("preview", "splits")) {
            verifyGrants(routes, "POST " + schedule + "/" + action, Set.of("supply:schedule:query",
                    "supply:schedule:capacityQuery", "supply:schedule:split", "supply:schedule:add", "supply:schedule:transfer"));
        }
        // 更新排期和锁定不共享修改权限。
        verifyGrants(routes, "PUT " + schedule + "/shifts", Set.of("supply:schedule:query", "supply:schedule:capacityQuery",
                "supply:schedule:shift", "supply:schedule:update", "supply:schedule:transfer"));
        verifyGrants(routes, "PUT " + schedule + "/locks", Set.of("supply:schedule:query", "supply:schedule:lock"));
        verifyGrants(routes, "PUT " + schedule + "/unlocks", Set.of("supply:schedule:query", "supply:schedule:unlock"));
        verifyGrants(routes, "GET " + schedule + "/exports", Set.of("supply:schedule:query", "supply:schedule:exportPlan"));
        // 只有排产能按生产单及锁定状态筛选，共用查询 DTO 不得在领料页面提示错误参数。
        for (String path : List.of("/supply/Schedule/page", "/production/schedule/exports", "/supply/Issue/page")) {
            // 通过公开参数检查实际契约，避开同名 DTO 的内部属性。
            var parameters = (List<?>) operation(docs, "GET /openapi" + path).get("parameters");
            var names = parameters.stream().map(p -> ((Map<?, ?>) p).get("name")).toList();
            for (String name : List.of("scheduleLocked", "orderId", "startDate", "endDate")) {
                assertEquals(!path.contains("/Issue/"), names.contains(name), path + "/" + name);
            }
        }
        // 正式提交的每日计划与预览完全一致。
        var preview = (Map<?, ?>) operation(docs, "POST " + schedule + "/preview").get("x-response-example");
        assertFalse(stockRequest(docs, schedule + "/preview").containsKey("days"));
        assertEquals(preview.get("data"), stockRequest(docs, schedule + "/splits").get("days"));
        // 确认与撤销均需查询，但各自使用独立的授权键。历史也要单独授权。
        String cost = "/openapi/mps/cost";
        verifyGrants(routes, "GET " + cost + "/{id}", Set.of("mps:cost:query"));
        verifyGrants(routes, "GET " + cost + "/{id}/history", Set.of("mps:cost:query", "mps:cost:history"));
        verifyGrants(routes, "POST " + cost + "/confirm", Set.of("mps:cost:query", "mps:cost:confirm"));
        verifyGrants(routes, "POST " + cost + "/revoke", Set.of("mps:cost:query", "mps:cost:revoke"));
        // 采集、核算结案和解结均单独授权，原自动归集权不适用。
        var closureRead = Set.of("mps:cost:query", "cost:share:query", "mps:cost:allocation");
        verifyGrants(routes, "GET " + cost + "/{id}/allocations", closureRead);
        verifyGrants(routes, "GET " + cost + "/{id}/closures",
                Set.of("mps:cost:query", "cost:share:query", "mps:cost:allocation", "mps:cost:history"));
        var allocation = (Map<?, ?>) operation(docs, "GET " + cost + "/{id}/allocations").get("x-response-example");
        var pending = (Map<?, ?>) allocation.get("data");
        assertEquals("17.5", pending.get("totalAmount"));
        var history = (Map<?, ?>) operation(docs, "GET " + cost + "/{id}/closures").get("x-response-example");
        var closureRows = (List<?>) history.get("data");
        assertEquals("CLOSED", ((Map<?, ?>) closureRows.getFirst()).get("state"));
        assertFalse(closureRows.toString().contains("fingerprint"));
        for (var action : Map.of("allocations", "aggregate", "closures", "close", "reopenings", "reopen").entrySet()) {
            String key = "PUT " + cost + "/" + action.getKey();
            var grants = new HashSet<>(closureRead);
            grants.add("mps:cost:" + action.getValue());
            verifyGrants(routes, key, grants);
            var example = (Map<?, ?>) operation(docs, key).get("x-request-example");
            var body = (Map<?, ?>) example.get("body");
            assertEquals(pending.get("fingerprint"), body.get("fingerprint"));
            assertEquals("close".equals(action.getValue()), body.containsKey("reason"));
            assertFalse(body.containsKey("sources") || body.containsKey("totalAmount"));
        }
        // 试算指纹按原文带回，撤销不能按同一版本重复确认。
        var trial = (Map<?, ?>) operation(docs, "GET " + cost + "/{id}").get("x-response-example");
        assertEquals(((Map<?, ?>) trial.get("data")).get("fingerprint"), stockRequest(docs, cost + "/confirm").get("fingerprint"));
        assertFalse(stockRequest(docs, cost + "/revoke").containsKey("fingerprint"));
    }

    /**
     * 执行流程：比较采购备注和复核权限 -> 校验仓月封账权限 -> 核对日历试算和批量写授权。
     * @param routes 真实控制器的权限目录
     * @param docs 逐项契约
     */
    private void verifyProgressAndWorkday(OpenRoutes routes, OpenSpecification docs) {
        var mps = operation(docs, "GET /openapi/mps/order/page");
        var data = (Map<?, ?>) ((Map<?, ?>) mps.get("x-response-example")).get("data");
        assertEquals(false, data.get("reverseOrderEnabled"));
        assertTrue(mps.get("description").toString().contains("reverseOrderEnabled"));
        // 查询、导出按各自 DTO 绑定和校验组决定分页要求，不能按同一个模板强制必填。
        for (var entry : Map.of("/mps/order/page", false, "/notice/fabric/page", true,
                "/order/purchase-progress/page", true, "/order/purchase-progress/exports", false).entrySet()) {
            var parameters = (List<?>) operation(docs, "GET /openapi" + entry.getKey()).get("parameters");
            var pagination = parameters.stream().map(v -> (Map<?, ?>) v)
                    .filter(p -> Set.of("pageNum", "pageSize").contains(p.get("name"))).toList();
            assertEquals(2, pagination.size());
            pagination.forEach(p -> assertEquals(entry.getValue(), p.get("required")));
        }
        // 采购行键、原单版本、跟进版本缺一不可，备注列仅限备注接口。
        for (String action : List.of("remark", "review", "unreview", "reply", "cancelReply", "remind")) {
            // 复核与反复核走不同的接口授权。
            String path = "/openapi/order/purchase-progress/" + action;
            verifyGrants(routes, "POST " + path, Set.of("order:purchaseprogress:query", "order:purchaseprogress:" + action));
            // 抵制共享 DTO 导致的越权写示例。
            var row = (Map<?, ?>) ((List<?>) stockRequest(docs, path).get("rows")).getFirst();
            var fields = new HashSet<>(List.of("id", "version", "revision"));
            if (action.equals("remark")) fields.add("remark2");
            if (action.equals("reply")) fields.addAll(List.of("replyOverDays", "replyPoints", "replyReason"));
            assertEquals(fields, row.keySet(), action);
        }
        // 仓库查询和库存权限同时满足，成品月结权限不能替代物料月结权限。
        String month = "/openapi/stock/material-month";
        for (var action : Map.of("GET /page", "", "GET /options/warehouseId", "", "GET /exports", "export",
                "POST /closures", "close", "POST /reversals", "reopen").entrySet()) {
            // 按照不同方法的最小必要权限逐一验证。
            var grants = new HashSet<>(Set.of("stock:materialMonth:query", "supply:inbound:inventory", "basic:warehouse:query"));
            if (!action.getValue().isEmpty()) grants.add("stock:materialMonth:" + action.getValue());
            verifyGrants(routes, action.getKey().replace(" /", " " + month + "/"), grants);
        }
        assertEquals(Set.of("warehouseId", "version", "month"), stockRequest(docs, month + "/closures").keySet());
        // 自然日历可查询，生成、更新、导出独立授权。
        verifyGrants(routes, "GET /openapi/workday/estimates", Set.of("basic:workday:query"));
        verifyGrants(routes, "POST /openapi/workday/generations", Set.of("basic:workday:query", "basic:workday:generate"));
        verifyGrants(routes, "PUT /openapi/workday", Set.of("basic:workday:query", "basic:workday:update"));
        verifyGrants(routes, "GET /openapi/workday/exports", Set.of("basic:workday:query", "basic:workday:export"));
        assertEquals(Set.of("yearMonth", "weekdays"), stockRequest(docs, "/openapi/workday/generations").keySet());
        assertFalse(operation(docs, "GET /openapi/pageFields/workday/extensions").toString().contains("rows.lines"));
    }

    /** 销售单的查询、配额及状态动作独立，行金额与已占用数不接受客户端提交。 */
    private void verifySales(OpenRoutes routes, OpenSpecification docs) {
        String path = "/openapi/sales/order";
        String prefix = "sales:order:";
        // 原交付跟踪保持原授权。只有新只读入口同时要求配货、调拨和仓库查看权。
        var closingTrace = "GET " + path + "/{id}/closing-transfers";
        verifyGrants(routes, "GET " + path + "/{id}/delivery", Set.of(prefix + "query", prefix + "delivery"));
        verifyGrants(routes, closingTrace, Set.of(prefix + "query", prefix + "delivery",
                "stock:allocate:query", "stock:transfer:query", "basic:warehouse:query"));
        // 核对结案调拨实例里的字符串主键、状态与三种版本互相独立。
        var closingExample = (Map<?, ?>) operation(docs, closingTrace).get("x-response-example");
        // 只取已核实的一张调拨，不能混入第二张配货的行键。
        var closed = (Map<?, ?>) ((List<?>) closingExample.get("data")).getFirst();
        assertEquals(Set.of("orderVersion", "lineIds", "allocationId", "allocationNumber", "allocationVersion",
                "transferId", "transferNumber", "transferStatus", "transferVersion"), closed.keySet());
        assertEquals(List.of("10002", "10003"), closed.get("lineIds"));
        assertEquals("10005", closed.get("transferId"));
        assertEquals(0, closed.get("transferVersion"));
        assertTrue(operation(docs, closingTrace).get("description").toString().contains("GET /openapi/stock/transfer/{id}"));
        verifyGrants(routes, "GET " + path + "/{id}/production", Set.of(prefix + "query", "order:productionorder:query"));
        verifyGrants(routes, "PUT " + path + "/adjust", Set.of(prefix + "query", prefix + "update"));
        // 两个入口按完整路径分别授权，历史接口仍只接收单头主键和版本。
        var whole = "POST " + path + "/produce";
        var styles = "POST " + path + "/style-productions";
        for (var route : List.of(whole, styles)) {
            verifyGrants(routes, route, Set.of(prefix + "query", prefix + "produce"));
        }
        var fullExample = (Map<?, ?>) operation(docs, whole).get("x-request-example");
        assertEquals(Set.of("id", "version"), ((Map<?, ?>) fullExample.get("body")).keySet());
        var selected = operation(docs, styles);
        var body = (Map<?, ?>) ((Map<?, ?>) selected.get("x-request-example")).get("body");
        assertEquals(Set.of("id", "version", "lineIds"), body.keySet());
        assertEquals(List.of("10002", "10003"), body.get("lineIds"));
        var description = selected.get("description").toString();
        assertTrue(description.contains("按款转产默认关闭"));
        assertTrue(description.contains("GET /openapi/order/production-order/snapshots"));
        assertTrue(description.contains("itemOrders"));
        assertTrue(operation(docs, "PUT " + path + "/adjust").get("description").toString().contains("PUT /openapi/mps/order"));
        var correction = (Map<?, ?>) operation(docs, "PUT " + path + "/adjust").get("x-request-example");
        assertEquals(Set.of("id", "version", "lineId", "quantity"), ((Map<?, ?>) correction.get("body")).keySet());
        verifyGrants(routes, "GET " + path + "/{id}/row-fields/export", Set.of(prefix + "query", prefix + "export"));
        verifyGrants(routes, "POST " + path + "/{id}/row-fields/import", Set.of(prefix + "query", prefix + "import", prefix + "update"));
        for (var key : List.of("/page", "/{id}", "/{field}/options", "/{id}/history")) {
            verifyGrants(routes, "GET " + path + key, Set.of(prefix + "query"));
        }
        verifyGrants(routes, "GET " + path + "/{id}/quotas", Set.of(prefix + "query", prefix + "transfer"));
        verifyGrants(routes, "POST " + path, Set.of(prefix + "query", prefix + "add"));
        verifyGrants(routes, "PUT " + path, Set.of(prefix + "query", prefix + "update"));
        verifyGrants(routes, "GET " + path + "/exports", Set.of(prefix + "query", prefix + "export"));
        for (var key : List.of("GET " + path + "/import-columns", "GET " + path + "/import-template",
                "POST " + path + "/imports/excel", "POST " + path + "/imports")) {
            verifyGrants(routes, key, Set.of(prefix + "query", prefix + "import", prefix + "add"));
        }
        for (var action : List.of("approve", "unapprove", "close", "reopen", "void", "submit", "withdraw", "finance", "unfinance")) {
            verifyGrants(routes, "POST " + path + "/transitions/" + action, Set.of(prefix + "query", prefix + action));
        }
        // 按款操作、财审和关行既要整单动作权，又要对应的行操作权。
        Map.of("approveStyle", "approve", "unapproveStyle", "unapprove", "financeStyle", "finance",
                "unfinanceStyle", "unfinance", "closeLine", "close", "reopenLine", "reopen").forEach((action, base) -> {
            verifyGrants(routes, "POST " + path + "/" + action, Set.of(prefix + "query", prefix + base, prefix + action));
            assertEquals(Set.of("id", "version", "lineIds"), stockRequest(docs, path + "/" + action).keySet());
            assertThrows(RuntimeException.class, () -> routes.binding("POST " + path + "/transitions/" + action));
        });
        assertThrows(RuntimeException.class, () -> routes.binding("POST " + path + "/transitions/post"));
        var order = stockRequest(docs, path);
        assertTrue(order.containsKey("customerId"));
        var line = (Map<?, ?>) ((List<?>) order.get("lines")).getFirst();
        assertTrue(line.keySet().containsAll(List.of("skuId", "quantity")));
        assertTrue(Collections.disjoint(line.keySet(), Set.of("amount", "available", "used")));
    }

    /**
     * 核查样衣借还、配码派工和打印工票三条链的真实授权、示例及禁止的旁路。
     * @param routes MVC 映射生成的授权目录
     * @param docs 每个真实处理方法的独立接口说明
     */
    private void verifySampleInventoryAndTickets(OpenRoutes routes, OpenSpecification docs) {
        String base = "/openapi/mps/sample";
        String query = "mps:sample:query";
        for (String suffix : List.of("/page", "/{id}", "/options")) {
            verifyGrants(routes, "GET " + base + suffix, Set.of(query));
        }
        verifyGrants(routes, "GET " + base + "/lots", Set.of(query, "stock:otherout:query",
                "stock:finished:query", "basic:warehouse:query", "mps:order:query"));
        verifyGrants(routes, "POST " + base, Set.of(query, "mps:sample:add"));
        verifyGrants(routes, "PUT " + base, Set.of(query, "mps:sample:update"));
        verifyGrants(routes, "DELETE " + base, Set.of(query, "mps:sample:delete"));
        verifyGrants(routes, "POST " + base + "/returns", Set.of(query, "mps:sample:add", "mps:sample:return"));
        verifyGrants(routes, "PUT " + base + "/approvals", Set.of(query, "mps:sample:approve"));
        verifyGrants(routes, "PUT " + base + "/revocations", Set.of(query, "mps:sample:revoke"));
        verifyGrants(routes, "GET /openapi/pageFields/mpsSample/extensions", Set.of(query));
        verifyGrants(routes, "GET /openapi/pageFields/mpsSample/references", Set.of(query));
        assertThrows(RuntimeException.class, () -> routes.binding("PUT /openapi/pageFields/mpsSample/values"));
        var loan = stockRequest(docs, base);
        assertTrue(loan.keySet().containsAll(List.of("date", "purpose", "employeeId", "warehouseId", "lotId", "quantity")));
        assertFalse(loan.containsKey("mpsLineId"));
        var returned = stockRequest(docs, base + "/returns");
        var source = (Map<?, ?>) ((List<?>) returned.get("records")).getFirst();
        assertTrue(source.keySet().containsAll(List.of("id", "version", "quantity")));
        assertEquals(false, returned.get("autoApprove"));
        assertFalse(returned.containsKey("stockId"));
        var task = (Map<?, ?>) ((List<?>) stockRequest(docs, "/openapi/sample/schedule").get("lines")).getFirst();
        assertTrue(task.containsKey("orderLineId"));
        assertFalse(task.containsKey("scheduleLineId"));
        for (String kind : List.of("progress", "capacity")) {
            var description = operation(docs, "POST /openapi/sample/" + kind).get("description").toString();
            assertTrue(description.contains("scheduleLineId") && description.contains("orderLineId"));
        }
        String labels = "GET /openapi/cutting/plan/{id}/ticket-labels";
        verifyGrants(routes, labels, Set.of("cutting:plan:query", "cutting:plan:print"));
        var parameters = operation(docs, labels).get("parameters").toString();
        assertTrue(parameters.contains("ticketIds") && parameters.contains("version"));
        assertTrue(operation(docs, labels).get("description").toString().contains("mps:order:query"));
    }

    /** 批量报价、价格下发、扫码与派工试算均需专用操作权。 */
    private void verifySampleFlows(OpenRoutes routes, OpenSpecification docs) {
        verifySampleInventoryAndTickets(routes, docs);
        String base = "/openapi/sample/";
        for (String kind : List.of("quote", "order", "schedule", "review", "loan", "progress", "capacity", "wage")) {
            // 每张样衣单据独立校验权限，导入预览要求编辑权，不借用新增权。
            var path = base + kind + "/{id}/row-fields/";
            var prefix = "sample:" + kind + ":";
            var grants = new HashSet<>(Set.of(prefix + "query", prefix + "revoke"));
            if (kind.equals("wage")) grants.add(prefix + "amount");
            verifyGrants(routes, "POST " + base + kind + "/transitions/revoke", grants);
            verifyGrants(routes, "GET " + base + kind + "/{id}/history", Set.of(prefix + "query", "support:dataChangeLog:query"));
            if (!kind.equals("review")) assertThrows(RuntimeException.class,
                    () -> routes.binding("GET " + base + kind + "/{id}/evidence-export"));
            verifyGrants(routes, "GET " + path + "export", Set.of(prefix + "query", prefix + "export"));
            verifyGrants(routes, "POST " + path + "import", Set.of(prefix + "query", prefix + "import", prefix + "update"));
            var workbook = (Map<?, ?>) operation(docs, "POST " + path + "import").get("x-request-example");
            assertEquals(Map.of("section", "lines"), workbook.get("query"));
            assertEquals(Map.of("file", "@demo.xlsx"), workbook.get("body"));
        }
        verifyGrants(routes, "GET " + base + "review/{id}/evidence-export", Set.of("sample:review:query",
                "sample:review:exportEvidence", "sample:order:query", "product:item:query"));
        verifyGrants(routes, "POST " + base + "quote/batches", Set.of("sample:quote:query", "sample:quote:add",
                "sample:quote:batchCreate", "product:item:query"));
        verifyGrants(routes, "POST " + base + "quote/price-transfers", Set.of("sample:quote:query",
                "sample:quote:transferPrice", "product:item:query", "product:price:query"));
        verifyGrants(routes, "GET " + base + "loan/pieces", Set.of("sample:loan:query", "sample:loan:scan", "sample:order:query"));
        verifyGrants(routes, "POST " + base + "schedule/plans", Set.of("sample:schedule:query", "sample:schedule:plan"));
        var row = (Map<?, ?>) ((List<?>) stockRequest(docs, base + "quote/batches").get("entries")).getFirst();
        assertTrue(((Map<?, ?>) row.get("quote")).keySet().containsAll(List.of("styleId", "customerId", "lines")));
        var transfer = (Map<?, ?>) ((List<?>) stockRequest(docs, base + "quote/price-transfers").get("entries")).getFirst();
        assertEquals(false, transfer.get("replace"));
        assertTrue(stockRequest(docs, base + "schedule/plans").containsKey("tasks"));
    }

    /**
     * 执行流程：对照月结整仓操作与报表 -> 验证规格入口和只读投影 -> 核对候选、版本和专用动作参数。
     * @param routes MVC 授权目录
     * @param docs 单接口文档
     */
    private void verifySkuAndMonth(OpenRoutes routes, OpenSpecification docs) {
        // 月结关闭和重开分别授权，不复用库存单据的审核权限。
        var month = "/openapi/stock/month";
        assertEquals(10, routes.module("成品月结报表", "", "").size());
        for (var entry : Map.of("GET /page", "", "GET /exports", "export", "GET /options/warehouseId", "",
                "POST /closures", "close", "POST /reversals", "reopen").entrySet()) {
            // 叠加来源及操作授权，缺少任意一项均不能通过。
            var grants = new HashSet<>(Set.of("stock:month:query", "basic:warehouse:query", "stock:finished:query", "product:item:query"));
            if (!entry.getValue().isEmpty()) grants.add("stock:month:" + entry.getValue());
            verifyGrants(routes, entry.getKey().replace(" /", " " + month + "/"), grants);
        }
        assertEquals(Map.of("warehouseId", "10005", "version", 1, "month", "2026-11"), stockRequest(docs, month + "/closures"));
        // 两种业务共用款号来源，只授予相应操作，不允许经页面字段更新来源。
        for (var kind : List.of("barcode", "price")) {
            // 限定单模块的具体方法和授权前缀。
            String path = "/openapi/product/" + kind;
            String prefix = "product:" + kind + ":";
            for (var suffix : List.of("/page", "/{id}", "/candidates")) {
                verifyGrants(routes, "GET " + path + suffix, Set.of("product:item:query", prefix + "query"));
            }
            verifyGrants(routes, "GET " + path + "/exports", Set.of("product:item:query", prefix + "query", prefix + "export"));
            verifyGrants(routes, "POST " + path, Set.of("product:item:query", prefix + "query", prefix + "add"));
            verifyGrants(routes, "PUT " + path, Set.of("product:item:query", prefix + "query", prefix + "update"));
            // 不能从投影发起按钮、修改或导入。
            String fields = "/openapi/pageFields/" + (kind.equals("barcode") ? "productBarcode" : "productPrice");
            verifyGrants(routes, "GET " + fields + "/extensions", Set.of("product:item:query", prefix + "query"));
            assertThrows(RuntimeException.class, () -> routes.binding("PUT " + fields + "/values"));
            assertThrows(RuntimeException.class, () -> routes.binding("POST " + fields + "/webhook-events"));
        }
        // 独立动作按方法路径查验，防止审核和反审核混用。
        verifyGrants(routes, "PUT /openapi/product/barcode/status", Set.of("product:item:query", "product:barcode:query", "product:barcode:status"));
        verifyGrants(routes, "PUT /openapi/product/barcode/approval", Set.of("product:item:query", "product:barcode:query", "product:barcode:approve"));
        verifyGrants(routes, "PUT /openapi/product/barcode/revocation", Set.of("product:item:query", "product:barcode:query", "product:barcode:revoke"));
        // 原款号入口同样复核条码启停权限，不能绕过独立条码管理授权。
        verifyGrants(routes, "PUT /openapi/product/item/sku/status", Set.of("product:item:status", "product:barcode:status"));
        for (String action : List.of("POST /openapi/product/item/sku", "PUT /openapi/product/item/sku/price",
                "PUT /openapi/product/item/sku/status")) {
            var schema = io.swagger.v3.core.util.Json.mapper().valueToTree(docs.document(action))
                    .at("/components/schemas/ProductItemActionDTO/properties");
            var request = (Map<?, ?>) operation(docs, action).get("x-request-example");
            var body = (Map<?, ?>) request.get("body");
            assertEquals(action.endsWith("/sku"), schema.has("skuCombinations"));
            assertEquals(action.endsWith("/price"), schema.has("priceTargets"));
            assertEquals(schema.has("skuCombinations"), body.containsKey("skuCombinations"));
            assertEquals(schema.has("priceTargets"), body.containsKey("priceTargets"));
            if (action.endsWith("/sku")) assertEquals("string", schema.at("/skuCombinations/items/properties/itemColorId/type").asText());
            if (action.endsWith("/price")) assertEquals("integer", schema.at("/priceTargets/items/properties/version/type").asText());
        }
        verifyGrants(routes, "PUT /openapi/product/price/approval", Set.of("product:item:query", "product:price:query", "product:price:approve"));
        verifyGrants(routes, "PUT /openapi/product/price/revocation", Set.of("product:item:query", "product:price:query", "product:price:revoke"));
        assertTrue(stockRequest(docs, "/openapi/product/barcode").containsKey("itemVersion"));
        assertTrue(stockRequest(docs, "/openapi/product/price").containsKey("version"));
    }

    /** 款图按关联主键与文件键双重匹配，技术附件只按所属款号和文件键匹配。 */
    private void verifyItemFileReviews(OpenRoutes routes, OpenSpecification docs) {
        var mapper = Json.mapper();
        for (String group : List.of("images", "attachments")) {
            boolean images = group.equals("images");
            for (boolean approve : List.of(true, false)) {
                String path = "/openapi/product/item/" + group + "/rows/" + (approve ? "approve" : "revoke");
                String key = "PUT " + path;
                verifyGrants(routes, key, Set.of("product:item:query", "product:item:" + group + (approve ? "RowApprove" : "RowRevoke")));
                var doc = mapper.valueToTree(docs.document(key));
                var op = doc.path("paths").path(path).path("put");
                assertTrue(op.path("description").asText().contains(images
                        ? "productItemImage.approvedFlag" : "productItemAttachment.approvedFlag"), key);
                assertEquals("#/components/schemas/ProductItemFileReviewDTO",
                        op.at("/requestBody/content/application~1json/schema/$ref").asText(), key);
                var model = doc.at("/components/schemas/ProductItemFileReviewDTO");
                assertEquals(mapper.valueToTree(List.of("id", "version", "rows")), model.path("required"), key);
                assertTrue(model.path("properties").has("ownerSetId"), key);
                assertFalse(model.path("additionalProperties").asBoolean(true), key);
                var rows = model.at("/properties/rows");
                assertEquals(1, rows.path("minItems").asInt(), key);
                assertTrue(rows.path("uniqueItems").asBoolean(), key);
                var row = rows.path("items");
                if (row.has("$ref")) row = doc.at(row.path("$ref").asText().substring(1));
                assertEquals(mapper.valueToTree(images ? List.of("imageId", "fileId", "version")
                        : List.of("fileId", "version")), row.path("required"), key);
                assertEquals(images, row.path("properties").has("imageId"), key);
                assertFalse(row.path("additionalProperties").asBoolean(true), key);
                var body = op.at("/x-request-example/body");
                assertEquals(approve ? 1 : 2, body.path("version").asInt(), key);
                assertEquals(images, body.at("/rows/0").has("imageId"), key);
                assertEquals(images ? "20001" : "20002", body.at("/rows/0/fileId").asText(), key);
                assertEquals(approve ? 0 : 1, body.at("/rows/0/version").asInt(-1), key);
                // 文档映射转为 JSON 树时会省略空值，直接检查示例键是否存在及成功载荷是否为空。
                var response = (Map<?, ?>) operation(docs, key).get("x-response-example");
                assertEquals(0, response.get("code"), key);
                assertTrue(response.containsKey("data"), key);
                assertNull(response.get("data"), key);
            }
        }
        var detail = mapper.valueToTree(docs.document("GET /openapi/product/item/{id}"));
        for (var name : List.of("ProductItemImageVO", "ProductItemAttachmentVO")) {
            var flag = detail.at("/components/schemas/" + name + "/properties/approvedFlag");
            assertTrue(flag.path("readOnly").asBoolean(), name);
            assertEquals("boolean", flag.path("type").asText(), name);
        }
        verifyProperties(docs, "PUT /openapi/product/item", "ProductItemUpdateDTO", "id", "attachmentReviews");
        verifyProperties(docs, "PUT /openapi/product/item/corrections", "ProductItemUpdateDTO", "id", "attachmentReviews");
    }

    /**
     * 独立检查技术组的四条路由、只读状态和示例。其他动作仍复用原有的款号 DTO。
     *
     * @param routes 按实际处理方法建立的路由
     * @param docs 每次只生成当前操作的模型
     */
    private void verifyItemTechnicalReviews(OpenRoutes routes, OpenSpecification docs) {
        var mapper = Json.mapper();
        for (String group : List.of("measurements", "crafts")) {
            for (boolean approve : List.of(true, false)) {
                String path = "/openapi/product/item/" + group + (approve ? "/approve" : "/revoke");
                String key = "PUT " + path;
                verifyGrants(routes, key, Set.of("product:item:query", "product:item:" + group + (approve ? "Approve" : "Revoke")));
                var doc = mapper.valueToTree(docs.document(key));
                var op = doc.path("paths").path(path).path("put");
                assertTrue(op.path("description").asText().contains("productItem." + group + "ApprovedFlag"), key);
                assertEquals("#/components/schemas/ProductItemActionDTO", op.at("/requestBody/content/application~1json/schema/$ref").asText(), key);
                var schema = doc.at("/components/schemas/ProductItemActionDTO");
                assertEquals(mapper.valueToTree(List.of("id", "version")), schema.path("required"), key);
                assertEquals(3, schema.path("properties").size(), key);
                assertTrue(schema.path("properties").has("ownerSetId"), key);
                assertFalse(schema.path("additionalProperties").asBoolean(true), key);
                assertEquals(mapper.valueToTree(Map.of("id", "10001", "version", approve ? 1 : 2)), op.at("/x-request-example/body"), key);
                var response = (Map<?, ?>) operation(docs, key).get("x-response-example");
                assertEquals(0, response.get("code"), key);
                assertTrue(response.containsKey("data"), key);
                assertNull(response.get("data"), key);
            }
        }
        for (String suffix : List.of("page", "{id}")) {
            var props = mapper.valueToTree(docs.document("GET /openapi/product/item/" + suffix))
                    .at("/components/schemas/ProductItemVO/properties");
            for (String flag : List.of("measurementsApprovedFlag", "craftsApprovedFlag")) {
                assertEquals("boolean", props.path(flag).path("type").asText(), suffix);
                assertTrue(props.path(flag).path("readOnly").asBoolean(), suffix);
            }
        }
        verifyProperties(docs, "POST /openapi/product/item", "ProductItemAddDTO", "name", "measurementsApprovedFlag", "craftsApprovedFlag");
        verifyProperties(docs, "PUT /openapi/product/item", "ProductItemUpdateDTO", "id", "measurementsApprovedFlag", "craftsApprovedFlag");
        verifyProperties(docs, "PUT /openapi/product/item/corrections", "ProductItemUpdateDTO", "id", "measurementsApprovedFlag", "craftsApprovedFlag");
    }

    /**
     * 校验款号下单许可的两个独立操作及主档只读字段。
     * 执行流程：从实际 MVC 目录分别核验权限和处理方法 -> 校验操作独有的请求模型与空回执 ->
     * 分页和详情复核只读字段，普通保存和强改排除这两列 -> 确认其他批量契约未被裁剪。
     *
     * @param routes 已登记的真实业务入口
     * @param docs 按单个操作解析模型与示例的文档服务
     * @throws AssertionError 授权、示例或模型与约定不一致
     */
    private void verifyOrderAllowances(OpenRoutes routes, OpenSpecification docs) {
        // 用文档实际使用的序列化器取出嵌套模型，核实样例可绑定控制器的 DTO。
        var mapper = Json.mapper();
        // 分别访问两个授权键，避免只对目录中已经存在的操作进行验证。
        for (boolean allow : List.of(true, false)) {
            // 操作码与处理方法分别核对，批量允许和批量取消不得互相借用。
            String action = allow ? "allowOrder" : "cancelOrder";
            // 以公开路径反查真实方法，不通过同名审批动作推导。
            String path = "/openapi/product/item/" + (allow ? "order-allowances" : "order-cancellations");
            // 授权键必须区分 HTTP 方法。
            String key = "PUT " + path;
            // 任缺查询或当前操作均拒绝，审批授权也不能替代下单许可。
            verifyGrants(routes, key, Set.of("product:item:query", "product:item:" + action));
            // 验证中文名称和对应的真实处理方法，防止动作交换。
            var binding = routes.binding(key);
            // 模块、标题和方法应与管理端一致。
            assertEquals("款号档案", binding.route().group(), key);
            assertEquals(allow ? "允许下单" : "取消下单", binding.route().title(), key);
            assertEquals(allow ? "batchAllowOrder" : "batchCancelOrder", binding.handler().getMethod().getName(), key);
            // 审批和来源写入都不能改变许可。
            assertFalse(binding.route().allowed(List.of("product:item:query", "product:item:batchApprove", "product:item:batchRevoke")), key);
            assertFalse(OpenSourceAspect.supports(binding.handler(), key), key);
            // 从单接口的引用解析共享请求模型及行模型，防止文档误放开其他批量字段。
            var doc = mapper.valueToTree(docs.document(key));
            // 只检查本次映射的 PUT 正文和授权说明。
            var op = doc.path("paths").path(path).path("put");
            // 正文必须存在，还需独立的许可查看权。
            assertTrue(op.at("/requestBody/required").asBoolean(), key);
            assertTrue(op.path("description").asText().contains("productItem.orderAllowedFlag"), key);
            // 对照请求引用和 DTO，避免无关或孤立的 schema 命中测试。
            assertEquals("#/components/schemas/ProductBatchDTO", op.at("/requestBody/content/application~1json/schema/$ref").asText(), key);
            // 共享 DTO 此处只允许 rows。
            var batch = doc.at("/components/schemas/ProductBatchDTO");
            // 拒绝省略 rows 或提交客户、分类及来源。
            assertEquals(mapper.valueToTree(List.of("rows")), batch.path("required"), key);
            assertEquals(1, batch.path("properties").size(), key);
            assertFalse(batch.path("additionalProperties").asBoolean(true), key);
            // 逐项检查条数、单行主键和版本，零版本须有效。
            var rows = batch.at("/properties/rows");
            // 上下限与生产 DTO 一致。
            assertEquals(1, rows.path("minItems").asInt(), key);
            assertEquals(500, rows.path("maxItems").asInt(), key);
            // 只解析该数组项所引用的行，不能从另一接口借同名模型。
            var item = rows.path("items");
            // 按 OpenAPI 的本地引用解析，内联模型直接核验其属性。
            var row = item.has("$ref") ? doc.at(item.path("$ref").asText().substring(1)) : item;
            // 定位信息齐全，不得接受批量绑定图片的附加数据。
            assertEquals(mapper.valueToTree(List.of("id", "version")), row.path("required"), key);
            assertEquals(2, row.path("properties").size(), key);
            assertFalse(row.path("additionalProperties").asBoolean(true), key);
            assertEquals("string", row.at("/properties/id/type").asText(), key);
            assertEquals("integer", row.at("/properties/version/type").asText(), key);
            assertEquals(0, row.at("/properties/version/minimum").asInt(-1), key);
            // 合成请求可还原业务主键，取消动作要使用允许之后的新版本。
            var body = op.at("/x-request-example/body");
            // 严格核对样本键集合及主键类型，避免混入任何业务资料。
            assertEquals(mapper.valueToTree(Map.of("rows", List.of(Map.of("id", "10001", "version", allow ? 0 : 1)))), body, key);
            // 将生成的结构实际绑定到生产输入，验证十进制字符串主键可以回传。
            assertEquals(10001L, mapper.convertValue(body, ProductBatchDTO.class).getRows().getFirst().getId(), key);
            // 原始成功回执应明确包含空 data，不能返回订单号。
            var response = (Map<?, ?>) operation(docs, key).get("x-response-example");
            // 核对业务成功码与无载荷协议。
            assertEquals(0, response.get("code"), key);
            assertTrue(response.containsKey("data"), key);
            assertNull(response.get("data"), key);
        }
        // 分页和详情共用只读状态。时间会因取消而为空。
        for (String suffix : List.of("page", "{id}")) {
            // 仅从该次查询的 VO 检查对外类型。
            var fields = mapper.valueToTree(docs.document("GET /openapi/product/item/" + suffix))
                    .at("/components/schemas/ProductItemVO/properties");
            // 授予查看不能使状态或时间成为可写项。
            assertEquals("boolean", fields.at("/orderAllowedFlag/type").asText(), suffix);
            assertTrue(fields.at("/orderAllowedFlag/readOnly").asBoolean(), suffix);
            assertEquals("string", fields.at("/orderAllowedTime/type").asText(), suffix);
            assertTrue(fields.at("/orderAllowedTime/readOnly").asBoolean(), suffix);
            assertTrue(fields.at("/orderAllowedTime/nullable").asBoolean(), suffix);
        }
        // 列表与按条件导出使用同一可选布尔筛选，不能将是否允许下单设成必填。
        for (String suffix : List.of("page", "exports")) {
            // 逐个核对参数位置，避免把筛选项误写进请求体。
            var parameters = (List<?>) operation(docs, "GET /openapi/product/item/" + suffix).get("parameters");
            // 控制器实际接收名称、类型和绑定位置均应与接口手册一致。
            assertTrue(parameters.stream().map(value -> (Map<?, ?>) value).anyMatch(parameter ->
                    "orderAllowedFlag".equals(parameter.get("name")) && "query".equals(parameter.get("in"))
                            && Boolean.FALSE.equals(parameter.get("required"))
                            && "boolean".equals(mapper.valueToTree(parameter.get("schema")).path("type").asText())), suffix);
        }
        // 两类查询范围在运行时独立求交，不能用静态路由权限要求所有查询同时具备两权。
        for (String suffix : List.of("page", "{id}", "exports")) {
            String description = operation(docs, "GET /openapi/product/item/" + suffix).get("description").toString();
            assertTrue(description.contains("product:item:queryFormalItem") && description.contains("product:item:queryDesignItem"), suffix);
        }
        assertTrue(operation(docs, "POST /openapi/product/item").get("description").toString().contains("initialDesignFlag"));
        assertTrue(operation(docs, "PUT /openapi/product/item/corrections").get("description").toString()
                .contains("product:item:editFormalItem"));
        assertFalse(operation(docs, "PUT /openapi/product/item/order-allowances").get("description").toString()
                .contains("product:item:editFormalItem"));
        // 选款条件使用同一查询协议。只在首次建档允许选择阶段，编辑与强改不能代替正式转款。
        for (String suffix : List.of("page", "exports")) {
            var parameters = (List<?>) operation(docs, "GET /openapi/product/item/" + suffix).get("parameters");
            for (String name : List.of("designFlag", "orderScene")) {
                assertTrue(parameters.stream().map(p -> (Map<?, ?>) p).anyMatch(p -> name.equals(p.get("name"))
                        && "query".equals(p.get("in")) && Boolean.FALSE.equals(p.get("required"))), name);
            }
        }
        verifyProperties(docs, "POST /openapi/product/item", "ProductItemAddDTO", "initialDesignFlag", "designFlag");
        verifyProperties(docs, "PUT /openapi/product/item", "ProductItemUpdateDTO", "id", "initialDesignFlag", "designFlag");
        verifyProperties(docs, "PUT /openapi/product/item/corrections", "ProductItemUpdateDTO", "id", "initialDesignFlag", "designFlag");
        // 新建、编辑与已审核更正均不能直接指定状态和时间。
        verifyProperties(docs, "POST /openapi/product/item", "ProductItemAddDTO", "name", "orderAllowedFlag", "orderAllowedTime");
        verifyProperties(docs, "PUT /openapi/product/item", "ProductItemUpdateDTO", "id", "orderAllowedFlag", "orderAllowedTime");
        verifyProperties(docs, "PUT /openapi/product/item/corrections", "ProductItemUpdateDTO", "id", "orderAllowedFlag", "orderAllowedTime");
        // 下单许可的局部裁剪必须保留报价送审原有的客户字段。
        verifyProperties(docs, "PUT /openapi/product/item/quotations", "ProductBatchDTO", "customerId");
    }

    /**
     * 执行流程：核对跨模块反查 -> 检查专用操作授权 -> 验证示例只使用所属资源的业务键。
     * @param routes 实际注册的授权目录
     * @param docs 接口示例生成器
     */
    private void verifyLinkedRecords(OpenRoutes routes, OpenSpecification docs) {
        // 生产订单打印及 BOM 追加分别鉴权，BOM 纠错不能复用整单导入的模板。
        String production = "/openapi/order/production-order";
        verifyGrants(routes, "GET " + production + "/{id}/print", Set.of("order:productionorder:query", "order:productionorder:export"));
        for (String action : List.of("GET " + production + "/bom/import-template", "POST " + production + "/bom/imports",
                "POST " + production + "/bom/imports/excel")) {
            verifyGrants(routes, action, Set.of("order:productionorder:query", "order:productionorder:import",
                    "order:productionorder:update", "product:item:query"));
        }
        var bomRows = (List<?>) stockRequest(docs, production + "/bom/imports").get("rows");
        var bom = (Map<?, ?>) ((Map<?, ?>) bomRows.getFirst()).get("data");
        assertEquals(Set.of("orderNo", "version", "itemCode", "kind", "materialCode", "quantity"), bom.keySet());
        for (String action : List.of("confirm", "unconfirm")) {
            verifyGrants(routes, "PUT /openapi/product/item/material/" + action,
                    Set.of("product:item:query", "product:item:" + action + "Material"));
        }
        // 调整历史用原订单和变更记录双重授权，查排示例仅使用共有可见列。
        String history = "GET /openapi/order/production-order/{id}/adjustments/history";
        verifyGrants(routes, history, Set.of("order:productionorder:query", "support:dataChangeLog:query"));
        var operation = operation(docs, history);
        var exampleRequest = (Map<?, ?>) operation.get("x-request-example");
        var query = (Map<?, ?>) exampleRequest.get("query");
        var expected = Map.of("headerFilters[0].field", "operation",
                "headerFilters[0].value", "申请调整", "headerSort.field", "positionNo", "headerSort.asc", true);
        assertEquals("1", String.valueOf(query.get("pageNum")));
        assertEquals(50, query.get("pageSize"));
        expected.forEach((key, value) -> assertEquals(value, query.get(key), key));
        var expectedNames = new HashSet<>(expected.keySet());
        expectedNames.addAll(List.of("id", "pageNum", "pageSize"));
        assertEquals(expectedNames, ((List<?>) operation.get("parameters")).stream()
                .filter(p -> !"header".equals(((Map<?, ?>) p).get("in")))
                .map(p -> ((Map<?, ?>) p).get("name")).collect(java.util.stream.Collectors.toSet()));
        // 抵扣和领料必须同时有目标录单与来源计划转单权，原单查看不要求重新转单。
        for (var kind : List.of(SupplyKind.Hold, SupplyKind.Transit, SupplyKind.Issue)) {
            verifyGrants(routes, "POST /openapi/supply/" + kind.name(), Set.of(kind.permission + "query",
                    kind.permission + "add", kind.permission + "transfer", "order:materialplan:query", "order:materialplan:transfer"));
            verifyGrants(routes, "GET /openapi/supply/" + kind.name() + "/{id}", Set.of(kind.permission + "query"));
            if (kind == SupplyKind.Issue) continue;
            // 两种抵扣的批量新增与批量状态操作必须分别授权，状态请求不可夹带业务值。
            String base = "/openapi/supply/" + kind.name();
            verifyGrants(routes, "POST " + base + "/batches", Set.of(kind.permission + "query", kind.permission + "add",
                    kind.permission + "transfer", "order:materialplan:query", "order:materialplan:transfer"));
            assertEquals(List.of(stockRequest(docs, base)), stockRequest(docs, base + "/batches").get("rows"));
            for (String action : List.of("approve", "void", "reverse")) {
                var path = base + "/reservation-transitions/" + action;
                verifyGrants(routes, "POST " + path, Set.of(kind.permission + "query", kind.permission + action));
                assertEquals(List.of(Map.of("id", "10001", "version", 1)), stockRequest(docs, path).get("rows"));
            }
            assertThrows(RuntimeException.class, () -> routes.binding("POST " + base + "/reservation-transitions/post"));
        }
        // 款号、面料、辅料复用反查实现，分别验证来源前缀。
        for (String module : List.of("product/item", "material/item", "material/accessory")) {
            String prefix = module.replace('/', ':');
            String key = "GET /openapi/" + module + "/{id}/usage";
            verifyGrants(routes, key, Set.of(prefix + ":query", prefix + ":usage"));
            var params = ((List<?>) operation(docs, key).get("parameters")).stream().map(p -> (Map<?, ?>) p).toList();
            var names = params.stream().map(p -> p.get("name")).toList();
            assertTrue(names.containsAll(Set.of("headerFilters[0].field", "headerFilters[0].value", "headerSort.field", "headerSort.asc")), key);
            assertTrue(Collections.disjoint(names, Set.of("searchCount", "sortItemList", "headerFilters", "headerSort")), key);
            var target = params.stream().filter(p -> "target".equals(p.get("name"))).findFirst().orElseThrow();
            assertEquals(module.equals("product/item"), target.get("schema").toString().contains("salesOrder"), key);
            var example = (Map<?, ?>) operation(docs, key).get("x-request-example");
            assertEquals("productionOrder", ((Map<?, ?>) example.get("query")).get("target"));
        }
        // 款号工艺和生产转单互不授权。
        verifyGrants(routes, "GET /openapi/product/item/{itemId}/tech/{group}", Set.of("product:item:query", "product:item:techQuery"));
        verifyGrants(routes, "PUT /openapi/product/item/{itemId}/tech/{group}",
                Set.of("product:item:query", "product:item:techQuery", "product:item:update", "product:item:techSave"));
        // 分组独立审核，不允许扩展为任意技术资料组的审核。
        for (String group : List.of("pack", "fee", "grade", "fill", "box")) {
            for (String action : List.of("approve", "revoke")) {
                String endpoint = "/openapi/product/item/{itemId}/tech/" + group + "/" + action;
                String grant = "product:item:" + group + (action.equals("approve") ? "Approve" : "Revoke");
                verifyGrants(routes, "POST " + endpoint, Set.of("product:item:query", "product:item:techQuery", grant));
                assertEquals(Set.of("version"), stockRequest(docs, endpoint).keySet());
            }
        }
        assertThrows(RuntimeException.class, () -> routes.binding("POST /openapi/product/item/{itemId}/tech/{group}/approve"));
        String tech = "/openapi/product/item/{itemId}/tech/";
        verifyGrants(routes, "GET " + tech + "box/templates", Set.of("product:item:query", "product:item:techQuery",
                "product:item:techSave", "product:item:update", "product:item:boxCopy"));
        verifyGrants(routes, "GET " + tech + "{group}/exports", Set.of("product:item:query", "product:item:techQuery", "product:item:export"));
        for (String key : List.of("GET " + tech + "{group}/import-template", "POST " + tech + "{group}/imports",
                "POST " + tech + "{group}/imports/excel")) {
            verifyGrants(routes, key, Set.of("product:item:query", "product:item:techQuery", "product:item:update",
                    "product:item:techSave", "product:item:import"));
            var request = (Map<?, ?>) operation(docs, key).get("x-request-example");
            assertTrue(request.get("url").toString().contains("/tech/grade/"));
            if (key.startsWith("POST")) assertEquals(1, ((Map<?, ?>) request.get("query")).get("version"));
        }
        verifyGrants(routes, "GET /openapi/order/production-order/{id}/transfer-preview",
                Set.of("order:productionorder:query", "order:productionorder:transfer"));
        // 客户地址工作簿的预览必须有编辑权，提交实际更新仍走主档。
        verifyGrants(routes, "GET /openapi/customer/{id}/row-fields/export", Set.of("customer:archive:query", "customer:archive:export"));
        verifyGrants(routes, "POST /openapi/customer/{id}/row-fields/import",
                Set.of("customer:archive:query", "customer:archive:import", "customer:archive:update"));
        var addresses = (Map<?, ?>) operation(docs, "POST /openapi/customer/{id}/row-fields/import").get("x-request-example");
        assertEquals("addresses", ((Map<?, ?>) addresses.get("query")).get("section"));
        for (String workbook : List.of("POST /openapi/product/item/{id}/row-fields/import",
                "GET /openapi/product/item/{id}/row-fields/export")) {
            // 子款按所属套装定位，套装规格对照按当前规格定位。
            var parameters = (List<?>) operation(docs, workbook).get("parameters");
            assertTrue(parameters.stream().map(p -> ((Map<?, ?>) p).get("name")).toList()
                    .containsAll(Set.of("ownerSetId", "skuId", "section")));
        }
        for (String party : List.of("factory", "supplier")) {
            // 往来单位工作簿须匹配所属分组，不能复用另一种档案的操作权限。
            String prefix = "partner:" + party + ":";
            String path = "/openapi/partner/" + party + "/{id}/row-fields/";
            verifyGrants(routes, "GET " + path + "export", Set.of(prefix + "query", prefix + "export"));
            verifyGrants(routes, "POST " + path + "import", Set.of(prefix + "query", prefix + "import", prefix + "update"));
            var workbook = (Map<?, ?>) operation(docs, "POST " + path + "import").get("x-request-example");
            assertEquals(Map.of("section", party.equals("factory") ? "lines" : "attachments"), workbook.get("query"));
        }
        // 分次归还不能沿用整单归还或只读历史权限。
        String borrowed = "/openapi/sample/loan/{id}/returns";
        verifyGrants(routes, "GET " + borrowed, Set.of("sample:loan:query", "sample:loan:returnHistory"));
        verifyGrants(routes, "POST " + borrowed, Set.of("sample:loan:query", "sample:loan:partialReturn"));
        assertEquals(Set.of("version", "lines"), stockRequest(docs, borrowed).keySet());
        // 基础权限与操作权按交集验证，确保客户授权价和普通规格价格互不替代。
        String path = "/openapi/product/customer-price";
        for (var action : Map.of("GET /page", "", "GET /sku/page", "", "GET /{id}", "", "GET /options", "",
                "GET /exports", "export", "GET /quote", "quote", "POST", "add", "PUT", "update",
                "PUT /approval", "approve", "PUT /revocation", "revoke").entrySet()) {
            var grants = new HashSet<>(Set.of("product:item:query", "product:price:query", "customer:archive:query", "product:customerPrice:query"));
            if (!action.getValue().isEmpty()) grants.add("product:customerPrice:" + action.getValue());
            String[] parts = action.getKey().split(" ");
            verifyGrants(routes, parts[0] + " " + path + (parts.length == 1 ? "" : parts[1]), grants);
        }
        var quote = (Map<?, ?>) operation(docs, "GET " + path + "/quote").get("x-request-example");
        assertEquals(Set.of("skuId", "skuVersion", "customerId", "effectiveDate"), ((Map<?, ?>) quote.get("query")).keySet());
        var list = (Map<?, ?>) operation(docs, "GET " + path + "/page").get("x-request-example");
        assertEquals("customer", ((Map<?, ?>) list.get("query")).get("kind"));
        assertTrue(stockRequest(docs, path).containsKey("skuVersion"));
        var result = (Map<?, ?>) operation(docs, "GET " + path + "/quote").get("x-response-example");
        assertEquals(Set.of("skuId", "skuVersion", "price", "source"), ((Map<?, ?>) result.get("data")).keySet());
    }

    /**
     * 核对排产档案三档（节点、流程、周期）、加工厂节点筛选、外发工序交接点候选及生产订单按交期预览的开放契约与权限隔离。
     *
     * @param mvc    已登记全部业务与开放路由的 MVC 映射
     * @param routes 开放授权目录
     * @param docs   单接口 OpenAPI 文档生成器
     * @throws Exception MVC 路由解析失败时抛出
     */
    private void verifyApsAndOrderPreview(RequestMappingHandlerMapping mvc, OpenRoutes routes, OpenSpecification docs) throws Exception {
        // 1. 排产档案分类下严格包含生产节点、生产流程、生产周期三个模块。
        var apsGroups = routes.groups("", "").stream()
                .filter(g -> "排产档案".equals(g.category()))
                .map(OpenRoutes.Group::name)
                .toList();
        assertEquals(List.of("排产档案·生产周期", "排产档案·生产流程", "排产档案·生产节点"), apsGroups);

        // 2. 核对生产节点完整开放契约与通用页面入口限制（禁止 /values、/export、/import）。
        var expectedNodeKeys = Set.of(
                "GET /openapi/aps/node/page",
                "GET /openapi/aps/node/{id}",
                "GET /openapi/aps/node/options",
                "POST /openapi/aps/node",
                "PUT /openapi/aps/node",
                "DELETE /openapi/aps/node",
                "PUT /openapi/aps/node/sequence",
                "GET /openapi/aps/node/exports",
                "GET /openapi/pageFields/apsNode/extensions",
                "GET /openapi/pageFields/apsNode/references",
                "GET /openapi/pageFields/apsNode/page",
                "POST /openapi/pageFields/apsNode/webhook-events"
        );
        assertEquals(expectedNodeKeys, routes.module("排产档案·生产节点", "", "").stream()
                .map(OpenRoutes.Route::key).collect(java.util.stream.Collectors.toSet()));
        verifyGrants(routes, "POST /openapi/aps/node", Set.of(ApsNodeEntity.PERM_ADD));
        verifyGrants(routes, "PUT /openapi/aps/node/sequence", Set.of(ApsNodeEntity.PERM_SORT));
        verifyGrants(routes, "POST /openapi/pageFields/apsNode/webhook-events",
                Set.of(ApsNodeEntity.PERM_QUERY, "design:apsNode:webhook", "system:webhook:send"));

        // 3. 核对生产流程完整开放契约（含明细工作簿导出/导入预览与通用入口排除）。
        var expectedWorkflowKeys = Set.of(
                "GET /openapi/aps/workflow/page",
                "GET /openapi/aps/workflow/{id}",
                "GET /openapi/aps/workflow/options",
                "POST /openapi/aps/workflow",
                "PUT /openapi/aps/workflow",
                "DELETE /openapi/aps/workflow",
                "GET /openapi/aps/workflow/{id}/rows",
                "PUT /openapi/aps/workflow/rows",
                "DELETE /openapi/aps/workflow/rows",
                "PUT /openapi/aps/workflow/sequence",
                "GET /openapi/aps/workflow/{id}/calculations",
                "PUT /openapi/aps/workflow/calculations",
                "PUT /openapi/aps/workflow/calculation-defaults",
                "GET /openapi/aps/workflow/exports",
                "GET /openapi/aps/workflow/{id}/row-fields/export",
                "POST /openapi/aps/workflow/{id}/row-fields/import",
                "GET /openapi/pageFields/apsWorkflow/extensions",
                "GET /openapi/pageFields/apsWorkflow/references",
                "GET /openapi/pageFields/apsWorkflow/page",
                "POST /openapi/pageFields/apsWorkflow/webhook-events"
        );
        assertEquals(expectedWorkflowKeys, routes.module("排产档案·生产流程", "", "").stream()
                .map(OpenRoutes.Route::key).collect(java.util.stream.Collectors.toSet()));
        verifyGrants(routes, "PUT /openapi/aps/workflow/calculation-defaults", Set.of(ApsWorkflowEntity.PERM_CALC_DEFAULT));
        verifyGrants(routes, "GET /openapi/aps/workflow/{id}/row-fields/export",
                Set.of(ApsWorkflowEntity.PERM_QUERY, ApsWorkflowEntity.PERM_EXPORT));
        verifyGrants(routes, "POST /openapi/aps/workflow/{id}/row-fields/import",
                Set.of(ApsWorkflowEntity.PERM_QUERY, ApsWorkflowEntity.PERM_IMPORT, ApsWorkflowEntity.PERM_UPDATE));
        verifyGrants(routes, "POST /openapi/pageFields/apsWorkflow/webhook-events",
                Set.of(ApsWorkflowEntity.PERM_QUERY, "design:apsWorkflow:webhook", "system:webhook:send"));

        // 4. 核对生产周期完整开放契约（含启禁用、明细工作簿及通用入口排除）。
        var expectedPeriodKeys = Set.of(
                "GET /openapi/aps/period/page",
                "GET /openapi/aps/period/{id}",
                "GET /openapi/aps/period/options",
                "POST /openapi/aps/period",
                "PUT /openapi/aps/period",
                "DELETE /openapi/aps/period",
                "GET /openapi/aps/period/{id}/rows",
                "PUT /openapi/aps/period/rows",
                "PUT /openapi/aps/period/status",
                "GET /openapi/aps/period/exports",
                "GET /openapi/aps/period/{id}/row-fields/export",
                "POST /openapi/aps/period/{id}/row-fields/import",
                "GET /openapi/pageFields/apsPeriod/extensions",
                "GET /openapi/pageFields/apsPeriod/references",
                "GET /openapi/pageFields/apsPeriod/page",
                "POST /openapi/pageFields/apsPeriod/webhook-events"
        );
        assertEquals(expectedPeriodKeys, routes.module("排产档案·生产周期", "", "").stream()
                .map(OpenRoutes.Route::key).collect(java.util.stream.Collectors.toSet()));
        verifyGrants(routes, "GET /openapi/aps/period/{id}/row-fields/export",
                Set.of(ApsPeriodEntity.PERM_QUERY, ApsPeriodEntity.PERM_EXPORT));
        verifyGrants(routes, "POST /openapi/aps/period/{id}/row-fields/import",
                Set.of(ApsPeriodEntity.PERM_QUERY, ApsPeriodEntity.PERM_IMPORT, ApsPeriodEntity.PERM_UPDATE));
        verifyGrants(routes, "POST /openapi/pageFields/apsPeriod/webhook-events",
                Set.of(ApsPeriodEntity.PERM_QUERY, "design:apsPeriod:webhook", "system:webhook:send"));

        // 排产三档一律禁止通用写入、通用主档导出与通用导入入口。
        for (String resource : List.of("apsNode", "apsWorkflow", "apsPeriod")) {
            assertThrows(RuntimeException.class, () -> routes.binding("PUT /openapi/pageFields/" + resource + "/values"));
            assertThrows(RuntimeException.class, () -> routes.binding("GET /openapi/pageFields/" + resource + "/export"));
            assertThrows(RuntimeException.class, () -> routes.binding("POST /openapi/pageFields/" + resource + "/import"));
        }

        // 5. 核对生产订单按交期预览、加工厂节点筛选与外发工序交接点筛选真实 MVC 解析及文档参数。
        for (String key : List.of(
                "POST /openapi/order/production-order/milestone-preview",
                "GET /openapi/aps/node/options",
                "GET /openapi/aps/workflow/10001/rows",
                "GET /openapi/aps/period/10001/rows",
                "POST /openapi/aps/workflow/10001/row-fields/import",
                "POST /openapi/aps/period/10001/row-fields/import",
                "GET /openapi/process/outsource/options",
                "GET /openapi/partner/factory/page"
        )) {
            String[] parts = key.split(" ");
            var request = new MockHttpServletRequest(parts[0], parts[1]);
            if (parts[1].endsWith("/row-fields/import")) {
                request.setContentType("multipart/form-data");
            }
            ServletRequestPathUtils.parseAndCache(request);
            var chain = mvc.getHandler(request);
            assertNotNull(chain, key);
            var resolved = routes.resolve(request, (HandlerMethod) chain.getHandler());
            assertNotNull(resolved, key);
            assertEquals(key.replace("/10001/", "/{id}/"), resolved.key());
        }
        verifyGrants(routes, "POST /openapi/order/production-order/milestone-preview",
                Set.of("order:productionorder:milestonePreview"));
        var previewOp = operation(docs, "POST /openapi/order/production-order/milestone-preview");
        assertEquals(List.of("业务单据·生产订单"), previewOp.get("tags"));
        var previewBody = (Map<?, ?>) ((Map<?, ?>) previewOp.get("x-request-example")).get("body");
        assertTrue(previewBody.containsKey("periodId"));
        assertTrue(previewBody.containsKey("deliveryDate"));

        var outsourceParams = ((List<?>) operation(docs, "GET /openapi/process/outsource/options").get("parameters"))
                .stream().map(v -> (Map<?, ?>) v).toList();
        assertTrue(outsourceParams.stream().anyMatch(p -> "handoverPoints".equals(p.get("name"))));

        var factoryParams = ((List<?>) operation(docs, "GET /openapi/partner/factory/page").get("parameters"))
                .stream().map(v -> (Map<?, ?>) v).toList();
        assertTrue(factoryParams.stream().anyMatch(p -> "nodeId".equals(p.get("name"))));
    }

    /**
     * 执行流程：逐一对照必需权限 -> 移除其中任意一项 -> 必须拒绝残缺授权。
     * @param routes MVC 授权目录
     * @param key 方法和路径
     * @param expected 允许该操作必须具备的完整权限
     */
    private void verifyGrants(OpenRoutes routes, String key, Set<String> expected) {
        // 按真实授权键读取，未注册时直接失败。
        var route = routes.binding(key).route();
        assertEquals(expected, Set.copyOf(route.permissions()), key);
        assertFalse(route.any(), key);
        assertTrue(route.allowed(List.copyOf(expected)), key);
        for (String permission : expected) {
            // 只验证操作级别，实际字段及记录由对应业务服务核查。
            assertFalse(route.allowed(expected.stream().filter(p -> !p.equals(permission)).toList()), key + "/" + permission);
        }
    }

    /**
     * 执行流程：定位业务 POST 文档 -> 提取示例正文。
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
        // 外协包含 16 类单据、在外台账及备注、成品入库财审。
        var groups = routes.groups("", "").stream().filter(group -> "外协管理".equals(group.category())).toList();
        assertEquals(16, CooperationKind.values().length);
        assertEquals(19, groups.size());
        String tracePattern = "/openapi/cooperation/{kind}/{id}/buy-receipt-trace";
        assertThrows(BusinessException.class, () -> routes.binding("GET " + tracePattern));
        var receiptHandler = routes.binding("GET /openapi/cooperation/buy/{id}/buy-receipt-trace").handler();
        var receiptRequest = new MockHttpServletRequest("GET", "/openapi/cooperation/buy/101/buy-receipt-trace");
        receiptRequest.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, tracePattern);
        receiptRequest.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("kind", "buy", "id", "101"));
        assertEquals("GET /openapi/cooperation/buy/{id}/buy-receipt-trace", routes.resolve(receiptRequest, receiptHandler).key());
        receiptRequest.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("kind", "process", "id", "101"));
        assertNull(routes.resolve(receiptRequest, receiptHandler));
        // 同一控制器按请求的真实入库类型匹配，未展开路径与其他业务均拒绝。
        String materialPattern = "/openapi/cooperation/{kind}/{id}/material-receipt-trace";
        assertThrows(BusinessException.class, () -> routes.binding("GET " + materialPattern));
        // 以加工入库为入口，再模拟换为原料领用，不能借同一处理方法扩大授权。
        var materialHandler = routes.binding("GET /openapi/cooperation/fabricin/{id}/material-receipt-trace").handler();
        var materialRequest = new MockHttpServletRequest("GET", "/openapi/cooperation/fabricin/101/material-receipt-trace");
        materialRequest.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, materialPattern);
        materialRequest.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("kind", "fabricin", "id", "101"));
        assertEquals("GET /openapi/cooperation/fabricin/{id}/material-receipt-trace", routes.resolve(materialRequest, materialHandler).key());
        materialRequest.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("kind", "fabricissue", "id", "101"));
        assertNull(routes.resolve(materialRequest, materialHandler));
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
            if (document == CooperationKind.process) {
                expected.add("POST " + path + "/allocations");
                verifyGrants(routes, "POST " + path + "/allocations",
                        Set.of(document.permission + "query", document.permission + "add", document.permission + "transfer"));
            }
            // 入口使用三张单据的授权交集，其他外协类型及未展开的路径均不可访问。
            String materialTrace = "GET " + path + "/{id}/material-receipt-trace";
            if (Set.of(CooperationKind.material, CooperationKind.fabricin, CooperationKind.accessoryin).contains(document)) {
                // 清单逐一比较五个权限，版本不得降为可省略的查询参数。
                expected.add(materialTrace);
                verifyGrants(routes, materialTrace, Set.of("cooperation:material:query", "cooperation:material:progress",
                        "cooperation:fabricin:query", "cooperation:accessoryin:query", "basic:warehouse:query"));
                var operation = operation(docs, materialTrace);
                var params = (List<?>) operation.get("parameters");
                assertTrue(params.stream().map(p -> (Map<?, ?>) p).anyMatch(p -> "version".equals(p.get("name"))
                        && "query".equals(p.get("in")) && Boolean.TRUE.equals(p.get("required"))));
                // 两笔不同状态的示例保持已收、待过账和余量独立，禁止泄露价格。
                var example = (Map<?, ?>) operation.get("x-response-example");
                var data = (Map<?, ?>) example.get("data");
                var line = (Map<?, ?>) ((List<?>) data.get("lines")).getFirst();
                assertEquals("7", line.get("receivedQty"));
                assertEquals("2", line.get("pendingQty"));
                assertEquals("3", line.get("remainingQty"));
                assertEquals(document == CooperationKind.accessoryin, line.get("accessoryFlag"));
                var receipts = (List<?>) line.get("receipts");
                assertEquals(2, receipts.size());
                assertEquals(document != CooperationKind.material, ((Map<?, ?>) receipts.getFirst()).get("current"));
                assertFalse(data.toString().contains("price"));
            } else {
                assertThrows(BusinessException.class, () -> routes.binding(materialTrace), materialTrace);
            }
            String trace = "GET " + path + "/{id}/buy-receipt-trace";
            if (Set.of(CooperationKind.buy, CooperationKind.buyin, CooperationKind.buyreturn).contains(document)) {
                expected.add(trace);
                verifyGrants(routes, trace, Set.of("cooperation:buy:query", "cooperation:buyin:query", "cooperation:buyreturn:query"));
                var spec = operation(docs, trace);
                var parameters = (List<?>) spec.get("parameters");
                assertTrue(parameters.stream().map(p -> (Map<?, ?>) p).anyMatch(p -> "version".equals(p.get("name"))
                        && "query".equals(p.get("in")) && Boolean.TRUE.equals(p.get("required"))));
                var example = (Map<?, ?>) spec.get("x-response-example");
                var received = (List<?>) ((Map<?, ?>) ((List<?>) ((Map<?, ?>) example.get("data")).get("lines")).getFirst()).get("receipts");
                assertEquals(2, ((List<?>) ((Map<?, ?>) received.getFirst()).get("returns")).size(), trace);
            } else {
                assertThrows(BusinessException.class, () -> routes.binding(trace), trace);
            }
            if (Set.of(CooperationKind.material, CooperationKind.fabricin, CooperationKind.accessoryin).contains(document)) {
                String plan = "GET " + path + "/{id}/approval-plan";
                expected.add(plan);
                verifyGrants(routes, plan, Set.of(document.permission + "query", document.permission + "approve"));
                assertTrue(docs.document(plan).toString().contains("rawFromIn"));
            }
            if (document == CooperationKind.process || document == CooperationKind.material) {
                // 已审调整与原单审批分别授权。
                expected.addAll(List.of("GET " + path + "/{id}/adjustments", "POST " + path + "/adjustments",
                        "POST " + path + "/adjustments/approve", "POST " + path + "/adjustments/reject"));
                verifyGrants(routes, "GET " + path + "/{id}/adjustments", Set.of(document.permission + "query"));
                verifyGrants(routes, "POST " + path + "/adjustments", Set.of(document.permission + "query", document.permission + "adjust"));
                for (String suffix : List.of("approve", "reject")) verifyGrants(routes, "POST " + path + "/adjustments/" + suffix,
                        Set.of(document.permission + "query", document.permission + "approveAdjustment"));
            }
            if (document == CooperationKind.material) {
                expected.add("GET " + path + "/{id}/progress");
                verifyGrants(routes, "GET " + path + "/{id}/progress", Set.of(document.permission + "query", document.permission + "progress"));
                var progress = (Map<?, ?>) operation(docs, "GET " + path + "/{id}/progress").get("x-response-example");
                var lines = (List<?>) ((Map<?, ?>) progress.get("data")).get("lines");
                assertTrue(((Map<?, ?>) lines.getFirst()).keySet().containsAll(Set.of("issuedQty", "reservedQty", "returnedQty",
                        "purchasedQty", "availablePurchaseQty")));
            }
            // 任何额外的内部管理或 Webhook 选行入口都应触发失败。
            for (var route : routes.module(document.title, "", "")) {
                // 路径必须唯一，空授权或缺少任意必要权限均拒绝。
                String key = route.key();
                if (key.endsWith("/print-preview")) {
                    verifyGrants(routes, key, Set.of(document.permission + "query", document.permission + "print"));
                    continue;
                }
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
            // 排除本单只允许两条选行路径，并且不能把编辑主键写入普通查询示例。
            var option = operation(docs, "GET " + path + "/options/{field}");
            var query = verifyReceiptOptions(option, document == CooperationKind.buyin || document == CooperationKind.processin, path);
            var notes = option.get("description").toString();
            boolean editing = document == CooperationKind.process || document == CooperationKind.processin;
            assertEquals(editing, query.contains("editingId"), path);
            assertEquals(editing, notes.contains("editingId"), path);
            assertEquals(document == CooperationKind.process, query.contains("mpsId"), path);
            assertEquals(document == CooperationKind.process, query.contains("processId"), path);
            assertFalse(optionSelectors(option).contains("sourceBomId"), path);
            if (editing) {
                String field = document == CooperationKind.process ? "productionLineId" : "sourceLineId";
                assertTrue(optionSelectors(option).contains(field) && query.contains("parent"), path);
                assertTrue(notes.contains("仅 " + field + " 可传 editingId"), path);
                assertTrue(notes.contains(document == CooperationKind.process ? "parent 为生产单 ID" : "parent 传加工单主键"), path);
                for (String term : List.of("转单权", "修改权", "状态和数量查看权", "明细编辑权", "新建和复制不传")) {
                    assertTrue(notes.contains(term), path + "/" + term);
                }
                var parameter = ((List<?>) option.get("parameters")).stream().map(p -> (Map<?, ?>) p)
                        .filter(p -> "editingId".equals(p.get("name"))).findFirst().orElseThrow();
                assertEquals(false, parameter.get("required"), path);
                assertFalse(option.get("x-request-example").toString().contains("editingId"), path);
            }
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
            // 入库按明细选库位，退料和核销严禁传可自由指定的批次。
            assertEquals(Set.of(CooperationKind.processin, CooperationKind.buyin, CooperationKind.fabricin,
                    CooperationKind.accessoryin).contains(document), line.containsKey("binId"), path);
            assertEquals(document == CooperationKind.processin || document == CooperationKind.buyin, line.containsKey("skuId"), path);
            if (document.outside()) {
                // 退核只能沿已过账领料来源，不能继承价格或库存写权限。
                assertFalse(line.containsKey("stockId"));
                assertEquals(document == CooperationKind.consume, line.containsKey("lossQuantity"));
                // 多个来源名称应逐一展示，避免误只列出第一个来源。
                for (var source : List.of(CooperationKind.fabricpick, CooperationKind.accessorypick,
                        CooperationKind.fabricissue, CooperationKind.accessoryissue)) {
                    assertTrue(operation.get("description").toString().contains(source.title), path);
                }
            }
        }
    }

    /**
     * 步骤一 -> 按原单核对路径和操作权 -> 步骤二 -> 区分新建和导入更新 -> 步骤三 -> 核对生成设计款的授权。
     * @param routes 真实 MVC 映射登记的业务路由
     * @param docs 按操作构造的独立契约
     */
    private void verifyAnnual(OpenRoutes routes, OpenSpecification docs) {
        for (String part : List.of("plan", "allocation")) {
            String path = "/openapi/annual/" + part;
            String prefix = "annual:" + part + ":";
            String query = prefix + "query";
            for (String suffix : List.of("/page", "/{id}", "/options")) {
                verifyGrants(routes, "GET " + path + suffix, Set.of(query));
            }
            verifyGrants(routes, "GET " + path + "/exports", Set.of(query, prefix + "export"));
            verifyGrants(routes, "GET " + path + "/{id}/lines/exports", Set.of(query, prefix + "export"));
            verifyGrants(routes, "GET " + path + "/{id}/row-fields/export", Set.of(query, prefix + "export"));
            verifyGrants(routes, "POST " + path + "/{id}/row-fields/import", Set.of(query, prefix + "import", prefix + "update"));
            verifyGrants(routes, "POST " + path, Set.of(query, prefix + "add"));
            verifyGrants(routes, "PUT " + path, Set.of(query, prefix + "update"));
            verifyGrants(routes, "PUT " + path + "/approval", Set.of(query, prefix + "approve"));
            verifyGrants(routes, "PUT " + path + "/revocation", Set.of(query, prefix + "unapprove"));
            verifyGrants(routes, "PUT " + path + "/cancellation", Set.of(query, prefix + "void"));
            // 同一 DTO 用于新增和更新，仅保存已存在的行才接受导入版本。
            String model = part.equals("plan") ? "AnnualPlanUpdateDTO" : "AnnualAllocationUpdateDTO";
            verifyProperties(docs, "POST " + path, model, "lines", "rowImportRevision");
            verifyProperties(docs, "PUT " + path, model, "rowImportRevision");
            // 从公开文档核对预览行键、列值和提交示例，禁止把业务版本当作页面版本。
            var update = Json.mapper().valueToTree(operation(docs, "PUT " + path));
            var preview = Json.mapper().valueToTree(operation(docs, "POST " + path + "/{id}/row-fields/import"));
            var body = update.at("/x-request-example/body");
            var line = body.at("/lines/0");
            assertTrue(update.path("description").asText().contains("POST " + path + "/{id}/row-fields/import"));
            assertTrue(preview.path("description").asText().contains("rowImportRevision"));
            assertTrue(body.path("rowImportRevision").isIntegralNumber());
            assertNotEquals(body.path("version"), body.path("rowImportRevision"));
            assertFalse(line.path("rowExtensions").isEmpty());
            assertEquals(preview.at("/x-response-example/data").path(line.path("id").asText()), line.path("rowExtensions"));
        }
        verifyGrants(routes, "POST /openapi/annual/allocation/items",
                Set.of("annual:allocation:query", "annual:allocation:generate", "product:item:add", "product:item:query"));
        assertFalse(routes.catalog().stream().anyMatch(r -> r.key().startsWith("PUT /openapi/pageFields/annual")
                && r.key().endsWith("/extensions")));
    }
    /**
     * 执行流程：核对在外台账的独立只读授权 -> 用领料行键查询流水 -> 验证仓库规则与推荐的权限边界。
     * @param routes 已经 MVC 展开的开放目录
     * @param docs 按真实处理方法生成的单接口契约
     */
    private void verifyWarehouseFlows(OpenRoutes routes, OpenSpecification docs) {
        // 台账不能复用外协领料、退料或库存单据的写接口。
        var ledger = routes.module("外协在外库存台账", "", "");
        assertEquals(4, ledger.size());
        for (var route : ledger) {
            if (route.key().equals("PUT /openapi/cooperation/outside/notes")) {
                verifyDedicatedAction(routes, route.key());
                continue;
            }
            // 不允许用导出替代查询权限，导出本身也必须独立授权。
            assertTrue(route.key().startsWith("GET /openapi/cooperation/outside/"), route.key());
            assertTrue(route.permissions().contains("cooperation:outside:query"));
            assertTrue(route.permissions().contains("basic:warehouse:query"));
            assertEquals(route.key().endsWith("/exports"), route.permissions().contains("cooperation:outside:export"));
            assertFalse(route.any());
            assertFalse(route.allowed(List.of("cooperation:outside:query", "cooperation:outside:export")), route.key());
        }
        // 下钻按领料行主键，不能传单据主键、物料或仓库批次主键。
        var events = operation(docs, "GET /openapi/cooperation/outside/events");
        var request = (Map<?, ?>) events.get("x-request-example");
        assertEquals(Set.of("lineId", "pageNum", "pageSize"), ((Map<?, ?>) request.get("query")).keySet());
        // 仓库推荐与规则维护分别申请，业务执行人只读到可操作目标仓。
        var recommendation = routes.binding("GET /openapi/basic/warehouse-rule/recommendation").route();
        assertEquals("基础档案·默认仓库规则", recommendation.group());
        assertEquals(List.of("basic:warehouse:query"), recommendation.permissions());
        // 推荐使用业务类型或真实来源，不接受指定部门或伪造分类。规则维护的仓库选项则允许传分类。
        var advice = operation(docs, recommendation.key());
        var query = (Map<?, ?>) ((Map<?, ?>) advice.get("x-request-example")).get("query");
        assertEquals(Map.of("business", "selfin"), query);
        var parameters = ((List<?>) advice.get("parameters")).stream().map(v -> (Map<?, ?>) v).toList();
        assertTrue(parameters.stream().noneMatch(v -> Set.of("categoryId", "departmentId").contains(v.get("name"))));
        var options = operation(docs, "GET /openapi/basic/warehouse-rule/options");
        assertTrue(((List<?>) options.get("parameters")).stream().anyMatch(v -> "categoryId".equals(((Map<?, ?>) v).get("name"))));
        // 仓库查询权不能写入、读出或导入规则。
        String path = "/openapi/basic/warehouse-rule";
        for (String key : List.of("GET " + path + "/page", "GET " + path + "/{id}", "GET " + path + "/options",
                "GET " + path + "/exports", "GET " + path + "/import-template", "POST " + path + "/imports/excel",
                "POST " + path + "/imports", "POST " + path, "PUT " + path, "DELETE " + path,
                "PUT " + path + "/enable", "PUT " + path + "/disable")) {
            // 按相同的资源前缀验证各项命令，避免漏开放或误用推荐权限。
            var route = routes.binding(key).route();
            assertEquals(recommendation.group(), route.group());
            assertFalse(route.allowed(recommendation.permissions()), route.key());
            assertTrue(route.permissions().stream().anyMatch(p -> p.startsWith("basic:warehouseRule:")), route.key());
        }
        // 创建规则使用真实业务键和目标仓主键，排除版本和启停字段。
        var rule = stockRequest(docs, path);
        assertEquals(Set.of("name", "business", "warehouseId", "priority"), rule.keySet());
        assertEquals(StockKind.selfin.name(), rule.get("business"));
        // 独立档案使用页面版本与记录版本，不能出现单据明细列或“仅草稿可改”的提示。
        String fields = "/openapi/pageFields/basicWarehouseRule";
        var values = operation(docs, "PUT " + fields + "/values");
        assertFalse(values.get("description").toString().contains("仅草稿"));
        assertTrue(((Map<?, ?>) values.get("x-request-example")).get("body").toString().contains("ext_10003"));
        assertFalse(operation(docs, "GET " + fields + "/extensions").toString().contains("rows.lines"));
        // 自制入库的请求模型不能强制传物料或款号，也不能开放来源派生列。
        var create = operation(docs, "POST /openapi/stock/selfin");
        var content = (Map<?, ?>) ((Map<?, ?>) create.get("requestBody")).get("content");
        var schema = (Map<?, ?>) ((Map<?, ?>) content.get("application/json")).get("schema");
        var lines = (Map<?, ?>) ((Map<?, ?>) schema.get("properties")).get("lines");
        var item = (Map<?, ?>) lines.get("items");
        assertFalse(item.containsKey("oneOf"));
        assertEquals(Set.of("progressId", "skuId", "quantity"), Set.copyOf((List<?>) item.get("required")));
    }

    /**
     * 执行流程：对照实际 JSON 数字与文本类型，再检查查询值、明细精度和单笔返回主键。
     *
     * @param docs 已注册的独立接口文档
     */
    private void verifyNumberExamples(OpenSpecification docs) {
        var mapper = io.swagger.v3.core.util.Json.mapper();
        // BigDecimal 在输出模型中是文本，普通数量和查询参数仍按各自的绑定类型传入。
        for (var entry : Map.of(
                "GET /openapi/attendance/summary/salary", "AttendanceSummaryVO/properties/salary",
                "GET /openapi/basic/freight/matches", "BasicFreightVO/properties/price",
                "GET /openapi/material/pricing/matches", "MaterialPricingVO/properties/minQty",
                "GET /openapi/order/material-plan/page", "MaterialPlanLineVO/properties/plannedQty",
                "GET /openapi/product/pattern/{id}", "Line/properties/measurement",
                "GET /openapi/quality/physical/page", "Line/properties/measured",
                "GET /openapi/sales/packaging/{id}/snapshots", "Line/properties/usageQty",
                "GET /openapi/stock/packing/{id}/labels", "Box/properties/weight",
                "PUT /openapi/stock/report/notes", "Note/properties/lotId",
                "POST /openapi/sales/order/transitions/approve", "Transition/properties/id").entrySet()) {
            var doc = mapper.valueToTree(docs.document(entry.getKey()));
            assertEquals("string", doc.at("/components/schemas/" + entry.getValue() + "/type").asText(), entry.getKey());
        }
        // 查询示例和各参数自己的示例均须符合相同的模型。
        for (var entry : Map.of("attendance/summary/salary", "overtimeRate", "material/pricing/matches", "quantity",
                "stock/report/events", "lotId", "pieces/stock/kits", "ticketId",
                "order/production-order/snapshots", "itemId").entrySet()) {
            var op = mapper.valueToTree(operation(docs, "GET /openapi/" + entry.getKey()));
            var value = op.path("x-request-example").path("query").path(entry.getValue());
            var param = java.util.stream.StreamSupport.stream(op.path("parameters").spliterator(), false)
                    .filter(p -> p.path("name").asText().equals(entry.getValue())).findFirst().orElseThrow();
            assertEquals(param.path("example"), value, entry.getKey());
            boolean id = entry.getValue().endsWith("Id");
            assertEquals(id ? "string" : "number", param.at("/schema/type").asText());
            assertTrue(id ? value.isTextual() : value.isNumber(), entry.getKey());
        }
        // 小主键按数字返回，超出 JS 安全整数时才走另一分支，不能把所有 Long 都展示成字符串。
        for (String path : List.of("attendance/record", "attendance/rule", "performance/account", "pieces/stock/cutIn",
                "pieces/stock/semiIn", "quality/criterion")) {
            var doc = mapper.valueToTree(docs.document("POST /openapi/" + path));
            var choices = doc.at("/components/schemas/ResponseDTOLong/properties/data/oneOf");
            assertEquals(9007199254740991L, choices.at("/0/maximum").asLong(), path);
            assertEquals("string", choices.at("/1/type").asText(), path);
            assertTrue(doc.path("paths").path("/openapi/" + path).at("/post/x-response-example/data").isIntegralNumber(), path);
        }
    }

    /**
     * 执行流程：拆分授权键 -> 定位本接口唯一的方法与路径。
     * @param docs 单接口文档
     * @param key 目录中的完整方法与路径
     * @return 用于检查请求和响应的契约
     */
    private Map<?, ?> operation(OpenSpecification docs, String key) {
        // 只使用本次生成的契约，禁止从其他端点补全缺失参数。
        var parts = key.split(" ");
        var paths = (Map<?, ?>) docs.document(key).get("paths");
        return (Map<?, ?>) ((Map<?, ?>) paths.get(parts[1])).get(parts[0].toLowerCase(Locale.ROOT));
    }

    /**
     * 执行流程：独立核对销售配货和复核动作，其余专用入口对照控制器声明验证全部必要权限。
     * @param routes 已装配的真实入口
     * @param key 请求方法和路径
     */
    private void verifyDedicatedAction(OpenRoutes routes, String key) {
        var binding = routes.binding(key);
        var permission = binding.handler().getMethodAnnotation(cn.dev33.satoken.annotation.SaCheckPermission.class);
        if (key.startsWith("POST /openapi/stock/transfer/batch-transitions/")) {
            // 调拨处理方法由路径动作决定权限，只有明确列出的四种流程可批办。
            String action = key.substring(key.lastIndexOf('/') + 1);
            assertTrue(Set.of("approve", "post", "reverse", "void").contains(action));
            verifyGrants(routes, key, Set.of("stock:transfer:query", "basic:warehouse:query", "stock:transfer:" + action));
            return;
        }
        if (key.contains("/sale/reviews/")) {
            verifyGrants(routes, key, Set.of("stock:sale:query", "basic:warehouse:query", "stock:sale:" + key.substring(key.lastIndexOf('/') + 1)));
            return;
        }
        if (key.equals("POST /openapi/stock/allocate/ratio-dispatches")) {
            // 不复用旧按箱操作的应用授权，新动作还须独立转出权限。
            verifyGrants(routes, key, Set.of("stock:allocate:query", "basic:warehouse:query", "stock:allocate:ratioDispatch",
                    "stock:allocate:pack", "stock:sale:query", "stock:sale:transfer", "stock:sale:add"));
            return;
        }
        if (key.startsWith("POST /openapi/stock/allocate/")) {
            if (key.endsWith("/transfers")) {
                verifyGrants(routes, key, Set.of("stock:allocate:query", "basic:warehouse:query", "stock:allocate:relocate",
                        "stock:allocate:close", "stock:transfer:query", "stock:transfer:add"));
            } else {
                assertTrue(key.endsWith("/packages") || key.endsWith("/shipments"));
                verifyGrants(routes, key, Set.of("stock:allocate:query", "basic:warehouse:query",
                        key.endsWith("/packages") ? "stock:allocate:pack" : "stock:allocate:ship",
                        "stock:sale:transfer", "stock:sale:query", "stock:sale:add"));
            }
            return;
        }
        assertNotNull(permission, key);
        assertTrue(Arrays.stream(permission.value()).anyMatch(p -> p.endsWith(":query")), key);
        verifyGrants(routes, key, Set.of(permission.value()));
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
                "GET " + fields + "/references",
                "GET " + fields + "/page", "GET " + fields + "/export", "POST " + fields + "/import",
                "PUT " + fields + "/values", "POST " + fields + "/webhook-events"));
        // 独立列出合法动作，防止目录与枚举同步误放开过账。
        for (String action : List.of("approve", "unapprove", "void", "delete", "post", "reverse")) {
            if (!posting && Set.of("post", "reverse").contains(action)) continue;
            expected.add("POST " + path + "/transitions/" + action);
        }
        return expected;
    }

    /** 核对六个目录操作 -> 扩展结构只读 -> 禁止通用动态值写口绕过两级范围。 */
    private void verifyMaterialTechnique(OpenRoutes routes) {
        // 业务操作独立授权，不能通过查询代替新增、修改、删除或导出。
        String path = "/openapi/material/technique";
        String query = "material:technique:query";
        verifyGrants(routes, "GET " + path + "/page", Set.of(query));
        verifyGrants(routes, "GET " + path + "/{id}", Set.of(query));
        verifyGrants(routes, "GET " + path + "/exports", Set.of(query, "material:technique:export"));
        verifyGrants(routes, "POST " + path, Set.of(query, "material:technique:add"));
        verifyGrants(routes, "PUT " + path, Set.of(query, "material:technique:update"));
        verifyGrants(routes, "DELETE " + path, Set.of(query, "material:technique:delete"));
        // 独立扩展页面仅通过原档业务端点持久化。
        verifyGrants(routes, "GET /openapi/pageFields/materialTechnique/extensions", Set.of(query));
        assertFalse(routes.catalog().stream().anyMatch(route ->
                route.key().equals("PUT /openapi/pageFields/materialTechnique/values")));
    }

    /** 两个档案的读、写、私有原件和扩展授权均相互独立。 */
    private void verifyGallery(OpenRoutes routes) {
        // 文件直读仍要经原业务入口，通用上传权限不能单独取得任何一页的图片。
        for (boolean category : List.of(false, true)) {
            String path = category ? "/openapi/material/gallery-category" : "/openapi/material/gallery";
            String resource = category ? "materialGalleryCategory" : "materialGallery";
            String prefix = category ? "material:galleryCategory:" : "material:gallery:";
            String query = prefix + "query";
            verifyGrants(routes, "GET " + path + "/page", Set.of(query));
            verifyGrants(routes, "GET " + path + "/{id}", Set.of(query));
            verifyGrants(routes, "GET " + path + "/exports", Set.of(query, prefix + "export"));
            verifyGrants(routes, "POST " + path, Set.of(query, prefix + "add"));
            verifyGrants(routes, "PUT " + path, Set.of(query, prefix + "update"));
            verifyGrants(routes, "DELETE " + path, Set.of(query, prefix + "delete"));
            verifyGrants(routes, "POST " + path + "/pictures", Set.of(query, prefix + "add", "support:file:upload"));
            verifyGrants(routes, "POST " + path + "/{id}/pictures", Set.of(query, prefix + "update", "support:file:upload"));
            verifyGrants(routes, "DELETE " + path + "/pictures/{fileId}", Set.of(query, "support:file:upload"));
            verifyGrants(routes, "GET " + path + "/{id}/picture", Set.of(query));
            verifyGrants(routes, "GET " + path + "/{id}/picture/preview", Set.of(query));
            verifyGrants(routes, "GET /openapi/pageFields/" + resource + "/extensions", Set.of(query));
            assertFalse(routes.catalog().stream().anyMatch(route ->
                    route.key().equals("PUT /openapi/pageFields/" + resource + "/values")));
            if (category) verifyGrants(routes, "GET " + path + "/options", Set.of(query));
            if (!category) {
                verifyGrants(routes, "POST " + path + "/approve", Set.of(query, prefix + "approve"));
                verifyGrants(routes, "POST " + path + "/unapprove", Set.of(query, prefix + "unapprove"));
            }
        }
    }

    /** 工序档案的业务、工作簿和来源均使用受控业务入口。 */
    private void verifyMaterialProcess(OpenRoutes routes) {
        String path = "/openapi/material/process";
        String query = "material:process:query";
        for (String suffix : List.of("/page", "/{id}", "/owners/{id}", "/options/{field}")) {
            verifyGrants(routes, "GET " + path + suffix, Set.of(query));
        }
        verifyGrants(routes, "GET " + path + "/exports", Set.of(query, "material:process:export"));
        verifyGrants(routes, "POST " + path, Set.of(query, "material:process:add"));
        verifyGrants(routes, "PUT " + path, Set.of(query, "material:process:update"));
        verifyGrants(routes, "DELETE " + path, Set.of(query, "material:process:delete"));
        verifyGrants(routes, "PUT " + path + "/approve", Set.of(query, "material:process:approve"));
        verifyGrants(routes, "PUT " + path + "/unapprove", Set.of(query, "material:process:unapprove"));
        verifyGrants(routes, "PUT " + path + "/transfer", Set.of(query, "material:process:transfer",
                "material:item:query", "material:item:update"));
        verifyGrants(routes, "GET " + path + "/{id}/row-fields/export", Set.of(query, "material:process:export"));
        verifyGrants(routes, "POST " + path + "/{id}/row-fields/import", Set.of(query, "material:process:import", "material:process:update"));
        verifyGrants(routes, "GET /openapi/pageFields/materialProcess/extensions", Set.of(query));
        assertFalse(routes.catalog().stream().anyMatch(route -> route.key().equals("PUT /openapi/pageFields/materialProcess/values")));
    }

    /** 八项工序技能操作均需独立授权，目录示例保留 E 档和员工当前版本。 */
    private void verifyEmployeeSkills(OpenRoutes routes, OpenSpecification docs) {
        // 员工面板的实际资源前缀。
        String path = "/openapi/business/personnel/employees";
        // 读取同时需要员工和工序查询权限。
        String query = "personnel:employee:query";
        // 受权查看技能不代表能改员工。
        String read = "personnel:employee:skillQuery";
        // 工序来源授权不能由员工操作代替。
        String source = "process:operation:query";
        // 维护动作在同一员工修改权基础上分开授予。
        String edit = "personnel:employee:update";
        verifyGrants(routes, "GET " + path + "/{id}/operation-skills", Set.of(query, read, source));
        verifyGrants(routes, "GET " + path + "/{id}/operation-skills/options", Set.of(query, read, source, edit, "personnel:employee:skillAdd"));
        verifyGrants(routes, "POST " + path + "/operation-skills", Set.of(query, read, source, edit, "personnel:employee:skillAdd"));
        verifyGrants(routes, "PUT " + path + "/operation-skills", Set.of(query, read, source, edit, "personnel:employee:skillUpdate"));
        verifyGrants(routes, "DELETE " + path + "/operation-skills", Set.of(query, read, source, edit, "personnel:employee:skillDelete"));
        verifyGrants(routes, "GET " + path + "/{id}/operation-skills/export", Set.of(query, read, source, "personnel:employee:export"));
        verifyGrants(routes, "GET " + path + "/{id}/row-fields/export", Set.of(query, read, source, "personnel:employee:export"));
        verifyGrants(routes, "POST " + path + "/{id}/row-fields/import", Set.of(query, read, source, edit,
                "personnel:employee:skillUpdate", "personnel:employee:import"));
        // 工作簿模板应指向实际员工分组，不能沿用其他资源的 lines。
        var sheet = operation(docs, "POST " + path + "/{id}/row-fields/import");
        assertTrue(sheet.get("parameters").toString().contains("operationSkills"));
        assertTrue(sheet.get("description").toString().contains("GET /openapi/process/operation/options"));
        // 零分是有值的评定。
        var body = (Map<?, ?>) ((Map<?, ?>) operation(docs, "POST " + path + "/operation-skills").get("x-request-example")).get("body");
        assertEquals("0", ((Map<?, ?>) ((List<?>) body.get("operationSkills")).getFirst()).get("operationLevel").toString());
    }

    /** 计时工单的财核、撤销和工资选单不能借普通查询权限调用。 */
    private void verifyWorkHours(OpenRoutes routes) {
        String path = "/openapi/workpay/hours";
        String prefix = "workpay:hours:";
        String query = prefix + "query";
        verifyGrants(routes, "GET " + path + "/page", Set.of(query));
        verifyGrants(routes, "GET " + path + "/{id}", Set.of(query));
        verifyGrants(routes, "GET " + path + "/exports", Set.of(query, prefix + "export"));
        verifyGrants(routes, "GET " + path + "/payable", Set.of(query, prefix + "pay", "workpay:sheet:query"));
        verifyGrants(routes, "POST " + path, Set.of(query, prefix + "add"));
        verifyGrants(routes, "PUT " + path, Set.of(query, prefix + "update"));
        for (String action : List.of("approve", "revoke", "finance", "unfinance", "void")) {
            verifyGrants(routes, "PUT " + path + "/" + action, Set.of(query, prefix + action));
        }
        verifyGrants(routes, "GET /openapi/pageFields/workHours/extensions", Set.of(query));
        // 明确提供的正加班示例应与时段相符，发薪选单仍只投影工资必需资料。
        var body = OpenExamples.select("POST " + path).get("body");
        assertTrue(body instanceof Map<?, ?> input && "1".equals(input.get("regularHours"))
                && "0.5".equals(input.get("overtimeHours")) && "10:00".equals(input.get("startTime"))
                && "11:30".equals(input.get("endTime")));
        var payable = OpenExamples.select("GET " + path + "/payable").get("data").toString();
        assertFalse(payable.contains("regularHours") || payable.contains("overtimeHours"));
    }

    /** 核对方案各动作与机台目录，禁止通过扩展字段通用写口绕开来源、审批或派工校验。 */
    private void verifyWorkstations(OpenRoutes routes) {
        String plan = "/openapi/workstation/plan";
        String query = "workstation:plan:query";
        String equipment = "/openapi/workstation/equipment";
        String devices = "workstation:equipment:query";
        for (String page : List.of("/page", "/{id}")) {
            verifyGrants(routes, "GET " + plan + page, Set.of(query));
            verifyGrants(routes, "GET " + equipment + page, Set.of(devices));
        }
        verifyGrants(routes, "GET " + plan + "/options", Set.of(query));
        verifyGrants(routes, "GET " + plan + "/operations", Set.of(query));
        verifyGrants(routes, "GET " + plan + "/exports", Set.of(query, "workstation:plan:export"));
        verifyGrants(routes, "GET " + plan + "/{id}/lines/exports", Set.of(query, "workstation:plan:export"));
        verifyGrants(routes, "GET " + plan + "/{id}/row-fields/export", Set.of(query, "workstation:plan:export"));
        verifyGrants(routes, "POST " + plan + "/{id}/row-fields/import",
                Set.of(query, "workstation:plan:import", "workstation:plan:update"));
        verifyGrants(routes, "POST " + plan, Set.of(query, "workstation:plan:add"));
        verifyGrants(routes, "PUT " + plan, Set.of(query, "workstation:plan:update"));
        verifyGrants(routes, "PUT " + plan + "/approval", Set.of(query, "workstation:plan:approve"));
        verifyGrants(routes, "PUT " + plan + "/revocation", Set.of(query, "workstation:plan:unapprove"));
        verifyGrants(routes, "PUT " + plan + "/cancellation", Set.of(query, "workstation:plan:void"));
        var copy = Set.of(query, "workstation:plan:add", "workstation:plan:copy");
        verifyGrants(routes, "GET " + plan + "/copies/preview", Set.of(query, "workstation:plan:copy"));
        verifyGrants(routes, "PUT " + plan + "/copies", Set.of(query, "workstation:plan:update", "workstation:plan:copy"));
        verifyGrants(routes, "POST " + plan + "/copies", copy);
        var dispatch = Set.of(query, "workstation:plan:dispatch", "dispatch:job:query", "dispatch:job:add");
        verifyGrants(routes, "GET " + plan + "/dispatch-lines", dispatch);
        verifyGrants(routes, "POST " + plan + "/dispatches", dispatch);
        verifyGrants(routes, "GET " + plan + "/dispatches/{id}", Set.of(query, "dispatch:job:query"));
        verifyGrants(routes, "GET " + equipment + "/exports", Set.of(devices, "workstation:equipment:export"));
        verifyGrants(routes, "POST " + equipment, Set.of(devices, "workstation:equipment:add"));
        verifyGrants(routes, "PUT " + equipment, Set.of(devices, "workstation:equipment:update"));
        verifyGrants(routes, "DELETE " + equipment, Set.of(devices, "workstation:equipment:delete"));
        verifyGrants(routes, "GET /openapi/pageFields/workstationPlan/extensions", Set.of(query));
        verifyGrants(routes, "GET /openapi/pageFields/workstationEquipment/extensions", Set.of(devices));
        assertFalse(routes.catalog().stream().anyMatch(route -> route.key().startsWith("PUT /openapi/pageFields/workstation")
                && route.key().endsWith("/values")));
    }

    /** 核对来料工序八项业务操作 -> 单独启停授权 -> 只允许在原档事务内写入扩展值。 */
    private void verifyProcessIncoming(OpenRoutes routes) {
        // 公共查询是所有档案写操作的最小前置。
        String path = "/openapi/process/incoming";
        String query = "process:incoming:query";
        verifyGrants(routes, "GET " + path + "/page", Set.of(query));
        verifyGrants(routes, "GET " + path + "/{id}", Set.of(query));
        verifyGrants(routes, "GET " + path + "/options", Set.of(query));
        verifyGrants(routes, "GET " + path + "/exports", Set.of(query, "process:incoming:export"));
        verifyGrants(routes, "POST " + path, Set.of(query, "process:incoming:add"));
        verifyGrants(routes, "PUT " + path, Set.of(query, "process:incoming:update"));
        verifyGrants(routes, "PUT " + path + "/availability", Set.of(query, "process:incoming:availability"));
        verifyGrants(routes, "DELETE " + path, Set.of(query, "process:incoming:delete"));
        // 原档只读扩展结构和关联查询按档案权限开放，不提供绕过版本的通用写入口。
        verifyGrants(routes, "GET /openapi/pageFields/processIncoming/extensions", Set.of(query));
        assertFalse(routes.catalog().stream().anyMatch(route ->
                route.key().equals("PUT /openapi/pageFields/processIncoming/values")));
    }

    /** 职务等级和业务员工关联分权，选项不提供薪资，变更示例不接受员工薪资输入。 */
    private void verifyPersonnelGrade(OpenRoutes routes, OpenSpecification docs) {
        String grade = "/openapi/personnel/grade";
        String source = "personnel:grade:query";
        for (var suffix : List.of("/page", "/{id}", "/options")) {
            verifyGrants(routes, "GET " + grade + suffix, Set.of(source));
        }
        verifyGrants(routes, "GET " + grade + "/{id}/salary", Set.of(source, "personnel:grade:salary"));
        verifyGrants(routes, "GET " + grade + "/exports", Set.of(source, "personnel:grade:export"));
        verifyGrants(routes, "POST " + grade, Set.of(source, "personnel:grade:add"));
        verifyGrants(routes, "PUT " + grade, Set.of(source, "personnel:grade:update"));
        verifyGrants(routes, "PUT " + grade + "/availability", Set.of(source, "personnel:grade:availability"));
        verifyGrants(routes, "DELETE " + grade, Set.of(source, "personnel:grade:delete"));
        verifyGrants(routes, "GET /openapi/pageFields/personnelGrade/extensions", Set.of(source));
        assertFalse(routes.catalog().stream().anyMatch(route ->
                route.key().equals("PUT /openapi/pageFields/personnelGrade/values")));
        var path = "/openapi/business/personnel/employees";
        String query = "personnel:employee:query";
        String read = "personnel:employee:gradeQuery";
        String edit = "personnel:employee:update";
        verifyGrants(routes, "GET " + path + "/{id}/grades", Set.of(query, read, source));
        verifyGrants(routes, "GET " + path + "/{id}/grades/export", Set.of(query, read, source, "personnel:employee:gradeExport"));
        verifyGrants(routes, "POST " + path + "/grades", Set.of(query, read, source, edit, "personnel:employee:gradeAssign"));
        verifyGrants(routes, "DELETE " + path + "/grades", Set.of(query, read, source, edit, "personnel:employee:gradeRelease"));
        var sample = operation(docs, "GET " + grade + "/options");
        assertFalse(sample.get("x-request-example").toString().contains("salary"));
        var assign = operation(docs, "POST " + path + "/grades");
        assertTrue(assign.get("description").toString().contains("GET /openapi/personnel/grade/{id}/salary"));
        var body = (Map<?, ?>) ((Map<?, ?>) assign.get("x-request-example")).get("body");
        assertEquals(Set.of("employeeId", "version", "gradeId", "gradeVersion", "gradeDate"), body.keySet());
    }
}
