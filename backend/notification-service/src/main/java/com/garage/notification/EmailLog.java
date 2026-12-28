package com.garage.notification;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
class EmailLog {

	private static final int MAX_ERROR = 500;

	private final JdbcTemplate jdbc;

	EmailLog(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	void sent(String eventId, String type, Email email) {
		save(eventId, type, email, "SENT", null);
	}

	/** In its own transaction: the one of the event is undone, so that it can be tried again. */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void failed(String eventId, String type, Email email, String error) {
		save(eventId, type, email, "FAILED",
				error == null || error.length() <= MAX_ERROR ? error : error.substring(0, MAX_ERROR));
	}

	private void save(String eventId, String type, Email email, String status, String error) {
		jdbc.update("""
				INSERT INTO email_log (event_id, event_type, recipient, subject, status, error, sent_at)
				VALUES (?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(3))""", eventId, type, email.to(), email.subject(), status,
				error);
	}

}
