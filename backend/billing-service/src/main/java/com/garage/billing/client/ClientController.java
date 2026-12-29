package com.garage.billing.client;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.garage.billing.common.Problem;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

@Tag(name = "Billing of the companies")
@RestController
@RequestMapping("/api/billing/clients/{customerId}")
@PreAuthorize("hasRole('MANAGER')")
class ClientController {

	record Billing(@NotNull(message = "Choose when the invoices are made.") BillingMode mode) {
	}

	private final ClientService clients;

	ClientController(ClientService clients) {
		this.clients = clients;
	}

	@Operation(summary = "When a company gets its invoices")
	@GetMapping
	Billing billing(@PathVariable long customerId) {
		return new Billing(clients.company(customerId).orElseThrow(Problem::notFound).mode());
	}

	@Operation(summary = "Choose one invoice per repair or per month",
			description = "Repairs already waiting for the monthly invoice stay on it.")
	@PutMapping
	Billing change(@PathVariable long customerId, @Valid @RequestBody Billing billing) {
		return new Billing(clients.change(customerId, billing.mode()));
	}

}
