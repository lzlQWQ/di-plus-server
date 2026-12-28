package com.diluxue.diplus.boot.module.business.mps.service;

import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsUpdateDTO;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 验证撤权后不再展示派生结果，及浏览权不可用于转单。 */
@ExtendWith(MockitoExtension.class)
class MpsPermissionTest {
    @Mock FieldAccess fields;
    @InjectMocks MpsService service;

    private static UserPermission permissions(String... permissions) {
        var auth = mock(UserPermission.class);
        when(auth.getPermissionList()).thenReturn(List.of(permissions));
        return auth;
    }

    @Test
    void draftEditingAndDispatchRequireDifferentGrants() {
        var rights = permissions("mps:order:query","mps:order:update","mps:order:add","order:productionorder:query","product:item:query");
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView(anyString(),anyString())).thenReturn(true);
            assertTrue(service.extensionWritable());
            assertThrows(BusinessException.class,() -> service.options(null,null));
            when(fields.canView("productionOrderLine","itemId")).thenReturn(false);
            assertFalse(service.extensionWritable());
        }
    }

    @Test
    void orderQuantityAndOperationPriceAreProtectedAtSource() {
        var rights = permissions("product:item:query","process:operation:query");
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            when(fields.canView(anyString(),anyString())).thenReturn(true);
            assertTrue(service.authorized("price"));
            assertTrue(service.authorized("totalQuantity"));
            assertTrue(service.authorized("requiredQty"));
            when(fields.canView("productionOrderLine","quantity")).thenReturn(false);
            when(fields.canView("processOperation","price")).thenReturn(false);
            for (var key : List.of("price","available","used","totalQuantity","requiredQty")) assertFalse(service.authorized(key));
            assertTrue(service.authorized("operationName"));
        }
    }

    @Test
    void readRightsNeverAuthorizeTransitionsOrUnregisteredActions() {
        var rights = permissions("mps:order:query");
        var input = new MpsUpdateDTO.Transition(1L,0);
        try (var request = mockStatic(RequestUtil.class)) {
            request.when(RequestUtil::getUserPermission).thenReturn(rights);
            for (var op : MpsService.TRANSITIONS)
                assertThrows(BusinessException.class,() -> service.transition(op,input));
            assertThrows(BusinessException.class,() -> service.transition("post",input));
        }
    }
}
