package com.garage.inventory.events;

import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

/** Saves events in the outbox, in the same transaction as the change that caused them. */
@Component
public class Events {

	private final JdbcTemplate jdbc;
	private final JsonMapper json;

	Events(JdbcTemplate jdbc, JsonMapper json) {
		this.jdbc = jdbc;
		this.json = json;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void publish(String type, Map<String, ?> payload) {
		jdbc.update("INSERT INTO outbox_event (event_id, type, payload, occurred_at) VALUES (?, ?, ?, UTC_TIMESTAMP(3))",
				UUID.randomUUID().toString(), type, json.writeValueAsString(payload));
	}

}
