package com.thekkekkara.insiders.gateway.config;

import java.net.SocketTimeoutException;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.servlet.function.ServerResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GatewayUpstreamErrorsTests {
    @Test
    void preservesDownstreamBusinessStatus() throws Exception {
        assertEquals(409, GatewayUpstreamErrors.handle(null, request -> ServerResponse.status(409).build()).statusCode().value());
    }

    @Test
    void connectionFailureProducesBadGateway() throws Exception {
        assertEquals(502, GatewayUpstreamErrors.handle(null, request -> { throw new ResourceAccessException("unavailable"); }).statusCode().value());
    }

    @Test
    void timeoutProducesGatewayTimeout() throws Exception {
        assertEquals(504, GatewayUpstreamErrors.handle(null, request -> { throw new ResourceAccessException("timeout", new SocketTimeoutException()); }).statusCode().value());
    }
}
