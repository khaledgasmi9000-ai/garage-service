package com.garage.workshop.tracking;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** Opening the link changes nothing, because email scanners open links too. An answer needs a POST. */
@Tag(name = "Client site")
@RestController
@RequestMapping("/api/public/tracking/{token}")
class TrackingController {

	private final TrackingService tracking;

	TrackingController(TrackingService tracking) {
		this.tracking = tracking;
	}

	@Operation(summary = "Status, vehicle, quote and total to pay")
	@GetMapping
	TrackingService.Tracking track(@PathVariable String token) {
		return tracking.track(token);
	}

	@Operation(summary = "Approve the quote")
	@PostMapping("/quote/approve")
	TrackingService.Tracking approve(@PathVariable String token, @Valid @RequestBody QuoteAnswer.Approval body) {
		return tracking.approve(token, body.revision());
	}

	@Operation(summary = "Refuse the quote")
	@PostMapping("/quote/refuse")
	TrackingService.Tracking refuse(@PathVariable String token, @Valid @RequestBody QuoteAnswer.Refusal body) {
		return tracking.refuse(token, body.revision(), body.reason());
	}

}
