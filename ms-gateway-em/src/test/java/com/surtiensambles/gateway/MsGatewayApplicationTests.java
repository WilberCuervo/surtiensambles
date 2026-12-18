package com.surtiensambles.gateway;

import java.security.KeyPairGenerator;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
class MsGatewayApplicationTests {

	@DynamicPropertySource
	static void jwtProperties(DynamicPropertyRegistry registry) throws Exception {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(2048);
		String publicKey = Base64.getEncoder().encodeToString(generator.generateKeyPair().getPublic().getEncoded());
		registry.add("jwt.public-key", () -> publicKey);
		registry.add("jwt.issuer", () -> "surtiensambles-auth-test");
		registry.add("jwt.audience", () -> "surtiensambles-erp-test");
	}

	@Test
	void contextLoads() {
	}

}
