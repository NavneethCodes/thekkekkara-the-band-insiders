package com.thekkekkara.insiders.gateway.config;

import java.io.UncheckedIOException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;

import org.springframework.web.client.RestClientException;
import org.springframework.web.servlet.function.HandlerFunction;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

final class GatewayUpstreamErrors {
    private GatewayUpstreamErrors() { }

    static ServerResponse handle(ServerRequest request, HandlerFunction<ServerResponse> next) throws Exception {
        try {
            // Actual downstream HTTP responses, including business errors, are preserved.
            return next.handle(request);
        } catch (RestClientException | UncheckedIOException failure) {
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException) {
                    return GatewayErrors.upstream(504, "Gateway Timeout", "Upstream service timed out.");
                }
            }
            return GatewayErrors.upstream(502, "Bad Gateway", "Upstream service unavailable.");
        }
    }
}
