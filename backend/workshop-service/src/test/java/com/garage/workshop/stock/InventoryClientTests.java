package com.garage.workshop.stock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.client.CommonsClientAutoConfiguration;
import org.springframework.cloud.client.discovery.simple.SimpleDiscoveryClientAutoConfiguration;
import org.springframework.cloud.client.loadbalancer.LoadBalancerAutoConfiguration;
import org.springframework.cloud.commons.util.UtilAutoConfiguration;
import org.springframework.cloud.loadbalancer.config.BlockingLoadBalancerClientAutoConfiguration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import com.garage.workshop.common.Problem;
import com.sun.net.httpserver.HttpServer;

/** Inventory is found by its name. A fixed list stands in for Eureka. */
class InventoryClientTests {

	final ApplicationContextRunner workshop = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(UtilAutoConfiguration.class, CommonsClientAutoConfiguration.class,
				SimpleDiscoveryClientAutoConfiguration.class, LoadBalancerAutoConfiguration.class,
				org.springframework.cloud.loadbalancer.config.LoadBalancerAutoConfiguration.class,
				BlockingLoadBalancerClientAutoConfiguration.class))
		.withBean(InventoryClient.class);

	HttpServer inventory;

	@BeforeEach
	void start() throws Exception {
		inventory = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
		inventory.createContext("/api/inventory/parts/7", exchange -> {
			boolean signedIn = "Bearer the-token".equals(exchange.getRequestHeaders().getFirst("Authorization"));
			byte[] part = "{\"id\": 7, \"name\": \"Oil filter\", \"unitPrice\": 12.5}".getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(signedIn ? 200 : 401, part.length);
			exchange.getResponseBody().write(part);
			exchange.close();
		});
		inventory.start();
		var token = Jwt.withTokenValue("the-token").header("alg", "none").subject("sami").build();
		SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(token));
	}

	@AfterEach
	void stop() {
		inventory.stop(0);
		SecurityContextHolder.clearContext();
	}

	@Test
	void thePartComesFromTheRegisteredInventory() {
		workshop.withPropertyValues("spring.cloud.discovery.client.simple.instances.inventory-service[0].uri=http://localhost:"
				+ inventory.getAddress().getPort())
			.run(context -> assertThat(context.getBean(InventoryClient.class).part(7).name()).isEqualTo("Oil filter"));
	}

	@Test
	void withoutARegisteredInventoryTheMessageIsClear() {
		workshop.run(context -> assertThatThrownBy(() -> context.getBean(InventoryClient.class).part(7))
			.isInstanceOf(Problem.class).hasMessageContaining("cannot be reached"));
	}

}
