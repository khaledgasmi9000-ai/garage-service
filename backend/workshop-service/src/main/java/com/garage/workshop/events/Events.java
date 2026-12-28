package com.garage.workshop.events;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.garage.workshop.appointment.Appointment;
import com.garage.workshop.settings.SettingsService;

import tools.jackson.databind.json.JsonMapper;

/**
 * Saves events in the outbox, in the same transaction as the change that caused them.
 * They are listed in docs/04-workflow-and-events.md.
 */
@Component
public class Events {

	private final JdbcTemplate jdbc;
	private final JsonMapper json;
	private final Clock clock;
	private final SettingsService settings;

	Events(JdbcTemplate jdbc, JsonMapper json, Clock clock, SettingsService settings) {
		this.jdbc = jdbc;
		this.json = json;
		this.clock = clock;
		this.settings = settings;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void publish(String type, Map<String, ?> payload) {
		jdbc.update("INSERT INTO outbox_event (event_id, type, payload, occurred_at) VALUES (?, ?, ?, ?)",
				UUID.randomUUID().toString(), type, json.writeValueAsString(payload),
				LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC));
	}

	/** For the events that become an email to the client: adds everything Notification needs to write it. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void publishForClient(String type, Appointment visit, Map<String, ?> details) {
		var shop = settings.current();
		var payload = new LinkedHashMap<String, Object>();
		payload.put("contactName", visit.contactName());
		payload.put("contactEmail", visit.contactEmail());
		payload.put("plateNumber", visit.plateNumber());
		payload.put("title", visit.title());
		payload.put("trackingToken", visit.trackingToken());
		payload.put("shop", Map.of("name", shop.shopName(), "phone", shop.phone(), "currency", shop.currency(),
				"timeZone", shop.timeZone().getId()));
		payload.putAll(details);
		publish(type, payload);
	}

}
