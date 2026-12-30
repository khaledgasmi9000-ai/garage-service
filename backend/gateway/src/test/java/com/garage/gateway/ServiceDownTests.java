package com.garage.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Nothing listens on port 1, and Billing is not registered. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "WORKSHOP_URL=http://localhost:1")
class ServiceDownTests {

	@LocalServerPort
	int port;

	@Test
	void aServiceThatIsDownGivesA503() {
		WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build()
			.get().uri("/api/public/shop").exchange().expectStatus().isEqualTo(503);
	}

	@Test
	void aServiceThatIsNotRegisteredGivesA503() {
		WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build()
			.get().uri("/api/docs/billing").exchange().expectStatus().isEqualTo(503);
	}

}
