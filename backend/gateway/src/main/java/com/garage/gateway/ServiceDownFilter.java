package com.garage.gateway;

import java.io.IOException;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

/** A service that cannot be reached is not an error of the gateway: 503 instead of 500. */
@Component
class ServiceDownFilter implements GlobalFilter {

	@Override
	public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
		return chain.filter(exchange).onErrorMap(IOException.class,
				e -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The service does not answer", e));
	}

}
