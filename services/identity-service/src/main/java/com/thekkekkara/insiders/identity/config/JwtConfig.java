
package com.thekkekkara.insiders.identity.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;

@Configuration
public class JwtConfig {

        @Bean
        public RSAKey rsaKey(
                        @Value("${JWT_PRIVATE_KEY_PATH}") String privateKeyPath,
                        @Value("${JWT_PUBLIC_KEY_PATH}") String publicKeyPath)
                        throws Exception {

                String privateKeyPem = Files.readString(Path.of(privateKeyPath));
                String publicKeyPem = Files.readString(Path.of(publicKeyPath));

                String privateKeyBase64 = privateKeyPem
                                .replaceAll("-----BEGIN [^-]+-----", "")
                                .replaceAll("-----END [^-]+-----", "")
                                .replaceAll("\\s", "");

                String publicKeyBase64 = publicKeyPem
                                .replaceAll("-----BEGIN [^-]+-----", "")
                                .replaceAll("-----END [^-]+-----", "")
                                .replaceAll("\\s", "");

                KeyFactory keyFactory = KeyFactory.getInstance("RSA");

                RSAPrivateKey privateKey = (RSAPrivateKey) keyFactory.generatePrivate(
                                new PKCS8EncodedKeySpec(
                                                Base64.getDecoder().decode(privateKeyBase64)));

                RSAPublicKey publicKey = (RSAPublicKey) keyFactory.generatePublic(
                                new X509EncodedKeySpec(
                                                Base64.getDecoder().decode(publicKeyBase64)));

                if (!privateKey.getModulus().equals(publicKey.getModulus()) || publicKey.getModulus().bitLength() < 2048) {
                        throw new IllegalArgumentException("JWT requires matching RSA keys of at least 2048 bits.");
                }

                return new RSAKey.Builder(publicKey)
                                .privateKey(privateKey)
                                .build();
        }

        @Bean
        public JwtEncoder jwtEncoder(RSAKey rsaKey) {
                JWKSource<SecurityContext> jwkSource = new ImmutableJWKSet<>(new JWKSet(rsaKey));

                return new NimbusJwtEncoder(jwkSource);
        }

        @Bean
        public JwtDecoder jwtDecoder(
                        RSAKey rsaKey,
                        @Value("${JWT_ISSUER}") String jwtIssuerString,
                        @Value("${identity.jwt.audience}") String jwtAudienceString) throws JOSEException {

                NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder
                                .withPublicKey(rsaKey.toRSAPublicKey())
                                .signatureAlgorithm(SignatureAlgorithm.RS256)
                                .build();

                jwtDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                        JwtValidators.createDefaultWithIssuer(jwtIssuerString), requiredClaimsValidator(jwtAudienceString)));

                return jwtDecoder;
        }

        static OAuth2TokenValidator<Jwt> requiredClaimsValidator(String audience) {
                if (audience == null || audience.isBlank()) throw new IllegalArgumentException("JWT audience is required.");
                return jwt -> {
                        boolean validSubject;
                        try { validSubject = Long.parseLong(jwt.getSubject()) > 0; }
                        catch (NumberFormatException exception) { validSubject = false; }
                        if (!validSubject || jwt.getIssuedAt() == null || jwt.getExpiresAt() == null
                                || jwt.getAudience() == null || !jwt.getAudience().contains(audience)
                                || JwtTokenVersion.read(jwt).isEmpty()) {
                                return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Required token claims are missing or invalid.", null));
                        }
                        return OAuth2TokenValidatorResult.success();
                };
        }
}
