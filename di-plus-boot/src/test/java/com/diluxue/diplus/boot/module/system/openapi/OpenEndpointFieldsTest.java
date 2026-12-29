package com.diluxue.diplus.boot.module.system.openapi;

import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.domain.UserPermission.FieldGrant;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.openapi.OpenAppService.Grant;
import com.diluxue.diplus.boot.module.system.openapi.OpenAppService.RouteField;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.Endpoint;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.FieldRules;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.OpenApp;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.OpenCall;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.Scope;
import com.diluxue.diplus.boot.module.system.openapi.dao.OpenEndpointDao;
import com.diluxue.diplus.boot.module.system.openapi.domain.dto.query.OpenCallQueryDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 逐接口授权、动态字段、兼容路径及字段过滤验证，持久层隔离。
 *
 * @author Codex
 * @since 2026/12/30
 */
class OpenEndpointFieldsTest {
    private static final String KEY = "PUT /openapi/test";
    private static final String LEGACY = "PUT /admin/test";
    private final FieldAccess access = new FieldAccess(OpenApp.class, OpenCall.class);
    private final OpenEndpointDao dao = mock(OpenEndpointDao.class);
    private final JdbcTemplate db = mock(JdbcTemplate.class);
    private final OpenRoutes routes = mock(OpenRoutes.class);
    private final OpenAppService service = new OpenAppService(null, dao, null, db, access, null, routes);
    private final UserPermission rights = new UserPermission();
    private final List<Endpoint> saved = new ArrayList<>();

    /** 使用非超管授权者，模拟已锁定版本及可变的接口表。 */
    @BeforeEach
    void setUp() {
        var user = new AdminRequestUser();
        user.setAdministratorFlag(false);
        user.setId(9L);
        RequestUtil.setRequestUser(user);
        rights.setPermissionList(List.of("open:app:grant", "open:app:catalog"));
        rights.setFieldPermissions(List.of(new FieldGrant("openApp", "routes", true, true)));
        RequestUtil.setPermissionSource(() -> rights);
        // 使用真实的动态字段目录扩展点，保留新增与修改两种键。
        access.setExtensionDefinitions(() -> List.of(
                new FieldAccess.Definition("openApp", "开放应用", "ext", "扩展", true),
                new FieldAccess.Definition("openApp", "开放应用", "ext_new", "扩展新增", true)));
        when(db.queryForList(contains("FOR UPDATE"), eq(1L))).thenReturn(List.of(Map.of("version", 3)));
        when(routes.catalog()).thenReturn(List.of(new OpenRoutes.Route(KEY, "测试", "修改", List.of("test"), false)));
        when(dao.listByApp(1L)).thenAnswer(call -> List.copyOf(saved));
        when(dao.deleteByApp(1L)).thenAnswer(call -> {
            int size = saved.size();
            saved.clear();
            return size;
        });
        when(dao.insertAll(eq(1L), anyList())).thenAnswer(call -> {
            saved.addAll(call.<List<Endpoint>>getArgument(1));
            return saved.size();
        });
    }

    /** 清理身份与缓存，保证测试间互不影响。 */
    @AfterEach
    void clean() {
        RequestUtil.remove();
    }

    /** 复核动态目录，兼容只提交路径的旧版，并验证显式解除与取消授权。 */
    @Test
    void saveRoundTripPreservesLimitsWhenOldClientOmitsRules() {
        assertEquals(1, service.fieldCatalog("openApp", "EXT_NEW").size());
        assertEquals(List.of(), service.grants(1L).get("routeFields"));
        RouteField rule = new RouteField(KEY, "openApp", List.of("ext_new", "name"), List.of("ext_new"));
        service.assign(1, new Grant(3, null, List.of(KEY), null, List.of(rule)));
        assertEquals(List.of(rule), service.grants(1).get("routeFields"));
        // 模拟历史接口键，旧客户端只更新接口清单。
        saved.getFirst().setRoute(LEGACY);
        service.assign(1, new Grant(3, null, List.of(KEY), null, null));
        assertEquals(List.of(rule), service.grants(1).get("routeFields"));
        // 仅修改字段限制，保持原路径授权。
        service.assign(1, new Grant(3, null, null, null, List.of()));
        assertNull(saved.getFirst().getFieldRules());
        service.assign(1, new Grant(3, null, null, null, List.of(rule)));
        service.assign(1, new Grant(3, null, List.of(), null, null));
        assertTrue(saved.isEmpty());
    }

    /** 未授权路径、只读、未知、重复、非法子集及版本冲突在写库前拒绝。 */
    @Test
    void invalidRulesNeverReplaceExistingGrants() {
        RouteField valid = new RouteField(KEY, "openApp", List.of(), List.of());
        for (RouteField bad : List.of(
                new RouteField(LEGACY, "openApp", List.of(), List.of()),
                new RouteField(KEY, "unknown", List.of(), List.of()),
                new RouteField(KEY, "openApp", List.of("missing"), List.of()),
                new RouteField(KEY, "openApp", List.of("name"), List.of("name")),
                new RouteField(KEY, "openApp", List.of("rpm", "rpm"), List.of()),
                new RouteField(KEY, "openApp", List.of(), List.of("rpm")),
                new RouteField(KEY, "openApp", null, null))) {
            assertThrows(BusinessException.class, () ->
                    service.assign(1, new Grant(3, null, List.of(KEY), null, List.of(bad))));
        }
        assertThrows(BusinessException.class, () ->
                service.assign(1, new Grant(3, null, List.of(KEY), null, List.of(valid, valid))));
        assertThrows(BusinessException.class, () ->
                service.assign(1, new Grant(2, null, List.of(KEY), null, List.of(valid))));
        rights.setFieldPermissions(List.of(new FieldGrant("openApp", "routes", true, false)));
        assertThrows(BusinessException.class, () ->
                service.assign(1, new Grant(3, null, List.of(KEY), null, List.of(valid))));
        rights.setPermissionList(List.of("open:app:grant"));
        assertFalse(service.grants(1).containsKey("routeFields"));
        assertThrows(BusinessException.class, () -> service.fieldCatalog("", ""));
        verify(dao, never()).deleteByApp(anyLong());
    }

    /** 合并新旧两个键，验证扩展新增、只读、原账号缺权、继承以及拒绝空规则。 */
    @Test
    void currentAndLegacyRulesCanOnlyNarrowCallerRights() {
        rights.setFieldPermissions(List.of(new FieldGrant("openApp", "routes", true, true),
                new FieldGrant("openApp", "ext", true, true), new FieldGrant("openApp", "ext_new", true, false),
                new FieldGrant("openCall", "code", true, false)));
        var legacy = endpoint(LEGACY, new Scope("openApp", List.of("ext", "ext_new", "rpm"), List.of("ext_new", "rpm")));
        var current = endpoint(KEY, new Scope("openApp", List.of("routes", "ext_new", "rpm"), List.of("ext_new", "rpm")));
        OpenIdentity.restrict(KEY, List.of(current, legacy));
        assertFalse(access.canView("openApp", "ext"));
        assertFalse(access.canView("openApp", "routes"));
        assertTrue(access.canView("openApp", "ext_new"));
        assertFalse(access.canEdit("openApp", "ext_new"));
        assertFalse(access.canView("openApp", "rpm"));
        assertTrue(access.canView("openCall", "code"));
        OpenIdentity.restrict(KEY, List.of(endpoint(KEY, new Scope("openApp", List.of(), List.of()))));
        assertFalse(access.canView("openApp", "ext_new"));
        assertEquals(4, rights.getFieldPermissions().size());
        // 已配置的 JSON 异常时，不可退回账号继承。
        current.setFieldRules(null);
        assertThrows(BusinessException.class, () -> OpenIdentity.restrict(KEY, List.of(current)));
    }

    /** 走通生产权限引擎，表头筛选和响应输出不泄露收窄后的字段。 */
    @Test
    void filtersAndSerializationUseEndpointRights() {
        rights.setFieldPermissions(List.of(new FieldGrant("openCall", "requestId", true, false),
                new FieldGrant("openCall", "code", true, false)));
        try (var ignored = access.activate()) {
            var query = new OpenCallQueryDTO();
            var filter = new PageParam.HeaderFilter();
            filter.setField("code");
            filter.setValue("PENDING");
            query.setHeaderFilters(List.of(filter));
            assertDoesNotThrow(() -> PageUtil.validateHeaders(query));
            OpenIdentity.restrict(KEY, List.of(endpoint(KEY, new Scope("openCall", List.of("requestId"), List.of()))));
            assertThrows(BusinessException.class, () -> PageUtil.validateHeaders(query));
            var row = new OpenCall();
            row.setRequestId("demo");
            row.setCode("PENDING");
            var result = new ObjectMapper().registerModule(access.jacksonModule()).valueToTree(row);
            assertEquals("demo", result.path("requestId").asText());
            assertFalse(result.has("code"));
        }
    }

    /** 加载真实映射，验证读写两端均能还原带空数组的 JSON 根对象。 */
    @Test
    void mapperPreservesTypedJson() throws IOException {
        Configuration config = new Configuration();
        String resource = "mapper/system/openapi/OpenEndpointDao.xml";
        try (var stream = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(stream, config, resource, config.getSqlFragments()).parse();
        }
        var row = endpoint(KEY, new Scope("openApp", List.of("ext"), List.of()));
        String namespace = OpenEndpointDao.class.getName();
        var bound = config.getMappedStatement(namespace + ".insertAll").getBoundSql(Map.of("appId", 1L, "rows", List.of(row)));
        var writer = (JacksonTypeHandler) bound.getParameterMappings().get(2).getTypeHandler();
        var mapping = config.getMappedStatement(namespace + ".findRoute").getResultMaps().getFirst()
                .getResultMappings().stream().filter(m -> "fieldRules".equals(m.getProperty())).findFirst().orElseThrow();
        var reader = (JacksonTypeHandler) mapping.getTypeHandler();
        assertEquals(row.getFieldRules(), reader.parse(writer.toJson(row.getFieldRules())));
    }

    /** 按持久层结果映射构造单一接口的限制。 */
    private static Endpoint endpoint(String key, Scope scope) {
        Endpoint result = new Endpoint();
        result.setRoute(key);
        result.setConfigured(true);
        result.setFieldRules(new FieldRules(List.of(scope)));
        return result;
    }
}
