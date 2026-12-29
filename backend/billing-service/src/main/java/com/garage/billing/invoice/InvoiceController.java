package com.garage.billing.invoice;

import java.time.Instant;
import java.util.List;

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

import com.garage.billing.common.PageResult;
import com.garage.billing.common.Paging;
import com.garage.billing.invoice.InvoiceService.InvoiceDetail;
import com.garage.billing.invoice.InvoiceService.InvoiceSummary;
import com.garage.billing.shop.ShopService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/billing")
class InvoiceController {

	private static final String MECHANIC = "A mechanic must be the one assigned to the repair.";

	record Summary(List<InvoiceService.MonthTotal> months) {
	}

	private final InvoiceService invoices;
	private final InvoicePdf pdf;
	private final ShopService shop;

	InvoiceController(InvoiceService invoices, InvoicePdf pdf, ShopService shop) {
		this.invoices = invoices;
		this.pdf = pdf;
		this.shop = shop;
	}

	// ---- Staff

	@Tag(name = "Invoices")
	@Operation(summary = "Find an invoice by number, client, repair or plate")
	@GetMapping("/invoices")
	@PreAuthorize("hasRole('MANAGER')")
	PageResult<InvoiceSummary> list(@RequestParam(defaultValue = "") String search,
			@RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to, Paging paging) {
		return invoices.list(search, from, to, paging);
	}

	@Tag(name = "Invoices")
	@Operation(summary = "Invoice details", description = MECHANIC)
	@GetMapping("/invoices/{id}")
	InvoiceDetail detail(@PathVariable long id, JwtAuthenticationToken user) {
		return invoices.detail(id, user);
	}

	@Tag(name = "Invoices")
	@Operation(summary = "Invoice as a PDF file", description = MECHANIC)
	@GetMapping(path = "/invoices/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
	ResponseEntity<byte[]> pdf(@PathVariable long id, JwtAuthenticationToken user) {
		return file(invoices.detail(id, user));
	}

	@Tag(name = "Invoices")
	@Operation(summary = "Invoice of a repair, or why there is none yet", description = MECHANIC)
	@GetMapping("/repairs/{repairOrderId}")
	InvoiceService.RepairInvoice ofRepair(@PathVariable long repairOrderId, JwtAuthenticationToken user) {
		return invoices.ofRepair(repairOrderId, user);
	}

	@Tag(name = "Invoices")
	@Operation(summary = "Amounts invoiced in the last six months")
	@GetMapping("/summary")
	@PreAuthorize("hasRole('MANAGER')")
	Summary summary() {
		return new Summary(invoices.lastMonths());
	}

	// ---- Companies

	@Tag(name = "Company portal")
	@Operation(summary = "Find an invoice of the company")
	@GetMapping("/business/invoices")
	@PreAuthorize("hasRole('BUSINESS')")
	PageResult<InvoiceSummary> listOfCompany(@RequestParam(defaultValue = "") String search,
			@RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to, Paging paging,
			JwtAuthenticationToken user) {
		return invoices.listOfCompany(search, from, to, paging, user);
	}

	@Tag(name = "Company portal")
	@Operation(summary = "Details of an invoice of the company")
	@GetMapping("/business/invoices/{id}")
	@PreAuthorize("hasRole('BUSINESS')")
	InvoiceDetail detailForCompany(@PathVariable long id, JwtAuthenticationToken user) {
		return invoices.detailForCompany(id, user);
	}

	@Tag(name = "Company portal")
	@Operation(summary = "Invoice of the company as a PDF file")
	@GetMapping(path = "/business/invoices/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
	@PreAuthorize("hasRole('BUSINESS')")
	ResponseEntity<byte[]> pdfForCompany(@PathVariable long id, JwtAuthenticationToken user) {
		return file(invoices.detailForCompany(id, user));
	}

	private ResponseEntity<byte[]> file(InvoiceDetail invoice) {
		var name = ContentDisposition.attachment().filename(invoice.summary().number() + ".pdf").build();
		return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, name.toString())
			.body(pdf.write(invoice, shop.current()));
	}

}
