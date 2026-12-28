package com.garage.workshop.staff;

import java.util.List;
import java.util.stream.Stream;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/workshop")
class StaffController {

	/** The widest role comes first. */
	private static final List<String> ROLES = List.of("ADMIN", "MANAGER", "MECHANIC");

	record CurrentUser(String id, String fullName, String email, String role) {
	}

	@GetMapping("/me")
	CurrentUser me(@AuthenticationPrincipal Jwt token, Authentication user) {
		return new CurrentUser(user.getName(), token.getClaimAsString("name"), token.getClaimAsString("email"),
				widestRole(user));
	}

	private static String widestRole(Authentication user) {
		Stream<String> roles = ROLES.stream();
		return roles
			.filter(role -> user.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + role)))
			.findFirst()
			.orElseThrow();
	}

}
