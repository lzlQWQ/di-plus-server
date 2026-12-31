package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.basic.location.service.BasicLocationService;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.BasicWarehouseService;
import com.diluxue.diplus.boot.module.business.material.development.service.DevelopmentService;
import com.diluxue.diplus.boot.module.business.finance.controller.admin.FinanceController;
import com.diluxue.diplus.boot.module.business.finance.voucher.controller.admin.VoucherController;
import com.diluxue.diplus.boot.module.business.mps.controller.admin.MpsSampleController;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleAddDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsSampleUpdateDTO;
import com.diluxue.diplus.boot.module.business.mps.service.MpsSampleService;
import com.diluxue.diplus.boot.module.business.pieces.controller.admin.PieceController;
import com.diluxue.diplus.boot.module.business.product.item.controller.admin.ProductItemController;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.srm.profile.controller.admin.ProfileController;
import com.diluxue.diplus.boot.module.business.stock.incoming.controller.admin.IncomingController;
import com.diluxue.diplus.boot.module.business.supply.controller.admin.SupplyController;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.login.domain.AdminRequestUser;
import com.diluxue.diplus.boot.module.system.openapi.OpenSourceAspect.Source;
import com.diluxue.diplus.boot.module.system.openapi.dao.OpenSourceDao;
import com.diluxue.diplus.boot.module.system.openapi.dao.OpenSourceDao.Binding;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.util.ContentCachingRequestWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 使用实际款号控制器的 Spring 代理验证来源绑定，与数据库和开放账号隔离。
 *
 * @author Codex
 * @since 2026/12/30
 */
class OpenSourceAspectTest {
    private static final String PATH = "/openapi/product/item";
    private final OpenSourceDao dao = mock(OpenSourceDao.class);
    private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
    private final ProductItemService service = mock(ProductItemService.class);
    private final ProductItemController target = new ProductItemController(service, null);
    private final BasicWarehouseService warehouse = mock(BasicWarehouseService.class);
    private final BasicLocationService location = mock(BasicLocationService.class);
    private final DevelopmentService development = mock(DevelopmentService.class);
    private final MpsSampleService samples = mock(MpsSampleService.class);
    private final OpenSourceAspect aspect = new OpenSourceAspect(dao, mock(SnowflakeIdGenerator.class), manager,
            warehouse, location, development, samples);
    private ProductItemController controller;
    private SimpleTransactionStatus status;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        var user = new AdminRequestUser();
        user.setId(9L);
        RequestUtil.setRequestUser(user);
        RequestUtil.setOpenAccount(7L);
        ReflectionTestUtils.setField(target, "pageDesign", mock(PageDesignService.class));
        var proxy = new AspectJProxyFactory(target);
        proxy.addAspect(aspect);
        controller = proxy.getProxy();
        when(manager.getTransaction(any())).thenAnswer(invocation -> {
            TransactionDefinition settings = invocation.getArgument(0);
            assertEquals(TransactionDefinition.ISOLATION_READ_COMMITTED, settings.getIsolationLevel());
            return status = new SimpleTransactionStatus();
        });
    }

    @AfterEach
    void clear() {
        RequestUtil.remove();
        RequestContextHolder.resetRequestAttributes();
    }

    /** 构造已通过身份验证并完成请求体读取的真实 MVC 请求。 */
    private Source bind(String verb, long version, String body) throws Exception {
        var handler = verb.equals("POST")
                ? new HandlerMethod(target, "create", ProductItemAddDTO.class)
                : new HandlerMethod(target, "update", ProductItemUpdateDTO.class);
        return bind(verb, version, body, PATH, handler);
    }

    /** 使用实际业务控制器及其来源路径，确保按相应方法选择事务隔离级别。 */
    private Source bind(String verb, long version, String body, String path, HandlerMethod handler) throws Exception {
        var request = new MockHttpServletRequest(verb, path);
        request.setContentType("application/json;charset=UTF-8");
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        request.addHeader("X-Source-Id", "Product:Abc");
        request.addHeader("X-Source-Version", Long.toString(version));
        String route = verb + " " + path;
        assertTrue(OpenSourceAspect.supports(handler, route));
        Source source = OpenSourceAspect.parse(request, route, 3L, 7L, 9L);
        assertNotNull(source);
        var cache = new ContentCachingRequestWrapper(request, OpenSourceAspect.MAX_BYTES + 1);
        cache.getInputStream().readAllBytes();
        OpenSourceAspect.bind(cache, handler, source);
        response = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(cache, response));
        assertEquals(source, OpenSourceAspect.current());
        return source;
    }

    @Test
    void createsOnceAndReplaysOnlyIdenticalBytes() throws Exception {
        Source source = bind("POST", 1, "{}");
        when(dao.find(source, true)).thenReturn(new Binding(null, 0L, new byte[32]));
        when(service.create(any())).thenReturn("81");
        when(dao.complete(eq(source), eq(81L), any(), any())).thenReturn(1);
        assertEquals("81", controller.create(new ProductItemAddDTO()).getData());
        assertFalse(status.isRollbackOnly());
        var hash = ArgumentCaptor.forClass(byte[].class);
        verify(dao).complete(eq(source), eq(81L), hash.capture(), any());
        when(dao.find(source, true)).thenReturn(new Binding(81L, 1L, hash.getValue()));
        bind("POST", 1, "{}");
        assertEquals("81", controller.create(new ProductItemAddDTO()).getData());
        assertEquals("true", response.getHeader("X-Source-Replayed"));
        bind("POST", 1, "{ }");
        assertConflict(controller.create(new ProductItemAddDTO()));
        verify(service, times(1)).create(any());
    }

    @Test
    void rejectsWrongTargetStaleSourceAndNewCreateVersion() throws Exception {
        var input = new ProductItemUpdateDTO();
        when(dao.find(any(), eq(true))).thenReturn(new Binding(81L, 4L, new byte[32]));
        bind("PUT", 5, "{\"id\":82}");
        input.setId(82L);
        assertConflict(controller.update(input));
        bind("PUT", 3, "{\"id\":81}");
        input.setId(81L);
        assertConflict(controller.update(input));
        bind("POST", 6, "{}");
        assertConflict(controller.create(new ProductItemAddDTO()));
        verifyNoInteractions(service);
        verify(dao, never()).complete(any(), anyLong(), any(), any());
    }

    @Test
    void advancesOnlyBoundTargetAndReplaysEmptyResponse() throws Exception {
        var input = new ProductItemUpdateDTO();
        input.setId(81L);
        Source source = bind("PUT", 5, "{\"id\":81}");
        when(dao.find(source, true)).thenReturn(new Binding(81L, 4L, new byte[32]));
        when(dao.complete(eq(source), eq(81L), any(), any())).thenReturn(1);
        assertTrue(controller.update(input).getOk());
        var hash = ArgumentCaptor.forClass(byte[].class);
        verify(dao).complete(eq(source), eq(81L), hash.capture(), any());
        when(dao.find(source, true)).thenReturn(new Binding(81L, 5L, hash.getValue()));
        bind("PUT", 5, "{\"id\":81}");
        assertNull(controller.update(input).getData());
        assertEquals("true", response.getHeader("X-Source-Replayed"));
        verify(service).update(input);
        verify(dao, never()).reserve(anyLong(), any(), any(), any());
    }

    @Test
    void rollsBackBusinessWhenReverseBindingIsOccupied() throws Exception {
        Source source = bind("POST", 1, "{}");
        when(dao.find(source, true)).thenReturn(new Binding(null, 0L, new byte[32]));
        when(service.create(any())).thenReturn("81");
        when(dao.complete(eq(source), eq(81L), any(), any())).thenThrow(new DuplicateKeyException("occupied"));
        assertConflict(controller.create(new ProductItemAddDTO()));
    }

    @Test
    void businessFailureResponseRollsBackEvenWithoutException() throws Throwable {
        Source source = bind("POST", 1, "{}");
        when(dao.find(source, true)).thenReturn(new Binding(null, 0L, new byte[32]));
        var point = mock(ProceedingJoinPoint.class);
        var signature = mock(MethodSignature.class);
        when(signature.getMethod()).thenReturn(ProductItemController.class.getMethod("create", ProductItemAddDTO.class));
        when(point.getSignature()).thenReturn(signature);
        when(point.getArgs()).thenReturn(new Object[]{new ProductItemAddDTO()});
        var failure = new ResponseDTO<>(4100, null, false, "保存未通过");
        when(point.proceed()).thenReturn(failure);
        assertSame(failure, aspect.write(point));
        assertTrue(status.isRollbackOnly());
        verify(dao, never()).complete(any(), anyLong(), any(), any());
    }

    @Test
    void nativeFailureAndIdentityChangeCannotAdvanceVersion() throws Exception {
        Source source = bind("POST", 1, "{}");
        when(dao.find(source, true)).thenReturn(new Binding(null, 0L, new byte[32]));
        when(service.create(any())).thenThrow(new BusinessException("业务校验失败"));
        assertThrows(BusinessException.class, () -> controller.create(new ProductItemAddDTO()));
        verify(manager).rollback(status);
        RequestUtil.setOpenAccount(8L);
        assertThrows(BusinessException.class, () -> controller.create(new ProductItemAddDTO()));
        verify(dao, never()).complete(any(), anyLong(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "01", "1.1", "9223372036854775808", "1 ", ""})
    void rejectsInvalidVersion(String version) {
        var request = new MockHttpServletRequest("POST", PATH);
        request.setContentType("application/json");
        request.addHeader("X-Source-Id", "x");
        request.addHeader("X-Source-Version", version);
        assertNull(OpenSourceAspect.parse(request, "POST " + PATH, 1, 2, 3));
    }

    @Test
    void lookupRequiresCanonicalPostNoBodyNoVersionAndOneIdentifier() {
        var request = new MockHttpServletRequest("POST", PATH);
        request.addHeader("X-Source-Id", "Abc");
        request.addHeader("X-Source-Lookup", "true");
        assertEquals(new Source(1, 2, 3, PATH, "Abc", 0), OpenSourceAspect.parse(request, "POST " + PATH, 1, 2, 3));
        request.setRequestURI(PATH + "/");
        assertNull(OpenSourceAspect.parse(request, "POST " + PATH, 1, 2, 3));
        request.setRequestURI(PATH);
        request.addHeader("X-Source-Version", "1");
        assertNull(OpenSourceAspect.parse(request, "POST " + PATH, 1, 2, 3));
        request.removeHeader("X-Source-Version");
        request.addHeader("X-Source-Id", "abc");
        assertNull(OpenSourceAspect.parse(request, "POST " + PATH, 1, 2, 3));
    }

    /** 借出和修改走各自的真实方法。事务隔离在 setUp 的真实事务定义参数中断言。 */
    @ParameterizedTest
    @ValueSource(strings = {"POST", "PUT"})
    void sampleSourceUsesCommittedReadAndChecksScopeOnReplay(String verb) throws Exception {
        String path = "/openapi/mps/sample";
        var target = new MpsSampleController(samples);
        var proxy = new AspectJProxyFactory(target);
        proxy.addAspect(aspect);
        MpsSampleController endpoint = proxy.getProxy();
        boolean create = "POST".equals(verb);
        var method = create ? new HandlerMethod(target, "create", MpsSampleAddDTO.class)
                : new HandlerMethod(target, "update", MpsSampleUpdateDTO.class);
        String body = create ? "{\"quantity\":\"1\"}" : "{\"id\":\"81\",\"version\":0}";
        Source source = bind(verb, 2, body, path, method);
        var edit = new MpsSampleUpdateDTO();
        edit.setId(81L);
        edit.setVersion(0);
        var add = new MpsSampleAddDTO();
        when(dao.find(source, true)).thenReturn(new Binding(create ? null : 81L, 1L, new byte[32]));
        when(dao.complete(eq(source), eq(81L), any(), any())).thenReturn(1);
        when(samples.create(add)).thenReturn("81");
        when(samples.update(edit)).thenReturn("81");
        assertEquals("81", (create ? endpoint.create(add) : endpoint.update(edit)).getData());
        var hash = ArgumentCaptor.forClass(byte[].class);
        verify(dao).complete(eq(source), eq(81L), hash.capture(), any());
        when(dao.find(source, true)).thenReturn(new Binding(81L, 2L, hash.getValue()));
        when(samples.visibleSource(81L)).thenReturn(true, false);
        bind(verb, 2, body, path, method);
        assertEquals("81", (create ? endpoint.create(add) : endpoint.update(edit)).getData());
        assertEquals("true", response.getHeader("X-Source-Replayed"));
        bind(verb, 2, body, path, method);
        assertConflict(create ? endpoint.create(add) : endpoint.update(edit));
        verify(manager, times(3)).getTransaction(any());
        verify(samples, times(2)).visibleSource(81L);
        if (create) verify(samples).create(add);
        else verify(samples).update(edit);
    }

    /** 回查不得泄漏已删除或范围收回后的制单样衣单据。批量操作没有单条来源回执。 */
    @Test
    void sampleSourceLookupRechecksVisibilityAndExcludesBatchActions() {
        var source = new Source(3, 7, 9, "/openapi/mps/sample", "ZY", 0);
        when(dao.find(source, false)).thenReturn(new Binding(81L, 2L, new byte[32]));
        when(samples.visibleSource(81L)).thenReturn(true, false);
        assertEquals(81L, aspect.lookup(source).localId());
        assertNull(aspect.lookup(source));
        assertFalse(supports(MpsSampleController.class, "createReturns", "POST /openapi/mps/sample/returns"));
        assertFalse(supports(MpsSampleController.class, "batchApprove", "PUT /openapi/mps/sample/approvals"));
        assertFalse(supports(MpsSampleController.class, "batchRevoke", "PUT /openapi/mps/sample/revocations"));
    }

    @Test
    void includesSingleDocumentRecordsAndExcludesBatchActionsOrUnboundEdits() {
        assertTrue(supports(VoucherController.class, "updateBook", "PUT /openapi/accounting/book"));
        assertTrue(supports(VoucherController.class, "createExternalVoucher", "POST /openapi/accounting/voucher/external"));
        assertTrue(supports(FinanceController.class, "updateMatch", "PUT /openapi/finance/advance/matches"));
        assertTrue(supports(SupplyController.class, "updateRecord", "PUT /openapi/supply/Receipt"));
        assertTrue(supports(IncomingController.class, "createDirectReceipt", "POST /openapi/stock/incoming/direct-receipts"));
        assertTrue(supports(PieceController.class, "createSemiIn", "POST /openapi/pieces/stock/semiIn"));
        assertTrue(supports(PieceController.class, "update", "PUT /openapi/pieces/stock"));
        assertFalse(supports(PieceController.class, "createSemiInBatch", "POST /openapi/pieces/stock/semiIn/batches"));
        assertFalse(supports(ProfileController.class, "update", "PUT /openapi/srm/profile"));
    }

    private boolean supports(Class<?> controllerType, String method, String key) {
        var targetMethod = Arrays.stream(controllerType.getMethods()).filter(m -> method.equals(m.getName()))
                .findFirst().orElseThrow();
        return OpenSourceAspect.supports(new HandlerMethod(mock(controllerType), targetMethod), key);
    }

    @Test
    void lookupRechecksCurrentWarehouseAndLocationVisibility() {
        Source first = new Source(3, 7, 9, "/openapi/basic/warehouse", "wh", 0);
        Source second = new Source(3, 7, 9, "/openapi/basic/location", "loc", 0);
        when(dao.find(any(), eq(false))).thenReturn(new Binding(81L, 2L, new byte[32]));
        when(warehouse.visibleId(81L)).thenReturn(81L).thenReturn(null);
        when(location.visibleId(81L)).thenReturn(81L).thenReturn(null);
        assertEquals(81L, aspect.lookup(first).localId());
        assertNull(aspect.lookup(first));
        assertEquals(81L, aspect.lookup(second).localId());
        assertNull(aspect.lookup(second));
    }

    /** 复用同一外部标识时，临时料与单头仍按各自路径、类型和最新可见范围回查。 */
    @Test
    void developmentSourceLookupRechecksTemporaryAndHeaderIndependently() {
        var header = new Source(3, 7, 9, "/openapi/material/development", "demo", 0);
        var temporary = new Source(3, 7, 9, "/openapi/material/development/temporaries", "demo", 0);
        when(dao.find(header, false)).thenReturn(new Binding(81L, 2L, new byte[32]));
        when(dao.find(temporary, false)).thenReturn(new Binding(82L, 1L, new byte[32]));
        when(development.visibleSource(81L, false)).thenReturn(true, false);
        when(development.visibleSource(82L, true)).thenReturn(false, true);
        assertEquals(81L, aspect.lookup(header).localId());
        assertNull(aspect.lookup(temporary));
        assertNull(aspect.lookup(header));
        assertEquals(82L, aspect.lookup(temporary).localId());
    }

    @Test
    void mapperLocksAndScopesByApplicationAccountActorPathAndExternalId() throws IOException {
        var configuration = new Configuration();
        String file = "mapper/system/openapi/OpenSourceDao.xml";
        try (var stream = Resources.getResourceAsStream(file)) {
            new XMLMapperBuilder(stream, configuration, file, configuration.getSqlFragments()).parse();
        }
        var mapped = configuration.getMappedStatement(OpenSourceDao.class.getName() + ".find");
        Source source = new Source(1L, 2L, 3L, PATH, "Abc", 1L);
        String sql = mapped.getBoundSql(Map.of("source", source, "lock", true)).getSql();
        for (String column : new String[]{"app_id", "account_id", "actor_id", "resource_key", "external_id"}) {
            assertTrue(sql.contains(column + " = ?"));
        }
        assertTrue(sql.contains("FOR UPDATE"));
        assertFalse(mapped.getBoundSql(Map.of("source", source, "lock", false)).getSql().contains("FOR UPDATE"));
    }

    private void assertConflict(ResponseDTO<?> result) {
        assertEquals(409, response.getStatus());
        assertEquals("SOURCE_CONFLICT", result.getMsg());
        assertTrue(status.isRollbackOnly());
    }
}
