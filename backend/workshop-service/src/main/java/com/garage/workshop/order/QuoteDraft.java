package com.garage.workshop.order;

import java.math.BigDecimal;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Diagnosis and quote lines written by the mechanic. */
record QuoteDraft(
		@NotBlank(message = "Describe the diagnosis.") @Size(max = 2000, message = "The diagnosis is too long.") String diagnosis,
		@Size(max = 100, message = "There are too many lines.") List<@Valid @NotNull(message = CHECK) Line> lines) {

	static final String CHECK = "Check the description, quantity and price of each line.";

	/** For a part, only the id and the quantity count: its name and price come from Inventory. */
	@Schema(name = "QuoteLine")
	record Line(@NotNull(message = CHECK) PriceLine.Type type, Long partId,
			@Size(max = 255, message = CHECK) String description,
			@NotNull(message = CHECK) @Positive(message = CHECK) @Digits(integer = 5, fraction = 3, message = CHECK) BigDecimal quantity,
			@PositiveOrZero(message = CHECK) @Digits(integer = 6, fraction = 3, message = CHECK) BigDecimal unitPrice) {
	}

}
