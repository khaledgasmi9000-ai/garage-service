package com.garage.workshop.invoice;

import java.time.Instant;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.garage.workshop.common.PageResult;
import com.garage.workshop.common.Paging;
import com.garage.workshop.staff.CurrentUser;

@RestController
@RequestMapping("/api/workshop/invoices")
class InvoiceController {

	private final InvoiceService invoices;

	InvoiceController(InvoiceService invoices) {
		this.invoices = invoices;
	}

	@GetMapping
	@PreAuthorize("hasRole('MANAGER')")
	PageResult<InvoiceService.InvoiceSummary> list(@RequestParam(defaultValue = "") String search,
			@RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to, Paging paging) {
		return invoices.list(search, from, to, paging);
	}

	@GetMapping("/{id}")
	InvoiceService.InvoiceDetail detail(@PathVariable long id, JwtAuthenticationToken token) {
		return invoices.detail(id, CurrentUser.of(token));
	}

}
