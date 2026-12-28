package com.garage.inventory.events;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** RabbitMQ may deliver an event twice. The second one is recognised by its id and ignored. */
@Component
public class Inbox {

	private final JdbcTemplate jdbc;

	Inbox(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** Part of the transaction that handles the event: if it fails, the event stays new. */
	@Transactional(propagation = Propagation.MANDATORY)
	public boolean isNew(String eventId) {
		return jdbc.update("INSERT IGNORE INTO processed_event (event_id, processed_at) VALUES (?, UTC_TIMESTAMP(3))",
				eventId) == 1;
	}

}
