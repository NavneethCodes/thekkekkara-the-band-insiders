package com.thekkekkara.insiders.identity;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.thekkekkara.insiders.identity.service.AuthorizationService;

@SpringBootTest
@ActiveProfiles("test")
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class,
        mergeMode = TestExecutionListeners.MergeMode.REPLACE_DEFAULTS)
class IdentityServiceApplicationTests {
	@Autowired
	private ApplicationContext context;

	@DynamicPropertySource
	static void jwtConfiguration(DynamicPropertyRegistry registry) throws Exception {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(2048);
		var keyPair = generator.generateKeyPair();
		Path privateKey = Files.createTempFile("identity-test-private-", ".pem");
		Path publicKey = Files.createTempFile("identity-test-public-", ".pem");
		privateKey.toFile().deleteOnExit();
		publicKey.toFile().deleteOnExit();
		Files.writeString(privateKey, pem("PRIVATE KEY", keyPair.getPrivate().getEncoded()));
		Files.writeString(publicKey, pem("PUBLIC KEY", keyPair.getPublic().getEncoded()));
		registry.add("JWT_PRIVATE_KEY_PATH", privateKey::toString);
		registry.add("JWT_PUBLIC_KEY_PATH", publicKey::toString);
		registry.add("JWT_ISSUER", () -> "identity-isolated-test");
	}

	private static String pem(String label, byte[] encoded) {
		return "-----BEGIN " + label + "-----\n"
				+ Base64.getMimeEncoder(64, new byte[] { '\n' }).encodeToString(encoded)
				+ "\n-----END " + label + "-----\n";
	}

	@Test
	void contextLoads() {
		assertNotNull(context.getBean(AuthorizationService.class));
	}

	@Test
	void protectedProfileRouteReturnsStandardAuthenticationError() throws Exception {
		MockMvcBuilders.webAppContextSetup((WebApplicationContext) context)
				.apply(springSecurity())
				.build().perform(get("/api/v1/users/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(header().string("WWW-Authenticate", "Bearer"))
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.timestamp").exists());
	}
}
