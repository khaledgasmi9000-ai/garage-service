package com.garage.workshop.stock;

import java.net.http.HttpClient;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.client.loadbalancer.LoadBalancerInterceptor;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.garage.workshop.common.Problem;

/** The only direct call between two services: a quote needs the price at once. */
@Component
class InventoryClient implements PartCatalog {

	private static final Logger log = LoggerFactory.getLogger(InventoryClient.class);

	/** The name in Eureka, which gives the address. */
	private static final String URL = "http://inventory-service";

	private final RestClient http;

	InventoryClient(LoadBalancerInterceptor eureka) {
		var requests = new JdkClientHttpRequestFactory(
				HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
		requests.setReadTimeout(Duration.ofSeconds(3));
		http = RestClient.builder().baseUrl(URL).requestFactory(requests).requestInterceptor(eureka).build();
	}

	@Override
	public Part part(long id) {
		try {
			return http.get().uri("/api/inventory/parts/{id}", id)
				.headers(headers -> headers.setBearerAuth(userToken()))
				.retrieve()
				.body(Part.class);
		}
		catch (HttpClientErrorException.NotFound e) {
			throw Problem.invalid("This part does not exist.");
		}
		// The second one: Eureka knows no running Inventory.
		catch (RestClientException | IllegalStateException e) {
			log.warn("Inventory does not answer: {}", e.getMessage());
			throw new Problem(HttpStatus.SERVICE_UNAVAILABLE, "INVENTORY_UNAVAILABLE",
					"The parts cannot be reached at the moment. Try again in a few minutes.");
		}
	}

	/** Inventory checks the rights of the person who is asking, not those of a service. */
	private static String userToken() {
		var user = (JwtAuthenticationToken) SecurityContextHolder.getContext().getAuthentication();
		return user.getToken().getTokenValue();
	}

}
