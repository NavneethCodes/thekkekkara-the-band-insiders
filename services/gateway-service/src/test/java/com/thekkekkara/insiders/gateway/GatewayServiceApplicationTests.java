package com.thekkekkara.insiders.gateway;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class,
        mergeMode = TestExecutionListeners.MergeMode.REPLACE_DEFAULTS)
class GatewayServiceApplicationTests {

	@Autowired
	WebApplicationContext context;

	@DynamicPropertySource
	static void keys(DynamicPropertyRegistry registry) throws Exception {
		var generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(2048);
		var key = generator.generateKeyPair().getPublic();
		Path publicKey = Files.createTempFile("gateway-test-public-", ".pem");
		publicKey.toFile().deleteOnExit();
		Files.writeString(publicKey, "-----BEGIN PUBLIC KEY-----\n"
				+ Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(key.getEncoded())
				+ "\n-----END PUBLIC KEY-----\n");
		registry.add("gateway.jwt.public-key-path", publicKey::toString);
		registry.add("gateway.jwt.issuer", () -> "identity-gateway-test");
		registry.add("gateway.identity.base-url", () -> "http://127.0.0.1:18083");
		registry.add("management.health.redis.enabled", () -> false);
		registry.add("gateway.cors.allowed-origins", () -> "http://127.0.0.1:4200");
	}

	@Test
	void contextLoads() {
	}

	@Test
	void localHealthIsAvailable() throws Exception {
		MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()
				.perform(get("/actuator/health"))
				.andExpect(status().isOk());
	}

	@Test
	void profileRequiresAuthentication() throws Exception {
		MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()
				.perform(get("/api/v1/users/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(header().string("WWW-Authenticate", "Bearer"))
				.andExpect(jsonPath("$.status").value(401));
	}

	@Test
	void bandAndUserReadsRequireAuthentication() throws Exception {
		var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
		for (String path : new String[] {"/api/v1/bands/bandId?bandIdLong=1", "/api/v1/bands/1/roles",
				"/api/v1/bands/1/members", "/api/v1/users/userId?userId=1"}) {
			mvc.perform(get(path)).andExpect(status().isUnauthorized());
		}
	}

	@Test
	void unimplementedServiceIsNotPublished() throws Exception {
		MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()
				.perform(get("/api/v1/gigs").with(jwt()))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.status").value(403));
	}

	@Test
	void configuredFrontendOriginCanPreflight() throws Exception {
		MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()
				.perform(options("/api/v1/users/me").header("Origin", "http://127.0.0.1:4200")
						.header("Access-Control-Request-Method", "GET")
						.header("Access-Control-Request-Headers", "Authorization"))
				.andExpect(status().isOk())
				.andExpect(header().string("Access-Control-Allow-Origin", "http://127.0.0.1:4200"));
	}
}
