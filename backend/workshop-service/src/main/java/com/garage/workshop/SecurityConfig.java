package com.garage.workshop;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Checks the token again, behind the gateway, then the role. An ADMIN token also carries MANAGER.
 */
@Configuration
@EnableMethodSecurity
class SecurityConfig {

	@Bean
	SecurityFilterChain security(HttpSecurity http) throws Exception {
		return http
			// No cookies are used, so there is nothing for a CSRF attack to abuse.
			.csrf(AbstractHttpConfigurer::disable)
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(requests -> requests
				.requestMatchers("/actuator/health", "/api/docs/workshop", "/api/public/**").permitAll()
				.requestMatchers("/api/workshop/**").hasAnyRole("MECHANIC", "MANAGER")
				.requestMatchers("/api/business/**").hasRole("BUSINESS")
				.anyRequest().denyAll())
			.oauth2ResourceServer(server -> server
				.jwt(jwt -> jwt.jwtAuthenticationConverter(tokenConverter())))
			.build();
	}

	static JwtAuthenticationConverter tokenConverter() {
		var converter = new JwtAuthenticationConverter();
		converter.setPrincipalClaimName("preferred_username");
		converter.setJwtGrantedAuthoritiesConverter(SecurityConfig::roles);
		return converter;
	}

	/** Keycloak lists the roles in realm_access.roles. */
	private static Collection<GrantedAuthority> roles(Jwt token) {
		Map<String, Object> access = token.getClaimAsMap("realm_access");
		if (access == null || !(access.get("roles") instanceof Collection<?> roles)) {
			return List.of();
		}
		return roles.stream().<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList();
	}

}
