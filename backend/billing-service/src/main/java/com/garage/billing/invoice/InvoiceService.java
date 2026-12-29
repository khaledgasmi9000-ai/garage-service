package com.garage.billing.invoice;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.IntStream;

import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.garage.billing.client.ClientService;
import com.garage.billing.common.PageResult;
import com.garage.billing.common.Paging;
import com.garage.billing.common.Problem;
import com.garage.billing.common.Search;
import com.garage.billing.shop.ShopService;

/** Reads the invoices, for the staff and for the companies. */
@Service
@Transactional(readOnly = true)
class InvoiceService {

	private static final int MONTHS = 6;

	/**
	 * @param month null for the invoice of one repair
	 * @param repairs number of repairs
	 * @param repairOrderId like the two next ones, null for a monthly invoice
	 */
	record InvoiceSummary(long id, String number, String month, int repairs, Long repairOrderId, String orderNumber,
			String plateNumber, String customerName, BigDecimal total, Instant issuedAt) {

		static InvoiceSummary of(Invoice i) {
			var only = i.month() == null ? i.repairs().getFirst() : null;
			return new InvoiceSummary(i.id(), i.number(), i.month(), i.repairs().size(),
					only == null ? null : only.repairOrderId(), only == null ? null : only.orderNumber(),
					only == null ? null : only.plateNumber(), i.customerName(), i.total(), i.issuedAt());
		}

	}

	record InvoiceRepair(long repairOrderId, String orderNumber, String plateNumber, String vehicle,
			Instant completedAt, List<PriceLine> lines, BigDecimal subtotal) {

		static InvoiceRepair of(BilledRepair r) {
			return new InvoiceRepair(r.repairOrderId(), r.orderNumber(), r.plateNumber(), r.vehicle(),
					r.completedAt(), List.copyOf(r.lines()), r.subtotal());
		}

	}

	record InvoiceDetail(@JsonUnwrapped InvoiceSummary summary, String customerEmail, String customerPhone,
			String taxNumber, String address, List<InvoiceRepair> details, BigDecimal subtotal, BigDecimal taxRate,
			BigDecimal taxAmount) {

		static InvoiceDetail of(Invoice i) {
			return new InvoiceDetail(InvoiceSummary.of(i), i.customerEmail(), i.customerPhone(), i.taxNumber(),
					i.address(), i.repairs().stream().map(InvoiceRepair::of).toList(), i.subtotal(), i.taxRate(),
					i.taxAmount());
		}

	}

	/** What the page of a repair shows. PREPARING also when Billing does not know the repair yet. */
	enum State {

		PREPARING, MONTHLY, ISSUED

	}

	/** @param invoiceId null when there is none, or when this person may not open it */
	record RepairInvoice(State state, Long invoiceId, String number) {
	}

	/** @param total tax included */
	record MonthTotal(YearMonth month, long invoices, BigDecimal total) {
	}

	private final InvoiceRepository invoices;
	private final BilledRepairRepository repairs;
	private final ClientService clients;
	private final ShopService shop;
	private final Clock clock;

	InvoiceService(InvoiceRepository invoices, BilledRepairRepository repairs, ClientService clients, ShopService shop,
			Clock clock) {
		this.invoices = invoices;
		this.repairs = repairs;
		this.clients = clients;
		this.shop = shop;
		this.clock = clock;
	}

	// ---- Staff

	PageResult<InvoiceSummary> list(String search, Instant from, Instant to, Paging paging) {
		return find(null, search, from, to, paging);
	}

	private PageResult<InvoiceSummary> find(Long customerId, String search, Instant from, Instant to, Paging paging) {
		return PageResult.of(invoices.search(customerId, Search.key(search), Search.from(from), Search.to(to),
				paging.request()), InvoiceSummary::of);
	}

	InvoiceDetail detail(long id, JwtAuthenticationToken user) {
		var invoice = invoices.findById(id).orElseThrow(Problem::notFound);
		if (!canOpen(invoice, user)) {
			throw Problem.forbidden();
		}
		return InvoiceDetail.of(invoice);
	}

	/** A mechanic opens the invoice of their own repair. A monthly one also holds the repairs of others. */
	private static boolean canOpen(Invoice invoice, JwtAuthenticationToken user) {
		return isManager(user) || invoice.month() == null && isMechanicOf(invoice.repairs().getFirst(), user);
	}

	private static boolean isMechanicOf(BilledRepair repair, JwtAuthenticationToken user) {
		return user.getToken().getSubject().equals(repair.mechanicId());
	}

	private static boolean isManager(JwtAuthenticationToken user) {
		return user.getAuthorities().stream().anyMatch(role -> "ROLE_MANAGER".equals(role.getAuthority()));
	}

	RepairInvoice ofRepair(long repairOrderId, JwtAuthenticationToken user) {
		var repair = repairs.findByRepairOrderId(repairOrderId).orElse(null);
		if (repair == null) {
			return new RepairInvoice(State.PREPARING, null, null);
		}
		if (!isManager(user) && !isMechanicOf(repair, user)) {
			throw Problem.forbidden();
		}
		var invoice = repair.invoice();
		return invoice == null ? new RepairInvoice(State.MONTHLY, null, null)
				: new RepairInvoice(State.ISSUED, canOpen(invoice, user) ? invoice.id() : null, invoice.number());
	}

	/** Oldest first, the current month last. The months are those of the shop, not of the server. */
	List<MonthTotal> lastMonths() {
		var zone = shop.current().timeZone();
		var first = YearMonth.now(clock.withZone(zone)).minusMonths(MONTHS - 1);
		var amounts = invoices.amountsSince(first.atDay(1).atStartOfDay(zone).toInstant());
		return IntStream.range(0, MONTHS).mapToObj(first::plusMonths).map(month -> {
			var inMonth = amounts.stream().filter(a -> YearMonth.from(a.issuedAt().atZone(zone)).equals(month)).toList();
			return new MonthTotal(month, inMonth.size(), inMonth.stream().map(InvoiceRepository.Amount::total)
				.reduce(BigDecimal.ZERO, BigDecimal::add));
		}).toList();
	}

	// ---- Companies

	/** The company always comes from the token. Only an administrator of Keycloak can change it. */
	private long company(JwtAuthenticationToken user) {
		String number = user.getToken().getClaimAsString("customer_id");
		if (number == null || !number.matches("[1-9]\\d{0,17}")) {
			throw Problem.forbidden();
		}
		return clients.company(Long.parseLong(number)).orElseThrow(Problem::forbidden).customerId();
	}

	PageResult<InvoiceSummary> listOfCompany(String search, Instant from, Instant to, Paging paging,
			JwtAuthenticationToken user) {
		return find(company(user), search, from, to, paging);
	}

	/** The invoice of someone else is answered like one that does not exist. */
	InvoiceDetail detailForCompany(long id, JwtAuthenticationToken user) {
		long company = company(user);
		return invoices.findById(id).filter(invoice -> invoice.customerId() == company).map(InvoiceDetail::of)
			.orElseThrow(Problem::notFound);
	}

}
