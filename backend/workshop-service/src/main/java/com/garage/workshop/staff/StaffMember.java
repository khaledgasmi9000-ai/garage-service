package com.garage.workshop.staff;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** Copy of a Keycloak account, so that a repair can be assigned to it. Keycloak stays the reference. */
@Entity
public class StaffMember {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private String keycloakId;
	private String username;
	private String fullName;
	private String email;
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Enumerated(EnumType.STRING)
	private StaffRole role;

	protected StaffMember() {
	}

	void update(CurrentUser user) {
		keycloakId = user.keycloakId();
		username = user.username();
		fullName = user.fullName();
		email = user.email();
		role = user.role();
	}

	public String keycloakId() {
		return keycloakId;
	}

	public String username() {
		return username;
	}

	public String fullName() {
		return fullName;
	}

	public String email() {
		return email;
	}

	public StaffRole role() {
		return role;
	}

}
