package com.garage.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;

import com.garage.inventory.events.Messaging;

class StockTests extends ApiTest {

	private static final AtomicInteger NEXT = new AtomicInteger(1);

	@Autowired
	RabbitTemplate rabbit;

	// ---- API

	@Test
	void accessDependsOnTheRole() {
		long part = part(5);
		assertThat(get(CLIENT, "/api/inventory/parts").status()).isEqualTo(401);
		get(SAMI, "/api/inventory/parts/" + part).ok();
		assertThat(post(SAMI, "/api/inventory/parts/" + part + "/receipts", Map.of("quantity", 1)).status()).isEqualTo(403);
		assertThat(get(SAMI, "/api/inventory/parts/" + part + "/movements").status()).isEqualTo(403);
	}

	@Test
	void aReferenceIsUnique() {
		var filter = Map.of("reference", "flt-1", "name", "Filter", "unitPrice", 14.5, "lowStockThreshold", 2);
		long id = post(LEILA, "/api/inventory/parts", filter).ok().get("id").asLong();
		post(LEILA, "/api/inventory/parts", filter).refused(409, "DUPLICATE_REFERENCE");
		call(LEILA, "PUT", "/api/inventory/parts/" + id, filter).ok();
		assertThat(get(SAMI, "/api/inventory/parts?search=FLT-1").ok().get("totalElements").asInt()).isEqualTo(1);
	}

	@Test
	void everyChangeOfStockIsRecorded() {
		long part = part(5);
		post(LEILA, "/api/inventory/parts/" + part + "/adjustments", Map.of("quantity", -2, "reason", "Broken")).ok();
		post(LEILA, "/api/inventory/parts/" + part + "/adjustments", Map.of("quantity", 0, "reason", "x"))
			.refused(400, "INVALID_FIELDS");
		post(LEILA, "/api/inventory/parts/" + part + "/receipts", Map.of("quantity", -1)).refused(400, "INVALID_FIELDS");

		var history = get(LEILA, "/api/inventory/parts/" + part + "/movements").ok().get("content");
		assertThat(history.valueStream().map(m -> m.get("quantity").asInt())).containsExactly(-2, 5);
		assertThat(history.get(0).get("createdBy").asString()).isEqualTo("Leila Mansour");
		assertThat(onHand(part)).isEqualTo(3);
	}

	// ---- Reservations

	@Test
	void reservedPartsAreConsumedWhenTheRepairIsCompleted() {
		long part = part(5);
		long order = request(Map.of(part, 2));
		awaitAnswers(order, "parts.reserved");
		assertThat(available(part)).isEqualTo(3);
		post(LEILA, "/api/inventory/parts/" + part + "/adjustments", Map.of("quantity", -4, "reason", "Lost"))
			.refused(409, "STOCK_TOO_LOW");

		send(UUID.randomUUID().toString(), "repair.completed", Map.of("repairOrderId", order));
		await().atMost(Duration.ofSeconds(10)).until(() -> onHand(part) == 3);
		assertThat(available(part)).isEqualTo(3);
	}

	@Test
	void nothingIsReservedWhenOnePartIsMissing() {
		long enough = part(5);
		long short1 = part(1);
		long order = request(Map.of(enough, 1, short1, 3));
		awaitAnswers(order, "parts.unavailable");
		assertThat(available(enough)).isEqualTo(5);
		assertThat(answers(order).getFirst().get("missing").get(0).asString()).startsWith("2 × ");
		assertThat(answers(order).getFirst().get("first").asBoolean()).isTrue();

		post(LEILA, "/api/inventory/parts/" + short1 + "/receipts", Map.of("quantity", 1)).ok();
		assertThat(answers(order)).hasSize(2);
		assertThat(answers(order).getLast().get("first").asBoolean()).isFalse();

		post(LEILA, "/api/inventory/parts/" + short1 + "/receipts", Map.of("quantity", 1)).ok();
		assertThat(types(order)).containsExactly("parts.unavailable", "parts.unavailable", "parts.reserved");
		assertThat(available(enough)).isEqualTo(4);
	}

	@Test
	void aCancelledOrderGivesItsPartsToTheNextOne() {
		long part = part(1);
		long first = request(Map.of(part, 1));
		awaitAnswers(first, "parts.reserved");
		long second = request(Map.of(part, 1));
		awaitAnswers(second, "parts.unavailable");

		send(UUID.randomUUID().toString(), "order.cancelled", Map.of("repairOrderId", first));
		awaitAnswers(second, "parts.unavailable", "parts.reserved");
		assertThat(available(part)).isZero();
	}

	@Test
	void theSameEventTwiceReservesOnce() {
		long part = part(5);
		long order = NEXT.getAndIncrement();
		String eventId = UUID.randomUUID().toString();
		var payload = Map.of("repairOrderId", order, "orderNumber", "RO-" + order, "parts",
				List.of(Map.of("partId", part, "quantity", 2)));
		send(eventId, "parts.requested", payload);
		send(eventId, "parts.requested", payload);
		// Handled after the two others: the queue keeps the order.
		awaitAnswers(request(Map.of(part, 1)), "parts.reserved");

		assertThat(types(order)).containsExactly("parts.reserved");
		assertThat(available(part)).isEqualTo(2);
	}

	@Test
	void onlyOneOrderGetsTheLastPart() throws Exception {
		long part = part(1);
		long other = part(8);
		// All of them wait for the last part, then every retry happens at the same time as a delivery.
		post(LEILA, "/api/inventory/parts/" + part + "/adjustments", Map.of("quantity", -1, "reason", "Empty")).ok();
		var orders = IntStream.range(0, 4).mapToObj(i -> request(Map.of(part, 1, other, 1))).toList();
		orders.forEach(order -> awaitAnswers(order, "parts.unavailable"));

		Callable<Integer> delivery = () -> post(LEILA, "/api/inventory/parts/" + other + "/receipts", Map.of("quantity", 1)).status();
		Callable<Integer> last = () -> post(LEILA, "/api/inventory/parts/" + part + "/receipts", Map.of("quantity", 1)).status();
		try (var pool = Executors.newFixedThreadPool(6)) {
			for (var result : pool.invokeAll(List.of(delivery, delivery, last, delivery, delivery, delivery))) {
				assertThat(result.get()).isEqualTo(200);
			}
		}
		assertThat(orders.stream().filter(order -> types(order).contains("parts.reserved"))).hasSize(1);
		assertThat(available(part)).isZero();
		assertThat(available(other)).isEqualTo(12);
	}

	// ---- Low stock (the limit of the test parts is 1)

	@Test
	void theShopIsToldOnceWhenAPartReachesItsLimit() {
		long part = part(4);
		assertThat(lowStock(part)).as("a new part is empty, then filled: no warning").isEmpty();

		correct(part, -2);
		assertThat(lowStock(part)).as("still above the limit").isEmpty();
		correct(part, -1);
		assertThat(lowStock(part)).hasSize(1);
		assertThat(lowStock(part).getFirst().at("/parts/0/available").asInt()).isEqualTo(1);
		correct(part, -1);
		assertThat(lowStock(part)).as("already told").hasSize(1);

		correct(part, 5);
		correct(part, -4);
		assertThat(lowStock(part)).as("filled, then low again").hasSize(2);
	}

	@Test
	void aReservationWarnsAboutAllItsPartsTogether() {
		long low = part(2);
		long alsoLow = part(3);
		long fine = part(9);
		awaitAnswers(request(Map.of(low, 1, alsoLow, 2, fine, 1)), "parts.reserved");
		assertThat(lowStock(low)).hasSize(1).isEqualTo(lowStock(alsoLow));
		assertThat(lowStock(fine)).isEmpty();
	}

	@Test
	void anInactivePartIsNeverLow() {
		long part = part(3);
		call(LEILA, "PUT", "/api/inventory/parts/" + part, Map.of("reference", "OLD-" + part, "name", "Old", "unitPrice",
				10, "lowStockThreshold", 1, "active", false)).ok();
		correct(part, -3);
		assertThat(lowStock(part)).isEmpty();
		assertThat(toOrder("OLD-" + part)).isZero();
	}

	@Test
	void theListCanShowOnlyThePartsToOrder() {
		long part = part(2);
		String reference = get(SAMI, "/api/inventory/parts/" + part).ok().get("reference").asString();
		assertThat(toOrder(reference)).isZero();
		correct(part, -1);
		assertThat(toOrder(reference)).isEqualTo(1);
	}

	private int toOrder(String reference) {
		return get(SAMI, "/api/inventory/parts?low=true&search=" + reference).ok().get("totalElements").asInt();
	}

	private void correct(long part, int quantity) {
		post(LEILA, "/api/inventory/parts/" + part + "/adjustments", Map.of("quantity", quantity, "reason", "Count")).ok();
	}

	/** The warnings that name this part. */
	private List<tools.jackson.databind.JsonNode> lowStock(long part) {
		String reference = get(SAMI, "/api/inventory/parts/" + part).ok().get("reference").asString();
		return jdbc.queryForList("SELECT payload FROM outbox_event WHERE type = 'stock.low' ORDER BY id", String.class)
			.stream().map(json::readTree)
			.filter(event -> event.get("parts").valueStream().anyMatch(p -> p.get("reference").asString().equals(reference)))
			.toList();
	}

	// ---- Steps

	private long part(int quantity) {
		int n = NEXT.getAndIncrement();
		long id = post(LEILA, "/api/inventory/parts",
				Map.of("reference", "TEST-" + n, "name", "Part " + n, "unitPrice", 10, "lowStockThreshold", 1))
			.ok().get("id").asLong();
		post(LEILA, "/api/inventory/parts/" + id + "/receipts", Map.of("quantity", quantity)).ok();
		return id;
	}

	private long request(Map<Long, Integer> parts) {
		long order = NEXT.getAndIncrement();
		send(UUID.randomUUID().toString(), "parts.requested", Map.of("repairOrderId", order, "orderNumber",
				"RO-" + order, "parts", parts.entrySet().stream()
					.map(p -> Map.of("partId", p.getKey(), "quantity", p.getValue())).toList()));
		return order;
	}

	private void send(String eventId, String type, Map<String, ?> payload) {
		rabbit.send(Messaging.EXCHANGE, type, MessageBuilder
			.withBody(json.writeValueAsBytes(Map.of("eventId", eventId, "type", type, "payload", payload))).build());
	}

	private List<tools.jackson.databind.JsonNode> answers(long order) {
		return new ArrayList<>(jdbc.queryForList(
				"SELECT payload FROM outbox_event WHERE payload ->> '$.repairOrderId' = ? ORDER BY id", String.class,
				String.valueOf(order))).stream().map(json::readTree).toList();
	}

	private List<String> types(long order) {
		return jdbc.queryForList("SELECT type FROM outbox_event WHERE payload ->> '$.repairOrderId' = ? ORDER BY id",
				String.class, String.valueOf(order));
	}

	private void awaitAnswers(long order, String... types) {
		await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> assertThat(types(order)).containsExactly(types));
	}

	private int available(long part) {
		return get(SAMI, "/api/inventory/parts/" + part).ok().get("available").asInt();
	}

	private int onHand(long part) {
		return get(SAMI, "/api/inventory/parts/" + part).ok().get("onHand").asInt();
	}

}
