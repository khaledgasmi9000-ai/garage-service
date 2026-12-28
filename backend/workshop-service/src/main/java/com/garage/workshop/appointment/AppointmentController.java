package com.garage.workshop.appointment;

import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.garage.workshop.appointment.AppointmentService.AppointmentView;
import com.garage.workshop.common.PageResult;
import com.garage.workshop.common.Paging;
import com.garage.workshop.order.OrderDetail;
import com.garage.workshop.staff.CurrentUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Tag(name = "Appointments")
@RestController
@RequestMapping("/api/workshop/appointments")
@PreAuthorize("hasRole('MANAGER')")
class AppointmentController {

	private final AppointmentService appointments;

	AppointmentController(AppointmentService appointments) {
		this.appointments = appointments;
	}

	record Confirmation(@NotNull(message = "Choose a time.") Instant scheduledAt) {
	}

	record Rejection(@Size(max = 500, message = "The reason is too long.") String reason) {
	}

	@Operation(summary = "List the visits. Those needing an action come first")
	@GetMapping
	PageResult<AppointmentView> list(@RequestParam(required = false) Instant from,
			@RequestParam(required = false) Instant to, Paging paging) {
		return appointments.list(from, to, paging);
	}

	@Operation(summary = "Add a walk-in")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	AppointmentView walkIn(@Valid @RequestBody BookingRequest request) {
		return appointments.walkIn(request);
	}

	@Operation(summary = "Set the final time")
	@PostMapping("/{id}/confirm")
	AppointmentView confirm(@PathVariable long id, @Valid @RequestBody Confirmation body) {
		return appointments.confirm(id, body.scheduledAt());
	}

	@Operation(summary = "Reject the request")
	@PostMapping("/{id}/reject")
	AppointmentView reject(@PathVariable long id, @Valid @RequestBody Rejection body) {
		return appointments.reject(id, body.reason());
	}

	@Operation(summary = "Cancel a confirmed visit")
	@PostMapping("/{id}/cancel")
	AppointmentView cancel(@PathVariable long id) {
		return appointments.cancel(id);
	}

	@Operation(summary = "Check in the car and open its repair order")
	@PostMapping("/{id}/check-in")
	OrderDetail checkIn(@PathVariable long id, @Valid @RequestBody AppointmentService.CheckIn body,
			JwtAuthenticationToken token) {
		return appointments.checkIn(id, body, CurrentUser.of(token));
	}

}
