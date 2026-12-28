package com.garage.workshop.customer;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.garage.workshop.common.PageResult;
import com.garage.workshop.common.Paging;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/workshop/customers")
@PreAuthorize("hasRole('MANAGER')")
class CustomerController {

	private final CustomerService customers;

	CustomerController(CustomerService customers) {
		this.customers = customers;
	}

	@GetMapping
	PageResult<CustomerService.CustomerRow> list(@RequestParam(defaultValue = "") String search, Paging paging) {
		return customers.list(search, paging);
	}

	@GetMapping("/{id}")
	CustomerService.CustomerDetail detail(@PathVariable long id) {
		return customers.detail(id);
	}

	@PutMapping("/{id}")
	CustomerService.CustomerDetail change(@PathVariable long id,
			@Valid @RequestBody CustomerService.CustomerInput input) {
		return customers.change(id, input);
	}

}
