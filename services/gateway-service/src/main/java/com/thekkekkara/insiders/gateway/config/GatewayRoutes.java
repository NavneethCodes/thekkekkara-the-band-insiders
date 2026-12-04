package com.thekkekkara.insiders.gateway.config;

import java.net.URI;
import java.util.Arrays;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RequestPredicates;
import org.springframework.web.servlet.function.ServerResponse;

import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.removeRequestHeader;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;

@Configuration
public class GatewayRoutes {

    @Bean
    RouterFunction<ServerResponse> identityRoutes(@Value("${gateway.identity.base-url}") String target) {
        // Review only: never forward to real band data or arbitrary configured hosts.
        if (!"http://127.0.0.1:18083".equals(target)) {
            throw new IllegalArgumentException("Gateway requires the disposable Identity review target.");
        }
        URI identity = URI.create(target);
        return Arrays.stream(IdentityRoute.values())
                .map(contract -> route("identity-" + contract.name().toLowerCase(Locale.ROOT))
                        .route(RequestPredicates.method(contract.method()).and(RequestPredicates.path(contract.path())), http())
                        .before(uri(identity))
                        .before(removeRequestHeader("Forwarded"))
                        .before(removeRequestHeader("X-Forwarded-For"))
                        .before(removeRequestHeader("X-Forwarded-Host"))
                        .before(removeRequestHeader("X-Forwarded-Port"))
                        .before(removeRequestHeader("X-Forwarded-Proto"))
                        .before(removeRequestHeader("X-Forwarded-Prefix"))
                        .before(removeRequestHeader("X-User-Id"))
                        .before(removeRequestHeader("X-Band-Id"))
                        .before(removeRequestHeader("X-Roles"))
                        .before(removeRequestHeader("X-Platform-Admin"))
                        .filter(GatewayUpstreamErrors::handle)
                        .build())
                .reduce(RouterFunction::and)
                .orElseThrow();
    }
}
