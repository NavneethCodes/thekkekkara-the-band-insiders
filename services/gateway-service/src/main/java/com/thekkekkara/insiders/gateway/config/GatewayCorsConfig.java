package com.thekkekkara.insiders.gateway.config;

import java.net.URI;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
class GatewayCorsConfig {

    @Bean
    CorsConfigurationSource gatewayCors(@Value("${gateway.cors.allowed-origins}") String configuredOrigins) {
        List<String> origins = Arrays.stream(configuredOrigins.split(","))
                .map(String::strip).filter(value -> !value.isEmpty()).distinct().toList();
        for (String origin : origins) validateLocalOrigin(origin);
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(origins);
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        cors.setExposedHeaders(List.of("WWW-Authenticate", "Retry-After"));
        cors.setAllowCredentials(false);
        cors.setMaxAge(600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/v1/**", cors);
        return source;
    }

    private static void validateLocalOrigin(String value) {
        URI origin = URI.create(value);
        if (!"http".equals(origin.getScheme()) || !("127.0.0.1".equals(origin.getHost()) || "localhost".equals(origin.getHost()))
                || origin.getPort() < 1 || origin.getPort() > 65535 || origin.getRawUserInfo() != null
                || !"".equals(origin.getRawPath()) || origin.getRawQuery() != null || origin.getRawFragment() != null) {
            throw new IllegalArgumentException("Review CORS origins must be explicit local HTTP origins with ports.");
        }
    }
}
