package com.garage.workshop.invoice;

import java.time.Instant;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.garage.workshop.common.PageResult;
import com.garage.workshop.common.Paging;
import com.garage.workshop.settings.SettingsService;
import com.garage.workshop.staff.CurrentUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Invoices")
@RestController
@RequestMapping("/api/workshop/invoices")
class InvoiceController {

	private final InvoiceService invoices;
	private final InvoicePdf pdf;
	private final SettingsService settings;

	InvoiceController(InvoiceService invoices, InvoicePdf pdf, SettingsService settings) {
		this.invoices = invoices;
		this.pdf = pdf;
		this.settings = settings;
	}

	@Operation(summary = "Find an invoice by number, client or plate")
	@GetMapping
	@PreAuthorize("hasRole('MANAGER')")
	PageResult<InvoiceService.InvoiceSummary> list(@RequestParam(defaultValue = "") String search,
			@RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to, Paging paging) {
		return invoices.list(search, from, to, paging);
	}

	@Operation(summary = "Invoice details", description = "A mechanic must be the one assigned to the repair.")
	@GetMapping("/{id}")
	InvoiceService.InvoiceDetail detail(@PathVariable long id, JwtAuthenticationToken token) {
		return invoices.detail(id, CurrentUser.of(token));
	}

	@Operation(summary = "Invoice as a PDF file", description = "A mechanic must be the one assigned to the repair.")
	@GetMapping(path = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
	ResponseEntity<byte[]> pdf(@PathVariable long id, JwtAuthenticationToken token) {
		var invoice = invoices.detail(id, CurrentUser.of(token));
		var name = ContentDisposition.attachment().filename(invoice.summary().number() + ".pdf").build();
		return ResponseEntity.ok()
			.header(HttpHeaders.CONTENT_DISPOSITION, name.toString())
			.body(pdf.write(invoice, settings.current()));
	}

}
