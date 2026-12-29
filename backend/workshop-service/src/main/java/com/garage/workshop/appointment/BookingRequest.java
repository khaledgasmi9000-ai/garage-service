package com.garage.workshop.appointment;

import java.time.Instant;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The booking form, also used by the manager for a walk-in.
 *
 * @param website hidden field that only bots fill in
 */
public record BookingRequest(@NotNull(message = REQUIRED) BookingType type,
		@Size(max = 20, message = "Choose 20 services at most.") List<@NotNull(message = REQUIRED) Long> serviceIds,
		@Size(max = 1000, message = "The description of the problem is too long.") String problem,
		@NotBlank(message = REQUIRED) @Size(max = 120, message = "The name is too long.") String contactName,
		@NotBlank(message = REQUIRED) @Email(regexp = "\\s*\\S+@\\S+\\.\\S+\\s*", message = "The email address is not valid.") @Size(max = 255, message = "The email address is too long.") String contactEmail,
		@NotBlank(message = REQUIRED) @Size(max = 30, message = "The phone number is too long.") String contactPhone,
		@NotBlank(message = REQUIRED) @Size(max = 30, message = "The number plate is too long.") String plateNumber,
		@NotBlank(message = REQUIRED) @Size(max = 60, message = "The make is too long.") String make,
		@NotBlank(message = REQUIRED) @Size(max = 60, message = "The model is too long.") String model,
		Instant preferredAt, @Schema(hidden = true) String website) {

	static final String REQUIRED = "Fill in all the required fields.";

}
