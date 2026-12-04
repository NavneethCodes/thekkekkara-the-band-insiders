package com.thekkekkara.insiders.gateway.config;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GatewayJwtConfigTests {

    private static final String AUDIENCE = "thekkekkara-insiders-api";

    @Test
    void acceptsIdentityClaimContract() {
        assertFalse(GatewayJwtConfig.requiredClaims(AUDIENCE).validate(token(1L, AUDIENCE)).hasErrors());
    }

    @Test
    void requiresAuthenticationVersion() {
        assertTrue(GatewayJwtConfig.requiredClaims(AUDIENCE).validate(token(0L, AUDIENCE)).hasErrors());
    }

    @Test
    void requiresConfiguredAudience() {
        assertTrue(GatewayJwtConfig.requiredClaims(AUDIENCE).validate(token(1L, "another-app")).hasErrors());
    }

    private Jwt token(long version, String audience) {
        Instant now = Instant.now();
        return Jwt.withTokenValue("unit-test")
                .header("alg", "RS256")
                .subject("1").audience(List.of(audience))
                .issuedAt(now).expiresAt(now.plusSeconds(60))
                .claim("auth_version", version).build();
    }
}
