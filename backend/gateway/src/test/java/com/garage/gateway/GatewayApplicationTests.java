package com.garage.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import com.sun.net.httpserver.HttpServer;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class GatewayApplicationTests {

	/** Stands in for the services, and answers with the X-Forwarded-For header it received. */
	static final HttpServer SERVICE = startService();

	static HttpServer startService() {
		try {
			var server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
			server.createContext("/", exchange -> {
				var body = String.valueOf(exchange.getRequestHeaders().getFirst("X-Forwarded-For")).getBytes();
				exchange.sendResponseHeaders(200, body.length);
				exchange.getResponseBody().write(body);
				exchange.close();
			});
			server.start();
			return server;
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	@DynamicPropertySource
	static void services(DynamicPropertyRegistry registry) {
		String url = "http://localhost:" + SERVICE.getAddress().getPort();
		registry.add("WORKSHOP_URL", () -> url);
		registry.add("INVENTORY_URL", () -> url);
		registry.add("BILLING_URL", () -> url);
	}

	@AfterAll
	static void stopService() {
		SERVICE.stop(0);
	}

	@LocalServerPort
	int port;

	WebTestClient client;

	@BeforeEach
	void connect() {
		client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
	}

	@Test
	void privateRoutesNeedAToken() {
		client.get().uri("/api/workshop/me").exchange().expectStatus().isUnauthorized();
		client.get().uri("/api/inventory/parts").exchange().expectStatus().isUnauthorized();
		client.get().uri("/api/business/me").exchange().expectStatus().isUnauthorized();
		client.get().uri("/api/billing/business/invoices").exchange().expectStatus().isUnauthorized();
	}

	@Test
	void publicRoutesAreForwardedWithoutAToken() {
		client.get().uri("/api/public/shop").exchange().expectStatus().isOk();
	}

	@Test
	void theAddressOfTheCallerComesLastEvenIfAnotherOneIsSent() {
		client.get().uri("/api/public/shop").header("X-Forwarded-For", "1.2.3.4").exchange()
			.expectBody(String.class).value(addresses -> assertThat(addresses).matches(".*, ?(127\\.0\\.0\\.1|[0:]+1)"));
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

	@Test
	void theApiPageIsPublicAndListsTheServices() {
		client.get().uri("/api/docs").exchange().expectStatus().is3xxRedirection();
		client.get().uri("/v3/api-docs/swagger-config").exchange().expectStatus().isOk()
			.expectBody(String.class)
			.value(config -> assertThat(config).contains("/api/docs/workshop", "/api/docs/inventory", "/api/docs/billing"));
		client.get().uri("/api/docs/workshop").exchange().expectStatus().isOk();
		client.get().uri("/api/docs/inventory").exchange().expectStatus().isOk();
		client.get().uri("/api/docs/billing").exchange().expectStatus().isOk();
	}

}
