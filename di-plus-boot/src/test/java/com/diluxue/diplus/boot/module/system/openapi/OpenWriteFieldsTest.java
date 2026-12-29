package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.domain.UserPermission.FieldGrant;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldRequestAdvice;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.service.impl.ProductItemServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockMultipartHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.support.RequestPartServletServerHttpRequest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

/**
 * 用生产字段注册表验证普通开放写入、混合授权明细和管理端兼容。
 *
 * @author Codex
 * @since 2026/12/30
 */
class OpenWriteFieldsTest {
    private static final FieldAccess FIELDS = MvcConfig.fieldAccess();
    private final ObjectMapper json = new ObjectMapper();
    private final FieldRequestAdvice advice = new FieldRequestAdvice(FIELDS, json);

    /** 清理应用身份与本次提交属性。 */
    @AfterEach
    void clear() {
        RequestUtil.remove();
    }

    /** 模拟网关已核验的有效字段交集，不依赖应用密钥或来源请求头。 */
    private void allow(FieldGrant... grants) {
        RequestUtil.setOpenAccount(3L);
        var rights = new UserPermission();
        rights.setFieldPermissions(List.of(grants));
        RequestUtil.setPermissionSource(() -> rights);
    }

    /** 直接使用 MVC 的绑定前处理器，检查提供给 Jackson 的实际属性。 */
    private String bind(Class<?> type, String body) throws IOException {
        var message = new MockHttpInputMessage(body.getBytes(StandardCharsets.UTF_8));
        var filtered = advice.beforeBodyRead(message, null, type, MappingJackson2HttpMessageConverter.class);
        return new String(filtered.getBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    /** 款号仅提交只读设计师或与可改字段混合提交均拒绝，管理端仍忽略无权输入。 */
    @Test
    void productEditFailsInFullWithoutSourceHeaders() throws Exception {
        allow(new FieldGrant("productItem", "designer", true, false), new FieldGrant("productItem", "code", true, true));
        String denied = "{\"id\":1,\"version\":0,\"designer\":\"示例\"}";
        String mixed = "{\"id\":1,\"version\":0,\"designer\":null,\"code\":\"P001\"}";
        for (String body : List.of(denied, mixed)) {
            var error = assertThrows(BusinessException.class, () -> bind(ProductItemUpdateDTO.class, body));
            assertEquals(UserErrorCode.NO_PERMISSION, error.getErrorCode());
            assertNull(RequestUtil.consumePendingSubmittedProperties());
        }
        assertTrue(bind(ProductItemUpdateDTO.class, "{\"id\":1,\"version\":0,\"code\":\"P001\"}").contains("P001"));
        // multipart 中的 JSON 分段经同一个字段处理器，不能规避修改权。
        var multipart = new MockMultipartHttpServletRequest();
        multipart.addFile(new MockMultipartFile("data", "item.json", "application/json", mixed.getBytes(StandardCharsets.UTF_8)));
        var part = new RequestPartServletServerHttpRequest(multipart, "data");
        assertThrows(BusinessException.class, () -> advice.beforeBodyRead(part, null,
                ProductItemUpdateDTO.class, MappingJackson2HttpMessageConverter.class));
        RequestUtil.setOpenAccount(null);
        String web = bind(ProductItemUpdateDTO.class, mixed);
        assertFalse(web.contains("designer"));
        assertTrue(web.contains("P001"));
    }

    /** 同次编辑混合已有行和新增行，两个方向禁止错用对方的权限。 */
    @Test
    void purchaseOrderUsesDistinctPermissionsForNewAndExistingRows() throws IOException {
        allow(new FieldGrant("fabricPurchase", "lines", true, true),
                new FieldGrant("fabricPurchaseLine", "color", true, true),
                new FieldGrant("fabricPurchaseLineCreate", "spec", true, true));
        String existing = "{\"id\":1,\"color\":\"红\"}";
        String added = "{\"id\":null,\"spec\":\"A\"}";
        String legal = "{\"lines\":[" + existing + "," + added + "]}";
        assertEquals(legal, bind(TradeOrderUpdateDTO.class, legal));
        for (String bad : List.of("{\"id\":1,\"spec\":null}", "{\"color\":\"红\"}", "{\"id\":\"\",\"color\":\"红\"}")) {
            assertThrows(BusinessException.class, () ->
                    bind(TradeOrderUpdateDTO.class, "{\"lines\":[" + existing + "," + bad + "]}"));
        }
    }

    /** 款色、款码及客户的专用字段校验仅检查实际提交键，保留客户关系定位和基础颜色尺码输入。 */
    @Test
    void productDetailsCheckOnlyExplicitIndependentColumns() throws Exception {
        allow();
        var service = mock(ProductItemServiceImpl.class, CALLS_REAL_METHODS);
        ReflectionTestUtils.setField(service, "fields", FIELDS);
        for (String body : List.of("{\"colors\":[{\"embroideryColorName\":null}]}",
                "{\"sizes\":[{\"outPrice\":null}]}", "{\"sizes\":[{\"pieceLength\":1}]}",
                "{\"customers\":[{\"id\":1,\"primaryFlag\":false}]}")) {
            var input = json.readValue(body, ProductItemAddDTO.class);
            assertThrows(BusinessException.class, () -> service.create(input));
        }
        var valid = json.readValue("{\"colors\":[{\"code\":\"QRED\",\"name\":\"红\"}],"
                + "\"sizes\":[{\"code\":\"M\",\"name\":\"中码\"}],\"customers\":[{\"id\":1,\"customerId\":2}]}",
                ProductItemUpdateDTO.class);
        ReflectionTestUtils.invokeMethod(service, "checkOpenDetailFields", valid.getColors(),
                valid.getSizes(), valid.getCustomers());
    }
}
