package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static com.diluxue.diplus.base.common.domain.ResolvedDataScope.Kind.*;

class OpenGatewayTest {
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
    @Test void controllerPermissionsRespectAllAndAny() {
        var all = new OpenRoutes.Route("k","g","t",List.of("a","b"),false);
        assertFalse(all.allowed(List.of("a")));
        assertTrue(all.allowed(List.of("a","b")));
        assertTrue(new OpenRoutes.Route("k","g","t",all.permissions(),true).allowed(List.of("b")));
    }
}
