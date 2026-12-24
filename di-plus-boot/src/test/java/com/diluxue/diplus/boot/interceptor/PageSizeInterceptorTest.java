package com.diluxue.diplus.boot.interceptor;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.JsonUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.web.AuditRequestState;
import com.diluxue.diplus.base.module.support.config.ConfigService;
import com.diluxue.diplus.base.module.support.config.domain.PageSettings;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PageSizeInterceptorTest {
    private final JsonUtil json = new JsonUtil(new ObjectMapper());

    public ResponseDTO<PageResult<String>> page(PageParam query) {
        return ResponseDTO.ok();
    }

    @Test
    void forbiddenBeforeBindingAndAcceptNewPolicy() throws Exception {
        ConfigService service = mock(ConfigService.class);
        when(service.pageSettings()).thenReturn(new PageSettings(20, List.of(50, 20)));
        PageSizeInterceptor guard = new PageSizeInterceptor(service, json);
        HandlerMethod handler = new HandlerMethod(this, getClass().getMethod("page", PageParam.class));
        for (String value : List.of("0", "10", "501", "-1", "", "10.5", "1e2", "x")) {
            var req = new MockHttpServletRequest();
            var state = new AuditRequestState("qa","127.0.0.1",null,false,"test",null,null,"instance");
            req.setAttribute(AuditRequestState.ATTRIBUTE,state);
            req.addParameter("pageSize", value);
            var res = new MockHttpServletResponse();
            assertFalse(guard.preHandle(req, res, handler));
            assertEquals(403, res.getStatus());
            assertEquals("403",state.getResponseCode());
            assertTrue(res.getContentAsString().contains("每页条数"));
        }
        var req = new MockHttpServletRequest();
        req.addParameter("pageSize", "20");
        assertTrue(guard.preHandle(req, new MockHttpServletResponse(), handler));
        req.addParameter("pageSize", "50");
        assertFalse(guard.preHandle(req, new MockHttpServletResponse(), handler));
    }

    @Test
    void rejectInvalidSettingsAndUnknownHeaders() {
        for (String invalid : List.of("{}", "null", "{\"defaultSize\":5,\"options\":[10]}",
                "{\"defaultSize\":10,\"options\":[10,10]}", "{\"defaultSize\":10,\"options\":[10,15.5]}")) {
            assertThrows(BusinessException.class, () -> PageSettings.parse(invalid, json));
        }
        assertEquals(PageSettings.DEFAULT, PageSettings.parse(json.toJson(PageSettings.DEFAULT), json));
        PageParam.HeaderSort sort = new PageParam.HeaderSort();
        sort.setAsc(true);
        sort.setField("internalKey");
        var query = new com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemQueryDTO();
        query.setHeaderSort(sort);
        assertThrows(BusinessException.class, () -> PageUtil.validateHeaders(query));
    }
}
