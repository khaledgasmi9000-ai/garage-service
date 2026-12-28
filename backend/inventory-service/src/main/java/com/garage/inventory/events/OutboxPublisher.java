package com.garage.inventory.events;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

/**
 * Sends the events of the outbox to RabbitMQ, oldest first. An event is marked as sent once the broker confirms.
 * If the service stops in between, the event is sent again: the receivers ignore repeats.
 */
@Component
public class OutboxPublisher {

	private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

	private record Event(long id, String eventId, String type, String payload, String occurredAt) {
	}

	private final JdbcTemplate jdbc;
	private final RabbitTemplate rabbit;
	private final JsonMapper json;

	OutboxPublisher(JdbcTemplate jdbc, RabbitTemplate rabbit, JsonMapper json) {
		this.jdbc = jdbc;
		this.rabbit = rabbit;
		this.json = json;
	}

	@Scheduled(initialDelayString = "${garage.outbox-delay-ms:500}", fixedDelayString = "${garage.outbox-delay-ms:500}")
	public void publishWaiting() {
		// No transaction here: a slow broker must not hold locks that block the users.
		var waiting = jdbc.query("""
				SELECT id, event_id, type, payload, DATE_FORMAT(occurred_at, '%Y-%m-%dT%H:%i:%s.%fZ') AS occurred_at
				FROM outbox_event WHERE sent_at IS NULL ORDER BY id LIMIT 100""",
				(row, i) -> new Event(row.getLong("id"), row.getString("event_id"), row.getString("type"),
						row.getString("payload"), row.getString("occurred_at")));
		for (var event : waiting) {
			try {
				send(event);
			}
			catch (Exception e) {
				log.warn("Event {} ({}) is not sent yet: {}", event.eventId(), event.type(), e.getMessage());
				return; // Keeps the order: the next ones wait too.
			}
			jdbc.update("UPDATE outbox_event SET sent_at = UTC_TIMESTAMP(3) WHERE id = ?", event.id());
		}
	}

	private void send(Event event) throws Exception {
		byte[] body = json.writeValueAsBytes(Map.of("eventId", event.eventId(), "type", event.type(), "occurredAt",
				event.occurredAt(), "payload", json.readTree(event.payload())));
		var message = MessageBuilder.withBody(body).setContentType(MessageProperties.CONTENT_TYPE_JSON).build();
		var confirmation = new CorrelationData(event.eventId());
		rabbit.send(Messaging.EXCHANGE, event.type(), message, confirmation);
		if (!confirmation.getFuture().get(5, TimeUnit.SECONDS).ack()) {
			throw new IllegalStateException("refused by RabbitMQ");
		}
		if (confirmation.getReturned() != null) {
			throw new IllegalStateException("no queue receives it");
		}
	}

}
