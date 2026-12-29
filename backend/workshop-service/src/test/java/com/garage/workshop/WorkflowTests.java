package com.garage.workshop;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.garage.workshop.order.RepairOrderService;

import tools.jackson.databind.JsonNode;

class WorkflowTests extends ApiTest {

	@Autowired
	RepairOrderService repairs;

	private static final Map<String, Object> BRAKES = Map.of("diagnosis", "Both front discs are warped.", "lines",
			List.of(Map.of("type", "PART", "partId", 5, "quantity", 2, "unitPrice", 1),
					Map.of("type", "LABOR", "description", "Replace discs", "quantity", 1.5, "unitPrice", 35)));

	@BeforeEach
	void signIn() {
		staffSignIn();
	}

	@Test
	void diagnosisFromBookingToTheEnd() {
		String plate = "187 TU 902";
		String order = checkIn(book(plate, "The wheel shakes when I brake"), SAMI);
		assertThat(statusOf(order)).isEqualTo("RECEIVED");

		var diagnosed = post(SAMI, order + "/diagnosis", BRAKES).ok();
		assertThat(diagnosed.get("status").asString()).isEqualTo("DIAGNOSED");
		// 2 x 92 + 1.5 x 35: the price of the part comes from the catalog, not from the request.
		assertAmount(diagnosed.get("quote").get("subtotal"), "236.5");
		assertAmount(diagnosed.get("quote").get("total"), "281.435");
		assertThat(get(CLIENT, link(plate)).ok().get("quote").isNull()).as("a draft is not shown").isTrue();

		post(SAMI, order + "/quote/send").ok();
		post(SAMI, order + "/start").refused(409, "ORDER_INVALID_TRANSITION");
		assertAmount(get(CLIENT, link(plate)).ok().get("quote").get("total"), "281.435");

		post(CLIENT, link(plate) + "/quote/approve", Map.of("revision", 1)).ok();
		inventory.answerRequests();
		assertThat(statusOf(order)).isEqualTo("READY_FOR_REPAIR");

		post(SAMI, order + "/start").ok();
		post(SAMI, order + "/complete").ok();
		var event = completed(plate);
		assertThat(event.get("orderNumber")).isEqualTo(get(SAMI, order).ok().get("number"));
		assertThat(event.get("mechanicId").asString()).isEqualTo("id-of-sami");
		assertThat(event.get("vehicle").asString()).isNotBlank();
		assertThat(event.at("/customer/id").asLong()).isPositive();
		assertThat(event.at("/customer/taxNumber").isNull()).isTrue();
		assertThat(event.get("lines")).hasSize(2);
		assertThat(event.get("lines").get(0).get("lineTotal").isNumber()).isTrue();
		assertAmount(event.get("total"), "281.435");
		assertAmount(event.get("subtotal"), "236.5");
		assertThat(Instant.parse(event.get("completedAt").asString())).isBeforeOrEqualTo(Instant.now());
		assertAmount(get(CLIENT, link(plate)).ok().get("totalToPay"), "281.435");

		var delivered = post(LEILA, order + "/deliver").ok();
		assertThat(delivered.get("history").valueStream().map(change -> change.get("status").asString()))
			.containsExactly("RECEIVED", "DIAGNOSED", "AWAITING_APPROVAL", "APPROVED", "READY_FOR_REPAIR",
					"IN_PROGRESS", "COMPLETED", "DELIVERED");
		assertThat(events(plate)).containsExactly("appointment.requested", "appointment.confirmed", "quote.sent",
				"repair.completed");
	}

	@Test
	void fixedPriceFromBookingToTheEnd() {
		String plate = "142 TU 3856";
		long oil = service("Oil change", "145", 1, 2);
		long pads = service("Brake pads", "135", 4);
		long visit = book(plate, "", oil, pads);
		assertAmount(get(CLIENT, link(plate)).ok().get("quote").get("total"), "280");

		// A later price change does not affect the client.
		call(LEILA, "PUT", "/api/workshop/services/" + oil, Map.of("name", "Oil change", "price", 999)).ok();

		String order = checkIn(visit, SAMI);
		inventory.answerRequests();
		assertThat(statusOf(order)).isEqualTo("READY_FOR_REPAIR");
		post(SAMI, order + "/start").ok();
		assertThat(get(CLIENT, link(plate)).ok().get("totalToPay").isNull()).isTrue();
		post(SAMI, order + "/complete").ok();
		assertAmount(completed(plate).get("total"), "280");
	}

	/** What Billing receives. */
	private JsonNode completed(String plate) {
		return json.readTree(jdbc.queryForObject("""
				SELECT payload FROM outbox_event
				WHERE type = 'repair.completed' AND JSON_VALUE(payload, '$.plateNumber') = ?""", String.class, plate));
	}

	@Test
	void aServiceWithoutPartsIsReadyAtOnce() {
		assertThat(statusOf(checkIn(book("235 TU 318", "", service("Alignment", "60")), SAMI)))
			.isEqualTo("READY_FOR_REPAIR");
	}

	@Test
	void aMissingPartBlocksTheRepairUntilItIsReserved() {
		String order = checkIn(book("203 TU 4471", "", service("Timing belt", "480", 6)), NOUR);
		inventory.answerRequests();
		var waiting = get(NOUR, order).ok();
		assertThat(waiting.get("status").asString()).isEqualTo("WAITING_PARTS");
		assertThat(waiting.get("missingParts").get(0).asString()).isEqualTo("1 × Timing belt kit");
		post(NOUR, order + "/start").refused(409, "ORDER_INVALID_TRANSITION");

		repairs.partsReserved(waiting.get("id").asLong());
		var ready = get(NOUR, order).ok();
		assertThat(ready.get("status").asString()).isEqualTo("READY_FOR_REPAIR");
		assertThat(ready.get("missingParts")).isEmpty();
	}

	@Test
	void aLateAnswerFromTheStockIsIgnoredAfterACancellation() {
		String order = checkIn(book("204 TU 1", "", service("Oil", "145", 1)), SAMI);
		post(LEILA, order + "/cancel").ok();
		inventory.answerRequests();
		assertThat(statusOf(order)).isEqualTo("CANCELLED");
	}

	@Test
	void theClientAnswersThePreciseRevisionOnlyOnce() {
		String plate = "176 TU 1209";
		String order = checkIn(book(plate, "It struggles to start"), SAMI);
		post(SAMI, order + "/diagnosis", BRAKES).ok();
		post(SAMI, order + "/quote/send").ok();
		post(SAMI, order + "/quote/revise").ok();
		post(SAMI, order + "/quote/send").ok();

		post(CLIENT, link(plate) + "/quote/approve", Map.of("revision", 1)).refused(409, "QUOTE_CHANGED");
		var refused = post(CLIENT, link(plate) + "/quote/refuse", Map.of("revision", 2, "reason", "Too much")).ok();
		assertThat(refused.get("orderStatus").asString()).isEqualTo("REFUSED");
		post(CLIENT, link(plate) + "/quote/approve", Map.of("revision", 2)).refused(409, "QUOTE_ALREADY_DECIDED");
	}

	@Test
	void anEmptyQuoteCannotBeSent() {
		String order = checkIn(book("168 TU 6042", "Clicking noise"), SAMI);
		post(SAMI, order + "/diagnosis", Map.of("diagnosis", "Worn joint", "lines", List.of())).ok();
		post(SAMI, order + "/quote/send").refused(400, "INVALID_FIELDS");
	}

	@Test
	void twoSimultaneousApprovalsAskForThePartsOnce() throws Exception {
		String plate = "300 TU 1";
		String order = checkIn(book(plate, "Noise"), SAMI);
		post(SAMI, order + "/diagnosis", BRAKES).ok();
		post(SAMI, order + "/quote/send").ok();
		String link = link(plate);

		Callable<Integer> approve = () -> post(CLIENT, link + "/quote/approve", Map.of("revision", 1)).status();
		try (var pool = Executors.newFixedThreadPool(4)) {
			var statuses = new java.util.ArrayList<Integer>();
			for (var result : pool.invokeAll(List.of(approve, approve, approve, approve))) {
				statuses.add(result.get());
			}
			assertThat(statuses).containsExactlyInAnyOrder(200, 409, 409, 409);
		}
		assertThat(jdbc.queryForObject(
				"SELECT COUNT(*) FROM outbox_event WHERE type = 'parts.requested' AND payload ->> '$.orderNumber' = ?",
				Integer.class, get(LEILA, order).ok().get("number").asString()))
			.isEqualTo(1);
	}

	@Test
	void simultaneousCheckInsGetDifferentNumbers() throws Exception {
		var visits = java.util.stream.IntStream.range(0, 6).mapToObj(i -> book("400 TU " + i, "Noise " + i)).toList();
		try (var pool = Executors.newFixedThreadPool(6)) {
			var results = pool.invokeAll(visits.stream().<Callable<String>>map(id -> () -> checkIn(id, SAMI)).toList());
			var numbers = new java.util.HashSet<String>();
			for (var result : results) {
				numbers.add(get(LEILA, result.get()).ok().get("number").asString());
			}
			assertThat(numbers).hasSize(6);
		}
	}

	private static void assertAmount(JsonNode actual, String expected) {
		assertThat(new BigDecimal(actual.asString())).isEqualByComparingTo(expected);
	}

}
