package com.thekkekkara.insiders.gateway.config;

import java.io.IOException;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

import static org.springframework.security.config.Customizer.withDefaults;

@Configuration
public class GatewaySecurityConfig {

    @Bean
    SecurityFilterChain gatewaySecurity(HttpSecurity http, LoginRateLimiter limiter,
                                         @Qualifier("gatewayCors") CorsConfigurationSource gatewayCors) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(gatewayCors))
                .addFilterBefore(new LoginRateLimitFilter(limiter), BearerTokenAuthenticationFilter.class)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> {
                    requests.requestMatchers(HttpMethod.GET, "/actuator/health").permitAll();
                    for (IdentityRoute contract : IdentityRoute.values()) {
                        var match = requests.requestMatchers(contract.method(), contract.path());
                        if (contract.publicRoute()) match.permitAll();
                        else match.authenticated();
                    }
                    requests.anyRequest().denyAll();
                })
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, failure) -> unauthorized(response))
                        .accessDeniedHandler((request, response, failure) -> forbidden(response)))
                .oauth2ResourceServer(oauth -> oauth
                        .authenticationEntryPoint((request, response, failure) -> unauthorized(response))
                        .accessDeniedHandler((request, response, failure) -> forbidden(response))
                        .jwt(withDefaults()))
                .build();
    }

    private static void unauthorized(HttpServletResponse response) throws IOException {
        response.setHeader("WWW-Authenticate", "Bearer");
        GatewayErrors.write(response, 401, "Unauthorized", "Authentication required.");
    }

    private static void forbidden(HttpServletResponse response) throws IOException {
        GatewayErrors.write(response, 403, "Forbidden", "Access denied.");
    }
}
