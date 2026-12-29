package com.garage.gateway;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity.CsrfSpec;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

/**
 * First token check. Roles are checked by each service, which knows its own rules.
 */
@Configuration
@EnableWebFluxSecurity
class SecurityConfig {

	@Bean
	SecurityWebFilterChain security(ServerHttpSecurity http) {
		return http
			// No cookies are used, so there is nothing for a CSRF attack to abuse.
			.csrf(CsrfSpec::disable)
			.cors(Customizer.withDefaults())
			.authorizeExchange(exchange -> exchange
				.pathMatchers("/api/workshop/**", "/api/business/**", "/api/inventory/**", "/api/billing/**").authenticated()
				// Public routes, and paths without a route, which answer 404.
				.anyExchange().permitAll())
			.oauth2ResourceServer(server -> server.jwt(Customizer.withDefaults()))
			.build();
	}

	@Bean
	CorsConfigurationSource corsConfigurationSource(@Value("${garage.web-origin}") String webOrigin) {
		var cors = new CorsConfiguration();
		cors.setAllowedOrigins(List.of(webOrigin));
		cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
		cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
		var source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/**", cors);
		return source;
	}

}
