package com.garage.workshop.common;

import java.time.Clock;
import java.time.Year;
import java.time.ZoneId;
import java.util.Locale;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Gives numbers such as INV-2027-0001. They follow each other without a gap, and restart every year. */
@Component
public class DocumentNumbers {

	private final JdbcTemplate jdbc;
	private final Clock clock;

	DocumentNumbers(JdbcTemplate jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	/** Part of the caller's transaction: if it fails, the number is given again. */
	@Transactional(propagation = Propagation.MANDATORY)
	public String next(String prefix, ZoneId zone) {
		String series = prefix + "-" + Year.now(clock.withZone(zone));
		jdbc.update("""
				INSERT INTO document_number (series, last_number) VALUES (?, 1)
				ON DUPLICATE KEY UPDATE last_number = last_number + 1""", series);
		Long number = jdbc.queryForObject("SELECT last_number FROM document_number WHERE series = ?", Long.class,
				series);
		return String.format(Locale.ROOT, "%s-%04d", series, number);
	}

}
