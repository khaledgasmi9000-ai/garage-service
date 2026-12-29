package com.garage.workshop.order;

import java.util.Set;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.garage.workshop.common.PageResult;
import com.garage.workshop.common.Paging;
import com.garage.workshop.staff.CurrentUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

/** The service also checks that a mechanic is the one assigned to the order. */
@Tag(name = "Repairs")
@RestController
@RequestMapping("/api/workshop/repair-orders")
class RepairOrderController {

	private final RepairOrderService orders;

	RepairOrderController(RepairOrderService orders) {
		this.orders = orders;
	}

	record Assignment(@NotBlank(message = "Choose a mechanic.") String mechanicId) {
	}

	@Operation(summary = "List the repairs", description = "A mechanic only gets their own.")
	@GetMapping
	PageResult<OrderSummary> list(@RequestParam(defaultValue = "") String search,
			@RequestParam(defaultValue = "") Set<OrderStatus> status, Paging paging, JwtAuthenticationToken token) {
		return orders.list(search, status, paging, CurrentUser.of(token));
	}

	@Operation(summary = "Details, status history and missing parts",
			description = "A mechanic must be the one assigned to the repair.")
	@GetMapping("/{id}")
	OrderDetail detail(@PathVariable long id, JwtAuthenticationToken token) {
		return orders.detail(id, CurrentUser.of(token));
	}

	@Operation(summary = "Assign or reassign a mechanic")
	@PutMapping("/{id}/mechanic")
	@PreAuthorize("hasRole('MANAGER')")
	OrderDetail assign(@PathVariable long id, @Valid @RequestBody Assignment body, JwtAuthenticationToken token) {
		return orders.assign(id, body.mechanicId(), CurrentUser.of(token));
	}

	@Operation(summary = "Submit the diagnosis with parts and labor",
			description = "A mechanic must be the one assigned to the repair.")
	@PostMapping("/{id}/diagnosis")
	@PreAuthorize("hasRole('MECHANIC')")
	OrderDetail diagnose(@PathVariable long id, @Valid @RequestBody QuoteDraft draft, JwtAuthenticationToken token) {
		return orders.diagnose(id, draft, CurrentUser.of(token));
	}

	@Operation(summary = "Change the quote lines", description = "A mechanic must be the one assigned to the repair.")
	@PutMapping("/{id}/quote")
	OrderDetail changeQuote(@PathVariable long id, @Valid @RequestBody QuoteDraft draft,
			JwtAuthenticationToken token) {
		return orders.changeQuote(id, draft, CurrentUser.of(token));
	}

	@Operation(summary = "Send the quote to the client",
			description = "A mechanic must be the one assigned to the repair.")
	@PostMapping("/{id}/quote/send")
	OrderDetail sendQuote(@PathVariable long id, JwtAuthenticationToken token) {
		return orders.sendQuote(id, CurrentUser.of(token));
	}

	@Operation(summary = "Take back a sent quote", description = "A mechanic must be the one assigned to the repair.")
	@PostMapping("/{id}/quote/revise")
	OrderDetail takeBackQuote(@PathVariable long id, JwtAuthenticationToken token) {
		return orders.takeBackQuote(id, CurrentUser.of(token));
	}

	@Operation(summary = "Start the repair", description = "A mechanic must be the one assigned to the repair.")
	@PostMapping("/{id}/start")
	@PreAuthorize("hasRole('MECHANIC')")
	OrderDetail start(@PathVariable long id, JwtAuthenticationToken token) {
		return orders.start(id, CurrentUser.of(token));
	}

	@Operation(summary = "Finish the repair. Billing then makes the invoice",
			description = "A mechanic must be the one assigned to the repair.")
	@PostMapping("/{id}/complete")
	@PreAuthorize("hasRole('MECHANIC')")
	OrderDetail complete(@PathVariable long id, JwtAuthenticationToken token) {
		return orders.complete(id, CurrentUser.of(token));
	}

	@Operation(summary = "Hand over the car")
	@PostMapping("/{id}/deliver")
	@PreAuthorize("hasRole('MANAGER')")
	OrderDetail deliver(@PathVariable long id, JwtAuthenticationToken token) {
		return orders.deliver(id, CurrentUser.of(token));
	}

	@Operation(summary = "Cancel the repair")
	@PostMapping("/{id}/cancel")
	@PreAuthorize("hasRole('MANAGER')")
	OrderDetail cancel(@PathVariable long id, JwtAuthenticationToken token) {
		return orders.cancel(id, CurrentUser.of(token));
	}

}
