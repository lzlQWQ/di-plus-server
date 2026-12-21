package com.diluxue.diplus.base.module.support.audit.web;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientIpResolverTest {

    @Test
    void ignoresForwardedHeadersFromUntrustedClient() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("198.51.100.10");
        request.addHeader("X-Forwarded-For", "203.0.113.8");

        ClientIpResolver.ClientIpResolution result = new ClientIpResolver(List.of("10.0.0.0/8")).resolve(request);

        assertEquals("198.51.100.10", result.clientIp());
        assertFalse(result.trustedProxy());
    }

    @Test
    void resolvesLeftmostNonProxyAddressForTrustedChain() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.5");
        request.addHeader("X-Forwarded-For", "203.0.113.8, 10.0.0.4");

        ClientIpResolver.ClientIpResolution result = new ClientIpResolver(List.of("10.0.0.0/8")).resolve(request);

        assertEquals("203.0.113.8", result.clientIp());
        assertTrue(result.trustedProxy());
        assertEquals("203.0.113.8,10.0.0.4,10.0.0.5", result.ipChain());
    }

    @Test
    void supportsIpv6AndRejectsDuplicateChain() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("2001:db8:1::2");
        request.addHeader("X-Forwarded-For", "2001:db8::1");
        ClientIpResolver.ClientIpResolution result = new ClientIpResolver(List.of("2001:db8:1::/64")).resolve(request);
        assertEquals("2001:db8:0:0:0:0:0:1", result.clientIp());

        request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.5");
        request.addHeader("X-Forwarded-For", "203.0.113.8,203.0.113.8");
        result = new ClientIpResolver(List.of("10.0.0.0/8")).resolve(request);
        assertTrue(result.invalidHeader());
        assertEquals("10.0.0.5", result.clientIp());
    }
}
