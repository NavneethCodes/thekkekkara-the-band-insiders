package com.thekkekkara.insiders.identity.config;

import java.util.OptionalLong;

import org.springframework.security.oauth2.jwt.Jwt;

public final class JwtTokenVersion {
    public static final String CLAIM = "auth_version";

    private JwtTokenVersion() { }

    public static OptionalLong read(Jwt jwt) {
        Object claim = jwt.getClaim(CLAIM);
        if (claim instanceof Integer || claim instanceof Long) {
            long version = ((Number) claim).longValue();
            if (version > 0) return OptionalLong.of(version);
        }
        return OptionalLong.empty();
    }
}
