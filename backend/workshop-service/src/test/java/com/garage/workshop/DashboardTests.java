package com.garage.workshop;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

/** The tests share one database: they compare the numbers before and after. */
class DashboardTests extends ApiTest {

	private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");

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

	@Test
	void amountsAreInTheMonthOfTheShop() {
		long service = service("Dashboard service", "119");
		var before = dashboard().get("months");
		String order = checkIn(book("701 TU 1", "", service), SAMI);
		post(SAMI, order + "/start").ok();
		long invoice = post(SAMI, order + "/complete").ok().get("invoiceId").asLong();

		var months = dashboard().get("months");
		var current = YearMonth.now(TUNIS);
		assertThat(months).hasSize(6);
		assertThat(months.get(5).get("month").asString()).isEqualTo(current.toString());
		assertThat(added(before, months, 5)).isEqualByComparingTo("119");

		// The first minute of the month in Tunis is still the month before in UTC.
		move(invoice, current.atDay(1).atTime(0, 1));
		assertThat(added(before, dashboard().get("months"), 5)).isEqualByComparingTo("119");
		move(invoice, current.atDay(1).atTime(0, 1).minusMinutes(2));
		months = dashboard().get("months");
		assertThat(added(before, months, 5)).isZero();
		assertThat(added(before, months, 4)).isEqualByComparingTo("119");
		assertThat(months.get(4).get("invoices").asInt()).isEqualTo(before.get(4).get("invoices").asInt() + 1);
	}

	@Test
	void theInvoiceIsAlsoAPdf() throws Exception {
		long service = service("PDF service", "119");
		String order = checkIn(book("702 TU 1", "", service), SAMI);
		post(SAMI, order + "/start").ok();
		String path = "/api/workshop/invoices/" + post(SAMI, order + "/complete").ok().get("invoiceId").asLong() + "/pdf";

		var file = download(LEILA, path);
		assertThat(file.getContentType()).isEqualTo("application/pdf");
		assertThat(file.getHeader("Content-Disposition")).startsWith("attachment").contains("INV-", ".pdf");
		assertThat(file.getContentAsByteArray()).startsWith("%PDF".getBytes());
		assertThat(download(SAMI, path).getStatus()).isEqualTo(200);
		get(NOUR, path).refused(403, "FORBIDDEN");
		get(LEILA, "/api/workshop/invoices/999999/pdf").refused(404, "NOT_FOUND");
	}

	private static int toDiagnose(JsonNode dashboard) {
		return dashboard.get("openOrders").path("RECEIVED").asInt(0);
	}

	private static BigDecimal added(JsonNode before, JsonNode after, int month) {
		return after.get(month).get("total").decimalValue().subtract(before.get(month).get("total").decimalValue());
	}

	private void move(long invoice, LocalDateTime inTunis) {
		var utc = LocalDateTime.ofInstant(inTunis.atZone(TUNIS).toInstant(), ZoneOffset.UTC);
		assertThat(jdbc.update("UPDATE invoice SET issued_at = '" + utc + "' WHERE id = ?", invoice)).isEqualTo(1);
	}

}
