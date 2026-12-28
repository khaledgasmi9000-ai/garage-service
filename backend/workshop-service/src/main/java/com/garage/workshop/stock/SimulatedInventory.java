package com.garage.workshop.stock;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.StreamSupport;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.garage.workshop.common.Problem;
import com.garage.workshop.order.RepairOrderService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stands in for the Inventory service and for RabbitMQ. To be deleted when they are connected.
 * It knows the parts of the demo, and answers the parts.requested events waiting in the outbox.
 * Everything is in stock except the timing belt kit, so that both answers can be tried.
 */
@Component
public class SimulatedInventory implements PartCatalog {

	private static final Logger log = LoggerFactory.getLogger(SimulatedInventory.class);

	private static final long OUT_OF_STOCK = 6;

	private static final List<Part> PARTS = List.of(
			part(1, "Engine oil 5W-30, 5 L", "78"),
			part(2, "Oil filter", "14.5"),
			part(3, "Air filter", "22"),
			part(4, "Front brake pads, set", "65"),
			part(5, "Front brake disc", "92"),
			part(OUT_OF_STOCK, "Timing belt kit", "210"),
			part(7, "Battery 60 Ah", "245"),
			part(8, "Spark plug", "11.8"),
			part(9, "Wiper blades, pair", "28"),
			part(10, "Coolant, 5 L", "32"));

	private record Request(long id, String payload) {
	}

	private final JdbcTemplate jdbc;
	private final JsonMapper json;
	private final TransactionTemplate transaction;
	private final RepairOrderService orders;

	SimulatedInventory(JdbcTemplate jdbc, JsonMapper json, TransactionTemplate transaction,
			@Lazy RepairOrderService orders) {
		this.jdbc = jdbc;
		this.json = json;
		this.transaction = transaction;
		this.orders = orders;
	}

	private static Part part(long id, String name, String price) {
		return new Part(id, name, new BigDecimal(price));
	}

	@Override
	public Part part(long id) {
		return PARTS.stream()
			.filter(part -> part.id() == id)
			.findFirst()
			.orElseThrow(() -> Problem.invalid("This part does not exist."));
	}

	@Scheduled(initialDelayString = "${garage.stock-reply-ms:1000}", fixedDelayString = "${garage.stock-reply-ms:1000}")
	public void answerRequests() {
		var waiting = jdbc.query(
				"SELECT id, payload FROM outbox_event WHERE type = 'parts.requested' AND sent_at IS NULL ORDER BY id",
				(row, i) -> new Request(row.getLong("id"), row.getString("payload")));
		for (var request : waiting) {
			try {
				transaction.executeWithoutResult(status -> answer(request));
			}
			catch (RuntimeException e) {
				log.warn("Request {} is tried again in a second: {}", request.id(), e.getMessage());
			}
		}
	}

	private void answer(Request request) {
		int mine = jdbc.update("UPDATE outbox_event SET sent_at = UTC_TIMESTAMP(3) WHERE id = ? AND sent_at IS NULL",
				request.id());
		if (mine == 0) {
			return;
		}
		JsonNode event = json.readTree(request.payload());
		var missing = StreamSupport.stream(event.get("parts").spliterator(), false)
			.filter(line -> line.get("partId").asLong() == OUT_OF_STOCK)
			.map(line -> line.get("quantity").asInt() + " × " + part(OUT_OF_STOCK).name())
			.toList();
		long orderId = event.get("repairOrderId").asLong();
		if (missing.isEmpty()) {
			orders.partsReserved(orderId);
		}
		else {
			orders.partsMissing(orderId, missing);
		}
	}

}
