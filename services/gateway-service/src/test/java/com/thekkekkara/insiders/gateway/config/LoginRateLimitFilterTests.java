package com.thekkekkara.insiders.gateway.config;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;

class LoginRateLimitFilterTests {
    @Test
    void permittedLoginReachesNextHandler() throws Exception {
        var called = new AtomicBoolean();
        var response = new MockHttpServletResponse();
        new LoginRateLimitFilter(limiter(true)).doFilter(loginRequest(), response, (request, result) -> called.set(true));
        assertTrue(called.get());
    }

    @Test
    void exhaustedLimitHasStandardResponse() throws Exception {
        var response = new MockHttpServletResponse();
        new LoginRateLimitFilter(limiter(false)).doFilter(loginRequest(), response, (request, result) -> fail("Should not forward"));
        assertEquals(429, response.getStatus());
        assertEquals("60", response.getHeader("Retry-After"));
        assertTrue(response.getContentAsString().contains("Too Many Requests"));
    }

    @Test
    void unavailableRateStoreFailsClosed() throws Exception {
        LoginRateLimiter unavailable = new LoginRateLimiter() {
            public boolean allow(String remoteAddress) { throw new DataAccessResourceFailureException("internal detail"); }
            public long windowSeconds() { return 60; }
        };
        var response = new MockHttpServletResponse();
        new LoginRateLimitFilter(unavailable).doFilter(loginRequest(), response, (request, result) -> fail("Should not forward"));
        assertEquals(503, response.getStatus());
        assertFalse(response.getContentAsString().contains("internal detail"));
    }

    private MockHttpServletRequest loginRequest() {
        var request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        request.setServletPath("");
        request.setRemoteAddr("127.0.0.1");
        return request;
    }

    private LoginRateLimiter limiter(boolean allowed) {
        return new LoginRateLimiter() {
            public boolean allow(String remoteAddress) { return allowed; }
            public long windowSeconds() { return 60; }
        };
    }
}
