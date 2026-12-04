package com.thekkekkara.insiders.gateway.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.net.SocketTimeoutException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.WebApplicationContext;

import com.thekkekkara.insiders.gateway.GatewayServiceApplication;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/** Normal API contract checks against a simulated downstream; no network or database access. */
@SpringBootTest(classes = {GatewayServiceApplication.class, GatewayForwardingTests.StubConfig.class})
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class,
        mergeMode = TestExecutionListeners.MergeMode.REPLACE_DEFAULTS)
class GatewayForwardingTests {
    private static final String ISSUER = "gateway-forwarding-test";
    private static final String AUDIENCE = "thekkekkara-insiders-api";
    private static KeyPair pair;

    @Autowired WebApplicationContext context;
    @Autowired StubUpstream upstream;

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        pair = generator.generateKeyPair();
        Path publicKey = Files.createTempFile("gateway-forwarding-public-", ".pem");
        publicKey.toFile().deleteOnExit();
        Files.writeString(publicKey, "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(pair.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----\n");
        registry.add("gateway.jwt.public-key-path", publicKey::toString);
        registry.add("gateway.jwt.issuer", () -> ISSUER);
        registry.add("gateway.jwt.audience", () -> AUDIENCE);
        registry.add("gateway.identity.base-url", () -> "http://127.0.0.1:18083");
        registry.add("management.health.redis.enabled", () -> false);
    }

    @Test
    void normalLoginBodyAndResponseAreForwarded() throws Exception {
        upstream.server.reset();
        String payload = "{\"usernameString\":\"review-fixture\",\"passwordString\":\"synthetic-test-value\"}";
        upstream.server.expect(requestTo("http://127.0.0.1:18083/api/v1/auth/login"))
                .andExpect(method(HttpMethod.POST)).andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers.content().json(payload))
                .andRespond(withSuccess("{\"accessTokenString\":\"synthetic-response\"}", MediaType.APPLICATION_JSON));
        MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()
                .perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accessTokenString").value("synthetic-response"));
        upstream.server.verify();
    }

    @Test
    void validSignedTestTokenAndQueryAreForwarded() throws Exception {
        upstream.server.reset();
        String bearer = "Bearer " + signedTestToken();
        upstream.server.expect(requestTo("http://127.0.0.1:18083/api/v1/bands/bandId?bandIdLong=1"))
                .andExpect(method(HttpMethod.GET)).andExpect(header("Authorization", bearer))
                .andRespond(withSuccess("{\"bandIdLong\":1}", MediaType.APPLICATION_JSON));
        MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()
                .perform(get("/api/v1/bands/bandId?bandIdLong=1").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bandIdLong").value(1));
        upstream.server.verify();
    }

    @Test
    void simulatedTransportTimeoutUsesGatewayErrorContract() throws Exception {
        upstream.server.reset();
        String bearer = "Bearer " + signedTestToken();
        upstream.server.expect(requestTo("http://127.0.0.1:18083/api/v1/users/me"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(request -> { throw new SocketTimeoutException("simulated timeout"); });
        MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()
                .perform(get("/api/v1/users/me").header("Authorization", bearer))
                .andExpect(status().isGatewayTimeout()).andExpect(jsonPath("$.status").value(504));
        upstream.server.verify();
    }

    private String signedTestToken() {
        RSAKey key = new RSAKey.Builder((RSAPublicKey) pair.getPublic())
                .privateKey((RSAPrivateKey) pair.getPrivate()).build();
        var encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(key)));
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(ISSUER).subject("1").audience(List.of(AUDIENCE))
                .issuedAt(now).expiresAt(now.plusSeconds(60)).claim("auth_version", 1L).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    }

    static final class StubUpstream {
        final RestClient.Builder builder = RestClient.builder();
        final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class StubConfig {
        @Bean StubUpstream stubUpstream() { return new StubUpstream(); }
        @Bean @Primary RestClient.Builder stubRestClientBuilder(StubUpstream value) { return value.builder; }
        @Bean @Primary LoginRateLimiter stubLimiter() {
            return new LoginRateLimiter() {
                public boolean allow(String remoteAddress) { return true; }
                public long windowSeconds() { return 60; }
            };
        }
    }
}
