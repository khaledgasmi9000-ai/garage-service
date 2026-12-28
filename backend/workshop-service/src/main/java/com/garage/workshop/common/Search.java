package com.garage.workshop.common;

import java.time.Instant;
import java.util.Locale;

/** Prepares search texts and dates for the queries. */
public final class Search {

	private static final Instant LAST_DAY = Instant.parse("9999-12-31T00:00:00Z");

	private Search() {
	}

	/** Ignores spaces, dashes and the TU part, so "142 3856" finds "142 TU 3856". The queries do the same. */
	public static String key(String text) {
		return text.toLowerCase(Locale.ROOT).replaceAll("tu|تونس|[\\s-]", "");
	}

	public static Instant from(Instant date) {
		return date == null ? Instant.EPOCH : date;
	}

	public static Instant to(Instant date) {
		return date == null ? LAST_DAY : date;
	}

}
