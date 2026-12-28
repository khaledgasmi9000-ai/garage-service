package com.garage.workshop.staff;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Staff")
@RestController
@RequestMapping("/api/workshop")
class StaffController {

	private final StaffService staff;

	StaffController(StaffService staff) {
		this.staff = staff;
	}

	/** The id is the username: it is readable, and unique in Keycloak. */
	record StaffView(String id, String fullName, String email, StaffRole role) {

		static StaffView of(StaffMember member) {
			return new StaffView(member.username(), member.fullName(), member.email(), member.role());
		}

	}

	@Operation(summary = "Current user", description = "Creates or updates their staff record.")
	@GetMapping("/me")
	StaffView me(JwtAuthenticationToken token) {
		return StaffView.of(staff.register(CurrentUser.of(token)));
	}

	@Operation(summary = "Staff members with a role", description = "Someone appears after their first sign-in.")
	@GetMapping("/staff")
	@PreAuthorize("hasRole('MANAGER')")
	List<StaffView> staff(@RequestParam StaffRole role) {
		return staff.withRole(role).stream().map(StaffView::of).toList();
	}

}
