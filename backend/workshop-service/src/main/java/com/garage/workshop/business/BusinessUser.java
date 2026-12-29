package com.garage.workshop.business;

import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * An employee of a company, as described by the token. The company always comes from here, never from the address
 * or the body of a request. Only an administrator of Keycloak can change it.
 *
 * @param customerId null when the account has no valid company number
 */
record BusinessUser(String fullName, String email, Long customerId) {

	static BusinessUser of(JwtAuthenticationToken authentication) {
		var token = authentication.getToken();
		String name = token.getClaimAsString("name");
		String company = token.getClaimAsString("customer_id");
		return new BusinessUser(name == null || name.isBlank() ? token.getClaimAsString("preferred_username") : name,
				token.getClaimAsString("email"),
				company != null && company.matches("[1-9]\\d{0,17}") ? Long.valueOf(company) : null);
	}

}
