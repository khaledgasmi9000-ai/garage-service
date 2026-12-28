package com.garage.workshop;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Bookings, lists and customer corrections. */
class RecordsTests extends ApiTest {

	@BeforeEach
	void signIn() {
		staffSignIn();
	}

	@Test
	void theBookingFormIsChecked() {
		var form = booking("500 TU 1", "Noise");
		form.put("contactEmail", "not an address");
		post(CLIENT, "/api/public/appointments", form).refused(400, "INVALID_FIELDS");
		form.put("contactEmail", "ok@mail.example");
		form.put("preferredAt", Instant.now().minus(Duration.ofHours(1)).toString());
		post(CLIENT, "/api/public/appointments", form).refused(400, "INVALID_FIELDS");
		post(CLIENT, "/api/public/appointments", booking("500 TU 1", " ")).refused(400, "INVALID_FIELDS");
		post(CLIENT, "/api/public/appointments", booking("500 TU 1", "", 99999L)).refused(400, "INVALID_FIELDS");
		post(CLIENT, "/api/public/appointments", Map.of()).refused(400, "INVALID_FIELDS");

		var bot = booking("500 TU 1", "Noise");
		bot.put("website", "http://spam.example");
		assertThat(post(CLIENT, "/api/public/appointments", bot).status()).isEqualTo(201);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM appointment WHERE plate_number = '500 TU 1'", Integer.class))
			.as("nothing was saved").isZero();
	}

	@Test
	void theBookingAnswerDoesNotGiveTheLink() {
		assertThat(post(CLIENT, "/api/public/appointments", booking("501 TU 1", "Noise")).body()).isEmpty();
		get(CLIENT, "/api/public/tracking/unknown").refused(404, "NOT_FOUND");
	}

	@Test
	void visitsAreHandledOnceAndSortedByUrgency() {
		long confirmed = book("510 TU 1", "Confirmed");
		long requested = book("510 TU 2", "Requested");
		long rejected = book("510 TU 3", "Rejected");
		String base = "/api/workshop/appointments/";
		post(LEILA, base + confirmed + "/confirm", Map.of("scheduledAt", "2031-05-01T08:00:00Z")).ok();
		post(LEILA, base + rejected + "/reject", Map.of("reason", "Fully booked")).ok();
		post(LEILA, base + rejected + "/confirm", Map.of("scheduledAt", "2031-05-01T08:00:00Z"))
			.refused(409, "INVALID_TRANSITION");

		var ids = get(LEILA, "/api/workshop/appointments").ok().get("content").valueStream()
			.map(visit -> visit.get("id").asLong()).toList();
		assertThat(ids.indexOf(requested)).isLessThan(ids.indexOf(confirmed));
		assertThat(ids.indexOf(confirmed)).isLessThan(ids.indexOf(rejected));

		var may = get(LEILA, base.substring(0, base.length() - 1) + "?from=2031-05-01T00:00:00Z&to=2031-05-01T23:59:59Z").ok();
		assertThat(may.get("totalElements").asInt()).isEqualTo(1);
		assertThat(may.get("content").get(0).get("scheduledAt").asString()).isEqualTo("2031-05-01T08:00:00Z");

		post(LEILA, base + confirmed + "/cancel").ok();
		assertThat(events("510 TU 1")).endsWith("appointment.cancelled");
	}

	@Test
	void listsArePaged() {
		for (int i = 0; i < 3; i++) {
			book("520 TU " + i, "Noise");
		}
		var second = get(LEILA, "/api/workshop/appointments?page=1&size=2").ok();
		assertThat(second.get("content")).isNotEmpty().hasSizeLessThanOrEqualTo(2);
		assertThat(second.get("totalElements").asInt()).isGreaterThanOrEqualTo(3);
	}

	@Test
	void aWalkInIsConfirmedAtOnce() {
		var form = booking("530 TU 1", "Noise");
		form.remove("preferredAt");
		var visit = post(LEILA, "/api/workshop/appointments", form).ok();
		assertThat(visit.get("status").asString()).isEqualTo("CONFIRMED");
		assertThat(visit.get("source").asString()).isEqualTo("WALK_IN");
	}

	@Test
	void aNewEmailRenewsTheLinkButNotTheIssuedInvoice() {
		String plate = "540 TU 77";
		String order = checkIn(book(plate, "", service("Wash", "20")), SAMI);
		String oldLink = link(plate);
		post(SAMI, order + "/start").ok();
		long invoice = post(SAMI, order + "/complete").ok().get("invoiceId").asLong();
		long customer = get(LEILA, "/api/workshop/customers?search=" + "540 tu 77").ok().get("content").get(0).get("id").asLong();
		String address = "/api/workshop/customers/" + customer;

		call(LEILA, "PUT", address, Map.of("fullName", "Hela G.", "email", "hela@mail.example", "phone", "+216 22 555 102")).ok();
		get(CLIENT, oldLink).ok();

		var changed = call(LEILA, "PUT", address,
				Map.of("fullName", "Hela G.", "email", "right@mail.example", "phone", "+216 22 555 102")).ok();
		assertThat(changed.get("orders").get(0).get("number").asString()).startsWith("RO-");
		get(CLIENT, oldLink).refused(404, "NOT_FOUND");
		get(CLIENT, link(plate)).ok();
		assertThat(events(plate)).endsWith("tracking.link-renewed");
		assertThat(get(LEILA, "/api/workshop/invoices/" + invoice).ok().get("customerEmail").asString())
			.isEqualTo("hela@mail.example");
		assertThat(get(LEILA, "/api/workshop/invoices?search=54077").ok().get("totalElements").asInt()).isEqualTo(1);
		assertThat(get(LEILA, "/api/workshop/invoices?search=54077&to=2020-01-01T00:00:00Z").ok().get("totalElements").asInt()).isZero();
	}

	@Test
	void theLinkExpiresThirtyDaysAfterTheOrderIsClosed() {
		String plate = "550 TU 1";
		String order = checkIn(book(plate, "Noise"), SAMI);
		post(LEILA, order + "/cancel").ok();
		get(CLIENT, link(plate)).ok();
		jdbc.update("UPDATE repair_order SET closed_at = UTC_TIMESTAMP(3) - INTERVAL 31 DAY WHERE id = ?",
				order.substring(order.lastIndexOf('/') + 1));
		get(CLIENT, link(plate)).refused(404, "NOT_FOUND");
	}

	@Test
	void aReturningClientAndCarAreNotDuplicated() {
		String plate = "560 TU 1";
		String first = checkIn(book(plate, "Noise"), SAMI);
		long customer = get(LEILA, "/api/workshop/customers?search=560 tu 1").ok().get("content").get(0).get("id").asLong();
		long visit = book(plate, "Again");
		post(LEILA, "/api/workshop/appointments/" + visit + "/confirm", Map.of("scheduledAt", Instant.now().toString())).ok();
		post(LEILA, "/api/workshop/appointments/" + visit + "/check-in", Map.of("customerId", customer)).ok();

		var detail = get(LEILA, "/api/workshop/customers/" + customer).ok();
		assertThat(detail.get("vehicles")).hasSize(1);
		assertThat(detail.get("vehicles").get(0).get("mileage").asInt()).isEqualTo(61250);
		assertThat(detail.get("orders")).hasSize(2);
		assertThat(first).isNotBlank();
	}

}
