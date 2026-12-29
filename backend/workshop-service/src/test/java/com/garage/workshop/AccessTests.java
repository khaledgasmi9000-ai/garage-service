package com.garage.workshop;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AccessTests extends ApiTest {

	private static final Map<String, Object> SETTINGS = Map.of("shopName", "Garage El Medina", "address", "Tunis",
			"phone", "+216 71 555 012", "currency", "TND", "taxRate", 19, "laborRate", 35);

	@BeforeEach
	void signIn() {
		staffSignIn();
	}

	@Test
	void theStaffAreaNeedsATokenAndAStaffRole() {
		assertThat(get(CLIENT, "/api/workshop/me").status()).isEqualTo(401);
		assertThat(get(new User("visitor", "Visitor"), "/api/workshop/me").status()).isEqualTo(403);
	}

	@Test
	void meReturnsTheWidestRole() {
		var me = get(KARIM, "/api/workshop/me").ok();
		assertThat(me.get("id").asString()).isEqualTo("karim");
		assertThat(me.get("role").asString()).isEqualTo("ADMIN");
	}

	@Test
	void mechanicsCannotReachTheManagerPages() {
		for (String path : List.of("appointments", "customers", "customers/1", "services",
				"staff?role=MECHANIC")) {
			assertThat(get(SAMI, "/api/workshop/" + path).status()).as(path).isEqualTo(403);
			assertThat(get(LEILA, "/api/workshop/" + path).status()).as(path).isIn(200, 404);
		}
		assertThat(call(SAMI, "PUT", "/api/workshop/customers/1",
				Map.of("fullName", "Name", "email", "name@mail.example", "phone", "+216 22 555 102")).status()).isEqualTo(403);
	}

	@Test
	void onlyTheAdminChangesTheSettings() {
		assertThat(call(LEILA, "PUT", "/api/workshop/settings", SETTINGS).status()).isEqualTo(403);
		call(KARIM, "PUT", "/api/workshop/settings", SETTINGS).ok();
		assertThat(get(CLIENT, "/api/public/shop").ok().get("name").asString()).isEqualTo("Garage El Medina");
		assertThat(jdbc.queryForObject("""
				SELECT JSON_VALUE(payload, '$.name') FROM outbox_event
				WHERE type = 'shop.updated' ORDER BY id DESC LIMIT 1""", String.class)).as("told to Billing")
			.isEqualTo("Garage El Medina");
		assertThat(get(SAMI, "/api/workshop/settings").ok().get("laborRate").asInt()).isEqualTo(35);
	}

	@Test
	void aMechanicOnlyReachesTheirOwnRepairs() {
		String order = checkIn(book("229 TU 5518", "", service("Wipers", "40")), SAMI);

		get(SAMI, order).ok();
		get(NOUR, order).refused(403, "FORBIDDEN");
		post(NOUR, order + "/start").refused(403, "FORBIDDEN");
		assertThat(get(NOUR, "/api/workshop/repair-orders?search=2295518").ok().get("totalElements").asInt()).isZero();
		assertThat(get(SAMI, "/api/workshop/repair-orders?search=2295518&status=").ok().get("totalElements").asInt())
			.isEqualTo(1);
		assertThat(post(LEILA, order + "/start").status()).as("a manager does not repair").isEqualTo(403);

		call(LEILA, "PUT", order + "/mechanic", Map.of("mechanicId", "nour")).ok();
		get(SAMI, order).refused(403, "FORBIDDEN");
		post(NOUR, order + "/start").ok();
		post(NOUR, order + "/complete").ok();
	}

}
