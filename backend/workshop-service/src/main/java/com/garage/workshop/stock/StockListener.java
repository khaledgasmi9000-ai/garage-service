package com.garage.workshop.stock;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.garage.workshop.events.Inbox;
import com.garage.workshop.events.Messaging;
import com.garage.workshop.order.RepairOrderService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Answers of Inventory to the parts.requested events. */
@Component
class StockListener {

	private final JsonMapper json;
	private final Inbox inbox;
	private final RepairOrderService orders;
	private final TransactionTemplate transaction;

	StockListener(JsonMapper json, Inbox inbox, RepairOrderService orders, TransactionTemplate transaction) {
		this.json = json;
		this.inbox = inbox;
		this.orders = orders;
		this.transaction = transaction;
	}

	@RabbitListener(queues = Messaging.QUEUE)
	void receive(Message message) {
		JsonNode event = json.readTree(message.getBody());
		transaction.executeWithoutResult(status -> {
			if (inbox.isNew(event.get("eventId").asString())) {
				handle(event.get("type").asString(), event.get("payload"));
			}
		});
	}

	private void handle(String type, JsonNode answer) {
		long order = answer.get("repairOrderId").asLong();
		switch (type) {
			case "parts.reserved" -> orders.partsReserved(order);
			case "parts.unavailable" -> orders.partsMissing(order,
					answer.get("missing").valueStream().map(JsonNode::asString).toList());
			default -> throw new IllegalArgumentException("Unexpected event " + type);
		}
	}

}
