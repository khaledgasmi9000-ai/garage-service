package com.garage.workshop.appointment;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/** The public form. The answer never holds the private link: it is only sent by email. */
@Tag(name = "Client site")
@RestController
class BookingController {

	private final AppointmentService appointments;
	private final BookingLimit limit;

	BookingController(AppointmentService appointments, BookingLimit limit) {
		this.appointments = appointments;
		this.limit = limit;
	}

	@Operation(summary = "Send the booking form",
			description = "`FIXED_PRICE` needs one or more `serviceIds`, `DIAGNOSIS` needs a `problem`. The private link is only sent by email.")
	@PostMapping("/api/public/appointments")
	@ResponseStatus(HttpStatus.CREATED)
	void book(@Valid @RequestBody BookingRequest request, HttpServletRequest http) {
		if (request.website() != null && !request.website().isBlank()) {
			return; // A bot filled in the hidden field: pretend it worked.
		}
		limit.check(clientAddress(http));
		appointments.book(request);
	}

	/** The gateway adds the address it saw at the end. What comes before was sent by the client. */
	private static String clientAddress(HttpServletRequest http) {
		String forwarded = http.getHeader("X-Forwarded-For");
		return forwarded == null ? http.getRemoteAddr()
				: forwarded.substring(forwarded.lastIndexOf(',') + 1).trim();
	}

}
