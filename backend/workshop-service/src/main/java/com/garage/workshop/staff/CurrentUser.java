package com.garage.workshop.staff;

import java.util.Arrays;

import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** The signed-in staff member, as described by the token. */
public record CurrentUser(String keycloakId, String username, String fullName, String email, StaffRole role) {

	public static CurrentUser of(JwtAuthenticationToken authentication) {
		var token = authentication.getToken();
		String username = token.getClaimAsString("preferred_username");
		String name = token.getClaimAsString("name");
		StaffRole widest = Arrays.stream(StaffRole.values())
			.filter(role -> authentication.getAuthorities().stream()
				.anyMatch(a -> ("ROLE_" + role).equals(a.getAuthority())))
			.findFirst()
			.orElseThrow();
		return new CurrentUser(token.getSubject(), username, name == null || name.isBlank() ? username : name,
				token.getClaimAsString("email"), widest);
	}

	public boolean isManager() {
		return role != StaffRole.MECHANIC;
	}

}
