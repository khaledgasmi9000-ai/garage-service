package com.garage.workshop.customer;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.garage.workshop.common.PageResult;
import com.garage.workshop.common.Paging;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Customers")
@RestController
@RequestMapping("/api/workshop/customers")
@PreAuthorize("hasRole('MANAGER')")
class CustomerController {

	private final CustomerService customers;

	CustomerController(CustomerService customers) {
		this.customers = customers;
	}

	@Operation(summary = "Find a customer")
	@GetMapping
	PageResult<CustomerService.CustomerRow> list(@RequestParam(defaultValue = "") String search, Paging paging) {
		return customers.list(search, paging);
	}

	@Operation(summary = "Customer with vehicles and past repairs")
	@GetMapping("/{id}")
	CustomerService.CustomerDetail detail(@PathVariable long id) {
		return customers.detail(id);
	}

	@Operation(summary = "Add a company",
			description = "Its number is then given to its accounts in Keycloak. Individuals are added at check-in.")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	CustomerService.CustomerDetail addCompany(@Valid @RequestBody CustomerService.CustomerInput input) {
		return customers.addCompany(input);
	}

	@Operation(summary = "Correct the contact details, or turn the customer into a company",
			description = "Every account of a company sees the whole history of the customer. A new email renews the private links of open repairs.")
	@PutMapping("/{id}")
	CustomerService.CustomerDetail change(@PathVariable long id,
			@Valid @RequestBody CustomerService.CustomerInput input) {
		return customers.change(id, input);
	}

}
