package com.thekkekkara.insiders.identity.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import com.nimbusds.jose.jwk.RSAKey;

class JwtConfigTests {
    private final String audience = "identity-test-api";

    @Test
    void requiresAudienceAndAuthenticationVersion() {
        Jwt jwt = token(audience, 1L);
        assertFalse(JwtConfig.requiredClaimsValidator(audience).validate(jwt).hasErrors());
        assertTrue(JwtConfig.requiredClaimsValidator(audience).validate(token("different-test-api", 1L)).hasErrors());
        assertTrue(JwtConfig.requiredClaimsValidator(audience).validate(token(audience, null)).hasErrors());
    }

    @Test
    void issuedTokenRetainsAudienceAndVersionAfterDecoding() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        RSAKey key = new RSAKey.Builder((RSAPublicKey) pair.getPublic())
                .privateKey((RSAPrivateKey) pair.getPrivate()).build();
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer("identity-test").subject("10")
                .issuedAt(now).expiresAt(now.plusSeconds(900)).audience(List.of(audience))
                .claim(JwtTokenVersion.CLAIM, 1L).build();
        JwtConfig config = new JwtConfig();
        String signed = config.jwtEncoder(key).encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
        Jwt decoded = config.jwtDecoder(key, "identity-test", audience).decode(signed);
        assertEquals(1L, JwtTokenVersion.read(decoded).orElseThrow());
        assertTrue(decoded.getAudience().contains(audience));
    }

    private Jwt token(String tokenAudience, Long version) {
        Instant now = Instant.now();
        Jwt.Builder builder = Jwt.withTokenValue("local-unit-test-token").header("alg", "RS256")
                .subject("10").issuedAt(now).expiresAt(now.plusSeconds(900))
                .claim("aud", List.of(tokenAudience));
        if (version != null) builder.claim(JwtTokenVersion.CLAIM, version);
        return builder.build();
    }
}
