package com.garage.billing.invoice;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.garage.billing.client.ClientService;
import com.garage.billing.client.ClientService.ClientUpdated;
import com.garage.billing.events.Inbox;
import com.garage.billing.events.Messaging;
import com.garage.billing.shop.ShopService;
import com.garage.billing.shop.ShopService.ShopUpdated;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Learns from Workshop all that the invoices need. Billing never calls another service. */
@Component
class EventListener {

	private final JsonMapper json;
	private final Inbox inbox;
	private final BillingService billing;
	private final ClientService clients;
	private final ShopService shop;
	private final TransactionTemplate transaction;

	EventListener(JsonMapper json, Inbox inbox, BillingService billing, ClientService clients, ShopService shop,
			TransactionTemplate transaction) {
		this.json = json;
		this.inbox = inbox;
		this.billing = billing;
		this.clients = clients;
		this.shop = shop;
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

	private void handle(String type, JsonNode payload) {
		switch (type) {
			case "shop.updated" -> shop.update(json.treeToValue(payload, ShopUpdated.class));
			case "client.updated" -> clients.update(json.treeToValue(payload, ClientUpdated.class));
			case "repair.completed" -> {
				// Already there: its invoice was moved from Workshop, which announced it in the old format.
				if (!billing.knows(payload.get("repairOrderId").asLong())) {
					billing.repairCompleted(json.treeToValue(payload, RepairCompleted.class));
				}
			}
			default -> throw new IllegalArgumentException("Unexpected event " + type);
		}
	}

}
