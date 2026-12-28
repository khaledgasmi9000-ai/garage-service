package com.garage.workshop.invoice;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.garage.workshop.common.DocumentNumbers;
import com.garage.workshop.common.PageResult;
import com.garage.workshop.common.Paging;
import com.garage.workshop.common.Problem;
import com.garage.workshop.common.Search;
import com.garage.workshop.order.PriceLine;
import com.garage.workshop.order.RepairOrder;
import com.garage.workshop.settings.SettingsService;
import com.garage.workshop.staff.CurrentUser;

@Service
@Transactional(readOnly = true)
public class InvoiceService {

	record InvoiceSummary(long id, String number, long repairOrderId, String orderNumber, String customerName,
			String plateNumber, BigDecimal total, Instant issuedAt) {

		static InvoiceSummary of(Invoice i) {
			return new InvoiceSummary(i.id(), i.number(), i.repairOrder().id(), i.repairOrder().number(),
					i.customerName(), i.plateNumber(), i.total(), i.issuedAt());
		}

	}

	record InvoiceDetail(@JsonUnwrapped InvoiceSummary summary, String customerEmail, String customerPhone,
			String vehicle, List<PriceLine> lines, BigDecimal subtotal, BigDecimal taxRate, BigDecimal taxAmount) {
	}

	/** @param total tax included */
	public record Amount(Instant issuedAt, BigDecimal total) {
	}

	private final InvoiceRepository invoices;
	private final DocumentNumbers numbers;
	private final SettingsService settings;
	private final Clock clock;

	InvoiceService(InvoiceRepository invoices, DocumentNumbers numbers, SettingsService settings, Clock clock) {
		this.invoices = invoices;
		this.numbers = numbers;
		this.settings = settings;
		this.clock = clock;
	}

	PageResult<InvoiceSummary> list(String search, Instant from, Instant to, Paging paging) {
		return PageResult.of(
				invoices.search(Search.key(search), Search.from(from), Search.to(to), paging.request()),
				InvoiceSummary::of);
	}

	InvoiceDetail detail(long id, CurrentUser user) {
		var i = invoices.findById(id).orElseThrow(Problem::notFound);
		if (!user.isManager() && !i.repairOrder().isAssignedTo(user)) {
			throw Problem.forbidden();
		}
		return new InvoiceDetail(InvoiceSummary.of(i), i.customerEmail(), i.customerPhone(), i.vehicle(),
				List.copyOf(i.lines()), i.subtotal(), i.taxRate(), i.taxAmount());
	}

	/** Part of the transaction that completes the repair. */
	@Transactional(propagation = Propagation.MANDATORY)
	public Invoice issue(RepairOrder order) {
		return invoices.save(new Invoice(numbers.next("INV", settings.current().timeZone()), order, clock.instant()));
	}

	public List<Amount> amountsSince(Instant from) {
		return invoices.amountsSince(from);
	}

	public Optional<Invoice> forOrder(long orderId) {
		return invoices.findByRepairOrderId(orderId);
	}

	public Long idForOrder(long orderId) {
		return forOrder(orderId).map(Invoice::id).orElse(null);
	}

}
