package com.garage.workshop.business;

import java.util.List;
import java.util.Set;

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

import com.garage.workshop.common.PageResult;
import com.garage.workshop.common.Paging;
import com.garage.workshop.order.OrderStatus;
import com.garage.workshop.tracking.QuoteAnswer;
import com.garage.workshop.tracking.TrackingService.Tracking;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Company portal")
@RestController
@RequestMapping("/api/business")
@PreAuthorize("hasRole('BUSINESS')")
class BusinessController {

	private final BusinessService business;

	BusinessController(BusinessService business) {
		this.business = business;
	}

	@Operation(summary = "Signed-in user and their company")
	@GetMapping("/me")
	BusinessService.Me me(JwtAuthenticationToken token) {
		return business.me(BusinessUser.of(token));
	}

	@Operation(summary = "Vehicles of the company")
	@GetMapping("/vehicles")
	List<BusinessService.CompanyVehicle> vehicles(JwtAuthenticationToken token) {
		return business.vehicles(BusinessUser.of(token));
	}

	@Operation(summary = "Visits that have not started yet")
	@GetMapping("/appointments")
	List<BusinessService.CompanyVisit> visits(JwtAuthenticationToken token) {
		return business.visits(BusinessUser.of(token));
	}

	@Operation(summary = "Book a visit", description = "The signed-in user receives the emails about it.")
	@PostMapping("/appointments")
	@ResponseStatus(HttpStatus.CREATED)
	void book(@Valid @RequestBody BusinessService.CompanyBooking body, JwtAuthenticationToken token) {
		business.book(body, BusinessUser.of(token));
	}

	@Operation(summary = "Find a repair of the company by order or plate number")
	@GetMapping("/repair-orders")
	PageResult<BusinessService.CompanyOrder> orders(@RequestParam(defaultValue = "") String search,
			@RequestParam(defaultValue = "") Set<OrderStatus> status, Paging paging, JwtAuthenticationToken token) {
		return business.orders(search, status, paging, BusinessUser.of(token));
	}

	@Operation(summary = "Status, vehicle, quote and total of a repair")
	@GetMapping("/repair-orders/{id}")
	Tracking order(@PathVariable long id, JwtAuthenticationToken token) {
		return business.order(id, BusinessUser.of(token));
	}

	@Operation(summary = "Approve the quote")
	@PostMapping("/repair-orders/{id}/quote/approve")
	Tracking approve(@PathVariable long id, @Valid @RequestBody QuoteAnswer.Approval body,
			JwtAuthenticationToken token) {
		return business.approve(id, body.revision(), BusinessUser.of(token));
	}

	@Operation(summary = "Refuse the quote")
	@PostMapping("/repair-orders/{id}/quote/refuse")
	Tracking refuse(@PathVariable long id, @Valid @RequestBody QuoteAnswer.Refusal body,
			JwtAuthenticationToken token) {
		return business.refuse(id, body.revision(), body.reason(), BusinessUser.of(token));
	}

}
