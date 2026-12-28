package com.garage.workshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;

import com.garage.workshop.events.Messaging;
import com.garage.workshop.events.OutboxPublisher;

import tools.jackson.databind.JsonNode;

/** The exchange with Inventory, on a real RabbitMQ. */
class MessagingTests extends ApiTest {

	@Autowired
	OutboxPublisher publisher;
	@Autowired
	RabbitTemplate rabbit;

	@BeforeEach
	void signIn() {
		staffSignIn();
	}

	@Test
	void eventsAreSentOnceInOrder() {
		var copy = new Queue("test.copy");
		var admin = new RabbitAdmin(rabbit);
		admin.declareQueue(copy);
		admin.declareBinding(BindingBuilder.bind(copy).to(new TopicExchange(Messaging.EXCHANGE)).with("#"));

		checkIn(book("600 TU 1", "", service("Messaging", "10", 1)), SAMI);
		publisher.publishWaiting();
		publisher.publishWaiting();

		var received = new java.util.ArrayList<JsonNode>();
		for (Message m = rabbit.receive("test.copy", 1000); m != null; m = rabbit.receive("test.copy", 300)) {
			received.add(json.readTree(m.getBody()));
		}
		assertThat(received.stream().map(event -> event.get("eventId").asString())).doesNotHaveDuplicates();
		var mine = received.stream().filter(e -> e.at("/payload/plateNumber").asString("").equals("600 TU 1")).toList();
		assertThat(mine.stream().map(event -> event.get("type").asString()))
			.containsExactly("appointment.requested", "appointment.confirmed");
		assertThat(mine.getFirst().get("occurredAt").asString()).matches("\\d{4}-\\d\\d-\\d\\dT.*Z");
		assertThat(received.getLast().get("type").asString()).isEqualTo("parts.requested");
	}

	@Test
	void aRepeatedAnswerIsHandledOnce() {
		String order = checkIn(book("601 TU 1", "", service("Messaging 2", "10", 1)), SAMI);
		long id = Long.parseLong(order.substring(order.lastIndexOf('/') + 1));
		String eventId = UUID.randomUUID().toString();

		answer(eventId, "parts.unavailable", Map.of("repairOrderId", id, "missing", List.of("1 × Oil filter")));
		await().atMost(Duration.ofSeconds(10)).until(() -> statusOf(order).equals("WAITING_PARTS"));
		answer(UUID.randomUUID().toString(), "parts.reserved", Map.of("repairOrderId", id));
		await().atMost(Duration.ofSeconds(10)).until(() -> statusOf(order).equals("READY_FOR_REPAIR"));

		answer(eventId, "parts.unavailable", Map.of("repairOrderId", id, "missing", List.of("1 × Oil filter")));
		await().during(Duration.ofSeconds(1)).atMost(Duration.ofSeconds(3))
			.until(() -> statusOf(order).equals("READY_FOR_REPAIR"));
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM processed_event WHERE event_id = ?", Integer.class, eventId))
			.isEqualTo(1);
	}

	@Test
	void anEventThatKeepsFailingIsPutAside() {
		answer(UUID.randomUUID().toString(), "parts.reserved", Map.of("repairOrderId", 999_999));

		assertThat(rabbit.receive(Messaging.QUEUE + ".dlq", 15_000)).isNotNull();
	}

	private void answer(String eventId, String type, Map<String, ?> payload) {
		rabbit.send(Messaging.EXCHANGE, type, MessageBuilder
			.withBody(json.writeValueAsBytes(Map.of("eventId", eventId, "type", type, "payload", payload))).build());
	}

}
