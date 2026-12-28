package com.garage.gateway;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.reactive.server.WebTestClient;

// Port 1 refuses connections: a request that passes the security check fails with a 5xx error.
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
		properties = { "WORKSHOP_URL=http://localhost:1", "INVENTORY_URL=http://localhost:1" })
class GatewayApplicationTests {

	@LocalServerPort
	int port;

	WebTestClient client;

	@BeforeEach
	void connect() {
		client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
	}

	@Test
	void staffRoutesNeedAToken() {
		client.get().uri("/api/workshop/me").exchange().expectStatus().isUnauthorized();
		client.get().uri("/api/inventory/parts").exchange().expectStatus().isUnauthorized();
	}

	@Test
	void publicRoutesAreForwardedWithoutAToken() {
		client.get().uri("/api/public/shop").exchange().expectStatus().is5xxServerError();
	}

	@Test
	void unknownPathsAreNotFound() {
		client.get().uri("/api/notification/emails").exchange().expectStatus().isNotFound();
	}

	@Test
	void onlyTheFrontendMayCallFromABrowser() {
		client.options().uri("/api/workshop/me")
			.header("Origin", "http://localhost:4200").header("Access-Control-Request-Method", "GET")
			.exchange().expectStatus().isOk()
			.expectHeader().valueEquals("Access-Control-Allow-Origin", "http://localhost:4200");
		client.options().uri("/api/workshop/me")
			.header("Origin", "http://other.example").header("Access-Control-Request-Method", "GET")
			.exchange().expectStatus().isForbidden();
	}

}
