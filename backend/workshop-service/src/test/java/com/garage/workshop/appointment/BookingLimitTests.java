package com.garage.workshop.appointment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.garage.workshop.common.Problem;

class BookingLimitTests {

	private Instant now = Instant.EPOCH;
	private final Clock clock = ((InstantSource) () -> now).withZone(ZoneOffset.UTC);

	@Test
	void eachAddressHasItsOwnLimitForTenMinutes() {
		var limit = new BookingLimit(2, clock);
		limit.check("10.0.0.1");
		limit.check("10.0.0.1");

		assertThatThrownBy(() -> limit.check("10.0.0.1")).isInstanceOf(Problem.class);
		assertThatCode(() -> limit.check("10.0.0.2")).doesNotThrowAnyException();

		now = now.plus(Duration.ofMinutes(11));
		assertThatCode(() -> limit.check("10.0.0.1")).doesNotThrowAnyException();
	}

}
