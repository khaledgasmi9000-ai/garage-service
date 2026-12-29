package com.garage.workshop.tracking;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Answer of a client to a quote. The revision proves that they saw the present version. */
public interface QuoteAnswer {

	String REVISION = "Say which version of the quote you answer.";

	record Approval(@NotNull(message = REVISION) Integer revision) {
	}

	record Refusal(@NotNull(message = REVISION) Integer revision,
			@Size(max = 500, message = "The reason is too long.") String reason) {
	}

}
