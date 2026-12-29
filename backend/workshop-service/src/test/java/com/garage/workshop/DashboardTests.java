package com.garage.workshop;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

/** The tests share one database: they compare the numbers before and after. */
class DashboardTests extends ApiTest {

	@BeforeEach
	void signIn() {
		staffSignIn();
	}

	private JsonNode dashboard() {
		return get(LEILA, "/api/workshop/dashboard").ok();
	}

	@Test
	void onlyManagersSeeIt() {
		assertThat(get(SAMI, "/api/workshop/dashboard").status()).isEqualTo(403);
		assertThat(get(CLIENT, "/api/workshop/dashboard").status()).isEqualTo(401);
	}

	@Test
	void visitsAndRepairsAreCounted() {
		var before = dashboard();
		long visit = book("700 TU 1", "Noise");
		assertThat(dashboard().get("visitsToConfirm").asInt()).isEqualTo(before.get("visitsToConfirm").asInt() + 1);

		post(LEILA, "/api/workshop/appointments/" + visit + "/confirm", Map.of("scheduledAt", Instant.now().toString())).ok();
		var confirmed = dashboard();
		assertThat(confirmed.get("visitsToConfirm")).isEqualTo(before.get("visitsToConfirm"));
		assertThat(confirmed.get("visitsToday").asInt()).isEqualTo(before.get("visitsToday").asInt() + 1);

		var order = post(LEILA, "/api/workshop/appointments/" + visit + "/check-in", Map.of("mechanicId", "sami")).ok();
		var arrived = dashboard();
		assertThat(arrived.get("visitsToday")).isEqualTo(before.get("visitsToday"));
		assertThat(toDiagnose(arrived)).isEqualTo(toDiagnose(before) + 1);

		post(LEILA, "/api/workshop/repair-orders/" + order.get("id").asLong() + "/cancel").ok();
		var cancelled = dashboard();
		assertThat(toDiagnose(cancelled)).isEqualTo(toDiagnose(before));
		assertThat(cancelled.get("openOrders").has("CANCELLED")).isFalse();
	}

	private static int toDiagnose(JsonNode dashboard) {
		return dashboard.get("openOrders").path("RECEIVED").asInt(0);
	}

}
