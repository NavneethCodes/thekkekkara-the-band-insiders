package com.thekkekkara.insiders.gateway.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

@Configuration
public class GatewayJwtConfig {

    @Bean
    JwtDecoder jwtDecoder(@Value("${gateway.jwt.public-key-path}") String path,
                          @Value("${gateway.jwt.issuer}") String issuer,
                          @Value("${gateway.jwt.audience}") String audience) throws Exception {
        if (issuer.isBlank() || audience.isBlank()) throw new IllegalArgumentException("JWT issuer and audience are required.");
        String pem = Files.readString(Path.of(path)).strip();
        if (!pem.startsWith("-----BEGIN PUBLIC KEY-----") || !pem.endsWith("-----END PUBLIC KEY-----")) {
            throw new IllegalArgumentException("Gateway requires an X.509 RSA PUBLIC KEY PEM file.");
        }
        String encoded = pem.replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "").replaceAll("\\s", "");
        RSAPublicKey key = (RSAPublicKey) KeyFactory.getInstance("RSA")
                .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(encoded)));
        if (key.getModulus().bitLength() < 2048) throw new IllegalArgumentException("RSA key must be at least 2048 bits.");
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(key)
                .signatureAlgorithm(SignatureAlgorithm.RS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer), requiredClaims(audience)));
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> requiredClaims(String audience) {
        return jwt -> {
            boolean positiveSubject;
            try { positiveSubject = Long.parseLong(jwt.getSubject()) > 0; }
            catch (NumberFormatException failure) { positiveSubject = false; }
            Object version = jwt.getClaim("auth_version");
            boolean validVersion = (version instanceof Long || version instanceof Integer)
                    && ((Number) version).longValue() > 0;
            if (!positiveSubject || !validVersion || jwt.getIssuedAt() == null || jwt.getExpiresAt() == null
                    || jwt.getAudience() == null || !jwt.getAudience().contains(audience)) {
                return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Required token claims are invalid.", null));
            }
            return OAuth2TokenValidatorResult.success();
        };
    }
}
