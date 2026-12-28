package com.garage.workshop.appointment;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.garage.workshop.common.Problem;

/** Slows down robots on the public form. Counted in memory: a restart starts again from zero. */
@Component
class BookingLimit {

	private static final Duration WINDOW = Duration.ofMinutes(10);

	private final Map<String, Deque<Instant>> requests = new HashMap<>();
	private final int limit;
	private final Clock clock;

	BookingLimit(@Value("${garage.booking-limit}") int limit, Clock clock) {
		this.limit = limit;
		this.clock = clock;
	}

	synchronized void check(String address) {
		Instant now = clock.instant();
		requests.values().forEach(times -> times.removeIf(time -> time.isBefore(now.minus(WINDOW))));
		requests.values().removeIf(Deque::isEmpty);
		var times = requests.computeIfAbsent(address, key -> new ArrayDeque<>());
		if (times.size() >= limit) {
			throw new Problem(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS",
					"Too many requests. Try again in a few minutes, or call us.");
		}
		times.add(now);
	}

}
