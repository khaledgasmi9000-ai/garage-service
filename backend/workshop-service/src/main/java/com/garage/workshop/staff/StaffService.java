package com.garage.workshop.staff;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.garage.workshop.common.Problem;

@Service
public class StaffService {

	private final StaffRepository staff;

	StaffService(StaffRepository staff) {
		this.staff = staff;
	}

	/** Called at each sign-in, so a change made in Keycloak reaches the application. */
	@Transactional
	StaffMember register(CurrentUser user) {
		// The username is the fallback for an account that was created again in Keycloak.
		StaffMember member = staff.findByKeycloakId(user.keycloakId())
			.or(() -> staff.findByUsername(user.username()))
			.orElseGet(StaffMember::new);
		member.update(user);
		return staff.save(member);
	}

	List<StaffMember> withRole(StaffRole role) {
		return staff.findByRoleOrderByFullName(role);
	}

	public StaffMember mechanic(String username) {
		return staff.findByUsername(username)
			.filter(member -> member.role() == StaffRole.MECHANIC)
			.orElseThrow(() -> Problem.invalid("Choose a mechanic."));
	}

}
