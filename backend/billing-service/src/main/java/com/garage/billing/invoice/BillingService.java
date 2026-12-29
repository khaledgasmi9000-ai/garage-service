package com.garage.billing.invoice;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.garage.billing.client.BillingClient;
import com.garage.billing.client.BillingMode;
import com.garage.billing.client.ClientService;
import com.garage.billing.common.DocumentNumbers;
import com.garage.billing.events.Events;
import com.garage.billing.invoice.Invoice.Payer;
import com.garage.billing.shop.ShopService;

/** Creates the invoices, at the end of a repair or at the end of a month. */
@Service
@Transactional
public class BillingService {

	private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

	private final BilledRepairRepository repairs;
	private final InvoiceRepository invoices;
	private final ClientService clients;
	private final ShopService shop;
	private final DocumentNumbers numbers;
	private final Events events;
	private final Clock clock;

	BillingService(BilledRepairRepository repairs, InvoiceRepository invoices, ClientService clients, ShopService shop,
			DocumentNumbers numbers, Events events, Clock clock) {
		this.repairs = repairs;
		this.invoices = invoices;
		this.clients = clients;
		this.shop = shop;
		this.numbers = numbers;
		this.events = events;
		this.clock = clock;
	}

	public boolean knows(long repairOrderId) {
		return repairs.findByRepairOrderId(repairOrderId).isPresent();
	}

	/** One invoice at once, unless the company gets one a month. */
	public void repairCompleted(RepairCompleted event) {
		var repair = repairs.save(new BilledRepair(event));
		boolean monthly = clients.company(repair.customerId()).map(BillingClient::mode)
			.filter(BillingMode.MONTHLY::equals).isPresent();
		if (!monthly) {
			var c = event.customer();
			issue(null, new Payer(c.id(), c.name(), c.email(), c.phone(), c.taxNumber(), c.address()), List.of(repair));
		}
	}

	/** Repairs of one invoice: same company, month and tax rate. */
	private record Group(long customerId, YearMonth month, BigDecimal taxRate) implements Comparable<Group> {

		@Override
		public int compareTo(Group other) {
			int byMonth = month.compareTo(other.month);
			int byCustomer = byMonth != 0 ? byMonth : Long.compare(customerId, other.customerId);
			return byCustomer != 0 ? byCustomer : taxRate.compareTo(other.taxRate);
		}

	}

	/**
	 * Invoices the repairs still waiting from the months that have ended, in the time zone of the shop.
	 * A repair received after the invoice of its month gets a second invoice: an issued one never changes.
	 */
	public int invoiceEndedMonths() {
		var zone = shop.current().timeZone();
		var thisMonth = YearMonth.now(clock.withZone(zone));
		var groups = new TreeMap<Group, List<BilledRepair>>();
		for (var repair : repairs.waitingBefore(thisMonth.atDay(1).atStartOfDay(zone).toInstant())) {
			var group = new Group(repair.customerId(), YearMonth.from(repair.completedAt().atZone(zone)), repair.taxRate());
			groups.computeIfAbsent(group, key -> new java.util.ArrayList<>()).add(repair);
		}
		groups.forEach((group, waiting) -> {
			var client = clients.find(group.customerId()).orElseThrow();
			var invoice = issue(group.month(), new Payer(client.customerId(), client.name(), client.email(),
					client.phone(), client.taxNumber(), client.address()), waiting);
			announce(invoice, group.month(), client);
		});
		return groups.size();
	}

	private Invoice issue(YearMonth month, Payer payer, List<BilledRepair> waiting) {
		return invoices.save(new Invoice(numbers.next("INV", shop.current().timeZone()), month, payer, waiting,
				clock.instant()));
	}

	/** Monthly invoices only: after one repair, the client already gets "Your car is ready". */
	private void announce(Invoice invoice, YearMonth month, BillingClient client) {
		var details = shop.current();
		var payload = new LinkedHashMap<String, Object>();
		payload.put("invoiceId", invoice.id());
		payload.put("invoiceNumber", invoice.number());
		payload.put("month", MONTH.format(month));
		payload.put("repairs", invoice.repairs().size());
		payload.put("total", invoice.total());
		payload.put("contactName", client.contactName());
		payload.put("contactEmail", client.email());
		payload.put("companyName", client.name());
		payload.put("shop", Map.of("name", details.name(), "phone", details.phone(), "currency", details.currency()));
		events.publish("invoice.issued", payload);
	}

}
