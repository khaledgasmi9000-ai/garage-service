package com.garage.inventory.reservation;

import java.util.stream.StreamSupport;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.garage.inventory.events.Inbox;
import com.garage.inventory.events.Messaging;
import com.garage.inventory.reservation.Reservation.Line;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reacts to what happens to the repair orders in Workshop. */
@Component
class OrderListener {

	private final JsonMapper json;
	private final Inbox inbox;
	private final ReservationService reservations;
	private final TransactionTemplate transaction;

	OrderListener(JsonMapper json, Inbox inbox, ReservationService reservations, TransactionTemplate transaction) {
		this.json = json;
		this.inbox = inbox;
		this.reservations = reservations;
		this.transaction = transaction;
	}

	@RabbitListener(queues = Messaging.QUEUE)
	void receive(Message message) {
		JsonNode event = json.readTree(message.getBody());
		String type = event.get("type").asString();
		transaction.executeWithoutResult(status -> {
			if (inbox.isNew(event.get("eventId").asString())) {
				handle(type, event.get("payload"));
			}
		});
		if (type.equals("order.cancelled")) {
			reservations.retryPending(); // Another order may be waiting for these parts.
		}
	}

	private void handle(String type, JsonNode order) {
		long id = order.get("repairOrderId").asLong();
		switch (type) {
			case "parts.requested" -> reservations.request(id, order.get("orderNumber").asString(),
					StreamSupport.stream(order.get("parts").spliterator(), false)
						.map(line -> new Line(line.get("partId").asLong(), line.get("quantity").asInt()))
						.toList());
			case "repair.completed" -> reservations.consume(id);
			case "order.cancelled" -> reservations.release(id);
			default -> throw new IllegalArgumentException("Unexpected event " + type);
		}
	}

}
