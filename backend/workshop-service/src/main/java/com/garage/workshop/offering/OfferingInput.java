package com.garage.workshop.offering;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

record OfferingInput(
		@NotBlank(message = "Enter a name.") @Size(max = 120, message = "The name is too long.") String name,
		@Size(max = 500, message = "The description is too long.") String description,
		@NotNull(message = "Enter a price above zero.") @Positive(message = "Enter a price above zero.") @Digits(integer = 9, fraction = 3, message = "The price has three decimals at most.") BigDecimal price,
		Boolean active,
		@Size(max = 50, message = "There are too many parts.") List<@Valid @NotNull(message = "Choose a part.") PartInput> parts) {

	record PartInput(@NotNull(message = "Choose a part.") Long partId,
			@NotNull(message = "Check the quantity of each part.") @Positive(message = "Check the quantity of each part.") @Max(value = 1000, message = "Check the quantity of each part.") Integer quantity) {
	}

}
