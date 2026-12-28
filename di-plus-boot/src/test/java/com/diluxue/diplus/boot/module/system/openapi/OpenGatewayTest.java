package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.redis.RedisService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.login.manager.LoginManager;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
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
        when(db.queryForObject(contains("FROM open_endpoint"), eq(Integer.class), eq(1L), eq(route.key()),
                eq("POST /admin/quality/finished/rechecks"))).thenReturn(0);
        // 未授权路径不能进入角色鉴权或业务处理。
        var identity = mock(OpenIdentity.class);
        var gateway = new OpenGateway(db, tx, routes, identity);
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
        when(db.queryForObject(contains("FROM open_endpoint"), eq(Integer.class), eq(1L), eq(source.key()),
                eq("PUT /admin/order/production-order/approve"))).thenReturn(1);
        when(db.queryForObject(contains("FROM open_endpoint"), eq(Integer.class), eq(1L), eq(target.key()),
                eq("POST /admin/mps/order/suit"))).thenReturn(0, 1);
        var gateway = new OpenGateway(db, tx, routes, mock(OpenIdentity.class));
        var rights = new UserPermission();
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
