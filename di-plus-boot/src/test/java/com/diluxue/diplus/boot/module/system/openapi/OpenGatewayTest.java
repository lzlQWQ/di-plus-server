package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeViewTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.Endpoint;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.FieldRules;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.Scope;
import com.diluxue.diplus.boot.module.system.openapi.dao.OpenEndpointDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentMatchers;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.method.HandlerMethod;
import java.sql.ResultSet;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.WAREHOUSE_OPERATE;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.WAREHOUSE_QUERY;
import static org.mockito.Mockito.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind.*;

class OpenGatewayTest {
    /** 模拟当前路径或历史授权键，无配置时沿用应用账号的字段权限。 */
    private static Endpoint endpoint(String key) {
        var row = new Endpoint();
        row.setRoute(key);
        return row;
    }

    /**
     * 校验供应商管理、原档案接口都拒绝越权代办。
     * 执行流程：构造应用请求和实际网关 -> 模拟限速、重号、缺授权或代办名单 ->
     * 被拒时确认未绑定身份，放行时核对最终执行人及模式。
     * @param scenario 指定请求的唯一异常条件或成功场景
     * @param status 预期 HTTP 状态
     * @param outcome 错误标识或成功执行模式
     * @throws Exception 模拟请求执行失败
     */
    @ParameterizedTest
    @CsvSource({"quota,429,RATE_LIMIT", "duplicate,409,DUPLICATE_REQUEST", "denied,403,ENDPOINT_DENIED",
            "unlisted,403,DELEGATE_DENIED", "listed,200,delegated", "legacy,403,DELEGATE_DENIED",
            "absent,200,application", "self,403,DELEGATE_DENIED", "invalid,400,INVALID_ACTOR",
            "external,200,application"})
    void supplierDelegationRequiresAnExplicitGrant(String scenario, int status, String outcome) throws Exception {
        // 同一未授权员工请求普通供应商档案或选商查询时，一律拒绝。
        boolean legacy = scenario.equals("legacy");
        // 外部已办记录自行管理来源版本，即使不带来源头也要求严格校验字段。
        boolean external = scenario.equals("external");
        String verb = external ? "PUT" : "GET";
        String path = external ? "/openapi/external-record/quality" :
                legacy ? "/openapi/partner/supplier/page" : "/openapi/srm/selection/candidates";
        verifyRoute("http", verb, path, external ? "system:externalRecord:edit" :
                legacy ? "partner:supplier:query" : "srm:selection:select", scenario, status, outcome);
    }

    /** 远程 HTTP 和 HTTPS 调用均按开放平台授权，检查密钥、启用状态、代办、请求号和限速。 */
    @ParameterizedTest
    @CsvSource({"allowed,200,application", "disabled,401,INVALID_APP",
            "listed,403,ENDPOINT_DENIED", "denied,403,ENDPOINT_DENIED", "duplicate,409,DUPLICATE_REQUEST",
            "quota,429,RATE_LIMIT", "missingKey,401,INVALID_APP"})
    void archiveSyncUsesOpenPlatformGrants(String scenario, int status, String outcome) throws Exception {
        for (String scheme : List.of("http", "https")) {
            verifyRoute(scheme, "GET", "/openapi/archive-sync/receipt", "customer:archive:query", scenario, status, outcome);
            verifyRoute(scheme, "POST", "/openapi/archive-sync/apply", "customer:archive:query", scenario, status, outcome);
        }
    }

    /**
     * 检查款号下单许可必须由读写应用分别申请。
     * 执行流程：模拟两个独立 PUT 路径 -> 分别核验未授权、只读、重号及限速拒绝 ->
     * 未授权代办人拒绝，名单内代办及专用账号放行时核对执行身份。
     *
     * @param scenario 本轮模拟的应用权限或网关限制
     * @param status HTTP 预期状态
     * @param outcome 预期错误标识或执行身份
     * @throws Exception 模拟请求经过网关时发生异常
     */
    @ParameterizedTest
    @CsvSource({"denied,403,ENDPOINT_DENIED", "readOnly,403,ENDPOINT_DENIED", "duplicate,409,DUPLICATE_REQUEST",
            "quota,429,RATE_LIMIT", "unlisted,403,DELEGATE_DENIED", "listed,200,delegated", "absent,200,application"})
    void orderAllowanceRoutesRequireExplicitWriteAccess(String scenario, int status, String outcome) throws Exception {
        // 复用真实网关的授权和防重流程，业务查询与动作权限交集另由 OpenCatalogTest 验证。
        verifyRoute("https", "PUT", "/openapi/product/item/order-allowances", "product:item:allowOrder", scenario, status, outcome);
        // 撤销另用独立授权键，不能沿用允许下单的接口授权。
        verifyRoute("https", "PUT", "/openapi/product/item/order-cancellations", "product:item:cancelOrder", scenario, status, outcome);
    }

    /** 只读应用即使获授两个同步接口，也只能查询回执。 */
    @Test
    void readOnlySyncApplicationCannotApplyChanges() throws Exception {
        verifyRoute("http", "GET", "/openapi/archive-sync/receipt", "customer:archive:query", "readOnly", 200, "application");
        verifyRoute("http", "POST", "/openapi/archive-sync/apply", "customer:archive:query", "readOnly", 403, "ENDPOINT_DENIED");
    }

    /** 模拟应用登记和授权，调用真实网关并检查最终执行身份。 */
    private void verifyRoute(String scheme, String method, String path, String permission, String scenario, int status, String outcome) throws Exception {
        var route = new OpenRoutes.Route(method + " " + path, "测试", "操作", List.of(permission), false);
        // 每个用例使用一次性凭据，不读取本机或数据库密钥。
        var secret = OpenGateway.secret();
        // 通过网关正常解析请求头，显式指定第三个账号为代办人。
        var request = new MockHttpServletRequest(method, path);
        boolean delegated = route.isArchiveSync() ? scenario.equals("listed")
                : !scenario.equals("absent") && !scenario.equals("external");
        request.setRemoteAddr("192.0.2.10");
        request.setScheme(scheme);
        request.setSecure("https".equals(scheme));
        request.addHeader("X-App-Id", "srm-test");
        if (!scenario.equals("missingKey")) {
            request.addHeader("X-App-Key", secret);
        }
        request.addHeader("X-Request-Id", "srm-request");
        if (delegated) {
            request.addHeader("X-Act-As", scenario.equals("self") ? "2" : scenario.equals("invalid") ? "0" : "3");
        }
        // HTTP 响应用于核对错误码及实际身份。
        var response = new MockHttpServletResponse();
        // 应用 1 使用专用账号 2，模拟持久层返回已启用的应用。
        var row = mock(ResultSet.class);
        when(row.getLong(1)).thenReturn(1L);
        when(row.getLong(2)).thenReturn(2L);
        when(row.getBytes(3)).thenReturn(OpenGateway.hash(secret));
        when(row.getBoolean(4)).thenReturn(!scenario.equals("disabled"));
        when(row.getString(7)).thenReturn("GET".equals(method) || scenario.equals("readOnly") ? "READ" : "WRITE");
        // 使用网关实际的结果转换逻辑，限制授权查询必须匹配当前路径或其历史键。
        var db = mock(JdbcTemplate.class);
        when(db.query(contains("FROM open_app"), ArgumentMatchers.<RowMapper<Object>>any(), eq("srm-test")))
                .thenAnswer(call -> List.of(call.<RowMapper<Object>>getArgument(1).mapRow(row, 0)));
        var endpoints = mock(OpenEndpointDao.class);
        String oldKey = route.key().replace(" /openapi/", " /admin/");
        when(endpoints.findRoute(1L, route.key(), oldKey))
                .thenReturn(scenario.equals("denied") ? List.of() : List.of(endpoint(oldKey)));
        // 仅明确授权用例命中代办人员名单。
        when(db.queryForObject(contains("FROM open_delegate"), eq(Integer.class), eq(1L), eq(3L)))
                .thenReturn(scenario.equals("listed") ? 1 : 0);
        // 模拟请求号唯一索引冲突，确保不触发代办绑定。
        if (scenario.equals("duplicate")) {
            when(db.update(contains("INSERT INTO open_request"), eq(1L), eq("srm-request")))
                    .thenThrow(new DuplicateKeyException("duplicate"));
        }
        // 只在配额用例中拒绝扣减。
        var tx = mock(TransactionTemplate.class);
        when(tx.<Boolean>execute(any())).thenReturn(!scenario.equals("quota"));
        // MVC 处理器只提供已登记的授权键，不执行实际业务。
        var handler = mock(HandlerMethod.class);
        // 固定匹配的路由，保证不同场景只改变授权数据。
        var routes = mock(OpenRoutes.class);
        when(routes.resolve(request, handler)).thenReturn(route);
        // 观察业务身份绑定的账号，不能在拒绝后再换用专用账号。
        var identity = mock(OpenIdentity.class);
        // 无论是否代办、是否使用来源头，应用绑定成功即可识别严格的字段校验范围。
        when(identity.bind(eq(2L), anyLong(), eq(route), any())).thenAnswer(call -> {
            RequestUtil.setOpenAccount(2L);
            return new AdminRequestUser();
        });
        // 实际执行网关过滤和授权，检查外部可见的状态与拒绝原因。
        var gateway = new OpenGateway(db, tx, routes, identity, endpoints, null);
        try {
            // 将实际过滤器与业务授权入口串在同一次请求。
            gateway.doFilterInternal(request, response, (req, res) -> {
                assertEquals(status == 200, gateway.authorize(request, response, handler));
                assertEquals(status == 200, RequestUtil.getOpenAccount() != null);
            });
        } finally {
            // 清理成功分支注入的下游接口授权回调。
            RequestUtil.remove();
        }
        assertEquals(status, response.getStatus());
        if (status == 200) {
            // 只有未指定代办身份才按应用账号执行。
            assertEquals(outcome, response.getHeader("X-Execution-Mode"));
            verify(identity).bind(eq(2L), eq(delegated ? 3L : 2L), eq(route), any());
        } else {
            // 被拒绝的请求没有绑定任何业务身份。
            assertTrue(response.getContentAsString().contains(outcome));
            verifyNoInteractions(identity);
        }
    }

    /**
     * 执行流程：模拟有效读写应用 -> 命中已登记的新动作但没有应用授权 -> 验证在绑定业务身份前拒绝。
     * @throws Exception 请求过滤或模拟应用读取失败
     */
    @Test
    void registeredRecheckStillRequiresExplicitEndpointGrant() throws Exception {
        // 请求只使用临时生成的测试密钥，不依赖已存在的应用或数据库。
        var key = OpenGateway.secret();
        var request = new MockHttpServletRequest("POST", "/openapi/quality/finished/rechecks");
        request.setSecure(true);
        request.addHeader("X-App-Id", "test-app");
        request.addHeader("X-App-Key", key);
        request.addHeader("X-Request-Id", "test-recheck-01");
        var response = new MockHttpServletResponse();
        // 正确认证、允许写入且余量充足，唯一缺少的是操作授权。
        var result = mock(ResultSet.class);
        when(result.getLong(1)).thenReturn(1L);
        when(result.getLong(2)).thenReturn(2L);
        when(result.getBytes(3)).thenReturn(OpenGateway.hash(key));
        when(result.getBoolean(4)).thenReturn(true);
        when(result.getInt(6)).thenReturn(100);
        when(result.getString(7)).thenReturn("WRITE");
        var db = mock(JdbcTemplate.class);
        when(db.query(contains("FROM open_app"), ArgumentMatchers.<RowMapper<Object>>any(), eq("test-app"))).thenAnswer(call ->
                List.of(call.<RowMapper<Object>>getArgument(1).mapRow(result, 0)));
        var tx = mock(TransactionTemplate.class);
        when(tx.<Boolean>execute(any())).thenReturn(true);
        var handler = mock(HandlerMethod.class);
        var routes = mock(OpenRoutes.class);
        var route = new OpenRoutes.Route("POST /openapi/quality/finished/rechecks", "成品检验单", "复检",
                List.of("quality:finished:query", "quality:finished:recheck"), false);
        when(routes.resolve(request, handler)).thenReturn(route);
        var endpoints = mock(OpenEndpointDao.class);
        when(endpoints.findRoute(1L, route.key(), "POST /admin/quality/finished/rechecks")).thenReturn(List.of());
        // 未授权路径不能进入角色鉴权或业务处理。
        var identity = mock(OpenIdentity.class);
        var gateway = new OpenGateway(db, tx, routes, identity, endpoints, null);
        gateway.doFilterInternal(request, response, (req, res) -> assertFalse(gateway.authorize(request, response, handler)));
        assertEquals(403, response.getStatus());
        assertTrue(response.getContentAsString().contains("ENDPOINT_DENIED"));
        verifyNoInteractions(identity);
    }

    /**
     * 执行流程：仅授权来源审核 -> 检查自动制单目标白名单、代办权限交集及会话代次 -> 清理请求。
     * @throws Exception 模拟请求或处理器异常
     */
    @Test
    void downstreamOperationsRequireTheirOwnGrants() throws Exception {
        var request = new MockHttpServletRequest("PUT", "/openapi/order/production-order/approve");
        request.setSecure(true);
        var key = OpenGateway.secret();
        request.addHeader("X-App-Id", "test-suit");
        request.addHeader("X-App-Key", key);
        request.addHeader("X-Request-Id", "test-approval-01");
        var response = new MockHttpServletResponse();
        // 使用真实网关，隔离应用、账号和请求配额的持久层。
        var result = mock(ResultSet.class);
        when(result.getLong(1)).thenReturn(1L);
        when(result.getLong(2)).thenReturn(2L);
        when(result.getBytes(3)).thenReturn(OpenGateway.hash(key));
        when(result.getBoolean(4)).thenReturn(true);
        when(result.getInt(6)).thenReturn(100);
        when(result.getString(7)).thenReturn("WRITE");
        var db = mock(JdbcTemplate.class);
        when(db.query(contains("FROM open_app"), ArgumentMatchers.<RowMapper<Object>>any(), eq("test-suit"))).thenAnswer(call ->
                List.of(call.<RowMapper<Object>>getArgument(1).mapRow(result, 0)));
        var tx = mock(TransactionTemplate.class);
        when(tx.<Boolean>execute(any())).thenReturn(true);
        var handler = mock(HandlerMethod.class);
        var routes = mock(OpenRoutes.class);
        var source = new OpenRoutes.Route("PUT /openapi/order/production-order/approve", "生产订单", "审核",
                List.of("order:productionorder:approve"), false);
        var target = new OpenRoutes.Route("POST /openapi/mps/order/suit", "生产制单", "拆单",
                List.of("mps:order:add", "mps:order:transfer"), false);
        when(routes.resolve(request, handler)).thenReturn(source);
        when(routes.binding(target.key())).thenReturn(new OpenRoutes.Binding(target, handler));
        var endpoints = mock(OpenEndpointDao.class);
        when(endpoints.findRoute(1L, source.key(), "PUT /admin/order/production-order/approve"))
                .thenReturn(List.of(endpoint(source.key())));
        var downstream = endpoint(target.key());
        downstream.setFieldRules(new FieldRules(List.of(new Scope("mpsOrder", List.of("number"), List.of()))));
        when(endpoints.findRoute(1L, target.key(), "POST /admin/mps/order/suit"))
                .thenReturn(List.of()).thenReturn(List.of(downstream));
        var gateway = new OpenGateway(db, tx, routes, mock(OpenIdentity.class), endpoints, null);
        var rights = new UserPermission();
        rights.setFieldPermissions(List.of(new UserPermission.FieldGrant("mpsOrder", "number", true, true),
                new UserPermission.FieldGrant("mpsOrder", "cost", true, true)));
        var session = mock(Runnable.class);
        try {
            // 开放身份没有网关绑定时同样拒绝，管理端沿用业务权限检查。
            RequestUtil.requireOpenRoute(target.key());
            RequestUtil.setOpenAccount(2L);
            assertThrows(BusinessException.class, () -> RequestUtil.requireOpenRoute(target.key()));
            RequestUtil.setPermissionSource(() -> rights);
            RequestUtil.setSessionVerifier(session);
            gateway.doFilterInternal(request, response, (req, res) -> {
                assertTrue(gateway.authorize(request, response, handler));
                // 只有新增，缺转单，不能调用。
                rights.setPermissionList(List.of("mps:order:add"));
                assertThrows(BusinessException.class, () -> RequestUtil.requireOpenRoute(target.key()));
                // 功能授权齐全还需单独授权目标接口。
                rights.setPermissionList(target.permissions());
                assertThrows(BusinessException.class, () -> RequestUtil.requireOpenRoute(target.key()));
                assertDoesNotThrow(() -> RequestUtil.requireOpenRoute(target.key()));
                // 下游白名单同样参与交集，不能改款号或读取成本，也不能污染原授权。
                assertEquals(List.of(new UserPermission.FieldGrant("mpsOrder", "number", true, false)),
                        RequestUtil.getUserPermission().getFieldPermissions());
                assertEquals(2, rights.getFieldPermissions().size());
                verify(session, times(3)).run();
                doThrow(new BusinessException("权限已变化")).when(session).run();
                assertThrows(BusinessException.class, () -> RequestUtil.requireOpenRoute(target.key()));
            });
            // 线程复用时不得保留上一个请求的授权回调。
            RequestUtil.remove();
            RequestUtil.setOpenAccount(2L);
            assertThrows(BusinessException.class, () -> RequestUtil.requireOpenRoute(target.key()));
        } finally {
            RequestUtil.remove();
        }
    }

    @Test void restrictRequestIdentity() {
        assertFalse(OpenGateway.validId(null));
        assertFalse(OpenGateway.validId("a".repeat(65)));
        assertFalse(OpenGateway.validId("a b"));
        assertTrue(OpenGateway.validId("erp_01.A-2"));
        assertEquals(43,OpenGateway.secret().length());
        assertNotEquals(OpenGateway.secret(),OpenGateway.secret());
    }
    @Test void scopeNeverReassignsApplicationSelf() {
        var own = new ResolvedDataScope(SELF,1L,List.of(),10L);
        var all = new ResolvedDataScope(ALL,2L,List.of());
        assertEquals(NONE,OpenIdentity.intersection(own,all).kind());
        assertEquals(own,OpenIdentity.intersection(all,own));
        var a = new ResolvedDataScope(DEPARTMENTS,1L,List.of(2L,4L));
        var b = new ResolvedDataScope(DEPARTMENTS,2L,List.of(4L,6L));
        assertEquals(List.of(4L),OpenIdentity.intersection(a,b).departmentIds());
    }
    /** 两个账号分别限制仓库时取主键交集；全部权限不能扩大另一侧的范围。 */
    @Test void warehouseScopeIntersectionUsesActorIdentity() {
        // 两边仅共享 20 号仓。
        var app = new ResolvedDataScope(WAREHOUSES,1L,List.of(),null,List.of(10L,20L));
        var actor = new ResolvedDataScope(WAREHOUSES,2L,List.of(),null,List.of(20L,30L));
        var all = new ResolvedDataScope(ALL,2L,List.of());
        assertEquals(new ResolvedDataScope(WAREHOUSES,2L,List.of(),null,List.of(20L)),
                OpenIdentity.intersection(app,actor));
        assertEquals(new ResolvedDataScope(WAREHOUSES,2L,List.of(),null,List.of(10L,20L)),
                OpenIdentity.intersection(app,all));
        assertEquals(actor,OpenIdentity.intersection(new ResolvedDataScope(ALL,1L,List.of()),actor));
        // 双方均有有效授权但仓库完全不重合时，不能返回全库或按部门回退。
        var other = new ResolvedDataScope(WAREHOUSES,2L,List.of(),null,List.of(30L));
        assertEquals(NONE,OpenIdentity.intersection(app,other).kind());
    }

    /** 代办端只获查询，应用端仅获操作：双方可以查询同一仓，但不能写入。 */
    @Test void delegatedWarehouseQueryIncludesOperateButDoesNotGrantWrites() {
        // 隔离账号持久层，使用真实的仓库解析、授权交集及请求权限检查。
        var users = mock(UserService.class);
        var manager = mock(LoginManager.class);
        var redis = mock(RedisService.class);
        var scopes = new DataScopeResolver(users,null);
        var identity = new OpenIdentity(users,manager,redis,scopes);
        var app = UserEntity.builder().id(1L).userUid("open:warehouse").administratorFlag(false)
                .disabledFlag(false).deleted(0).build();
        var actor = UserEntity.builder().id(2L).userUid("employee").administratorFlag(false)
                .disabledFlag(false).deleted(0).build();
        when(users.getById(1L)).thenReturn(app);
        when(users.getById(2L)).thenReturn(actor);
        when(redis.getOrInitLoginGeneration(anyLong())).thenReturn("active");
        // 应用可操作 10、20，员工可查 20、30；只有应用有新增权限。
        var left = grants(WAREHOUSE_OPERATE.getValue(),List.of(10L,20L));
        left.setPermissionList(List.of("basic:warehouse:query","basic:warehouse:add"));
        when(manager.getUserPermission(1L,"active")).thenReturn(left);
        when(manager.getUserPermission(2L,"active")).thenReturn(grants(WAREHOUSE_QUERY.getValue(),List.of(20L,30L)));
        var user = new AdminRequestUser();
        user.setId(2L);
        when(manager.getRequestAdminUser(2L,"active")).thenReturn(user);
        var route = new OpenRoutes.Route("GET /admin/basic/warehouse/tree","仓库档案","查询",List.of("basic:warehouse:query"),false);
        try {
            // 权限交集经过真实绑定写入请求上下文，业务端按同一规则重新解析。
            identity.bind(1L,2L,route,()->{});
            var effective = RequestUtil.getUserPermission();
            assertEquals(List.of(20L),scopes.resolveFor(actor,WAREHOUSE_QUERY,effective).warehouseIds());
            assertEquals(NONE,scopes.resolveFor(actor,WAREHOUSE_OPERATE,effective).kind());
            assertTrue(StpAdminUtil.hasPermission("basic:warehouse:query"));
            assertThrows(BusinessException.class,()->StpAdminUtil.checkPermission("basic:warehouse:add"));
        } finally {
            // 清除应用身份与执行人权限，避免影响网页测试。
            RequestUtil.remove();
        }
    }

    /** 开放代办先交集功能权限，再解析款类。双方部门全可见仍无法合并互斥的款类。 */
    @Test
    void delegatedProductStageUsesCommonCodesAfterScopeFlattening() {
        var users = mock(UserService.class);
        var manager = mock(LoginManager.class);
        var redis = mock(RedisService.class);
        var scopes = new DataScopeResolver(users, null);
        var identity = new OpenIdentity(users, manager, redis, scopes);
        var app = UserEntity.builder().id(1L).userUid("open:items").administratorFlag(false)
                .disabledFlag(false).deleted(0).build();
        var actor = UserEntity.builder().id(2L).userUid("employee").administratorFlag(false)
                .disabledFlag(false).deleted(0).build();
        when(users.getById(1L)).thenReturn(app);
        when(users.getById(2L)).thenReturn(actor);
        when(redis.getOrInitLoginGeneration(anyLong())).thenReturn("valid");
        var type = DataScopeTypeEnum.PRODUCT_ITEM;
        var left = grants(type.getValue(), List.of());
        var right = grants(type.getValue(), List.of());
        var rules = List.of(new UserPermission.ScopeRule(type.getValue(), DataScopeViewTypeEnum.ALL.getValue(), List.of()));
        left.setDataScopeItemList(rules);
        right.setDataScopeItemList(rules);
        String query = "product:item:query";
        String formal = "product:item:queryFormalItem";
        String design = "product:item:queryDesignItem";
        left.setPermissionList(List.of(query, formal, "product:item:editFormalItem"));
        right.setPermissionList(List.of(query, design));
        when(manager.getUserPermission(1L, "valid")).thenReturn(left);
        when(manager.getUserPermission(2L, "valid")).thenReturn(right);
        var user = new AdminRequestUser();
        user.setId(2L);
        when(manager.getRequestAdminUser(2L, "valid")).thenReturn(user);
        var route = new OpenRoutes.Route("GET /admin/product/item/page", "款号档案", "查询", List.of(query), false);
        try {
            identity.bind(1L, 2L, route, () -> {});
            var result = scopes.resolveFor(actor, type, RequestUtil.getUserPermission());
            assertEquals(ALL, result.kind());
            assertEquals(ResolvedDataScope.ProductStage.NONE, result.productStage());
            assertFalse(StpAdminUtil.hasPermission("product:item:editFormalItem"));
            RequestUtil.remove();
            right.setPermissionList(List.of(query, formal, design));
            identity.bind(1L, 2L, route, () -> {});
            assertEquals(ResolvedDataScope.ProductStage.FORMAL,
                    scopes.resolveFor(actor, type, RequestUtil.getUserPermission()).productStage());
        } finally {
            RequestUtil.remove();
        }
    }

    /** 构造仅一条指定仓库规则的有效权限快照。 */
    private UserPermission grants(Integer type,List<Long> ids) {
        // 隔离字段、角色与菜单，不将功能权限当作仓库数据权限。
        var rights = new UserPermission();
        rights.setMenuIdList(List.of());
        rights.setPermissionList(List.of("basic:warehouse:query"));
        rights.setRoleList(List.of());
        rights.setFieldPermissions(List.of());
        rights.setDataScopeItemList(List.of(new UserPermission.ScopeRule(type,4,List.of(),ids)));
        return rights;
    }

    @Test void controllerPermissionsRespectAllAndAny() {
        var all = new OpenRoutes.Route("k","g","t",List.of("a","b"),false);
        assertFalse(all.allowed(List.of("a")));
        assertTrue(all.allowed(List.of("a","b")));
        assertTrue(new OpenRoutes.Route("k","g","t",all.permissions(),true).allowed(List.of("b")));
    }
}
