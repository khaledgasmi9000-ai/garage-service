package com.garage.workshop.order;

import java.time.Clock;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.garage.workshop.appointment.Appointment;
import com.garage.workshop.appointment.BookedService;
import com.garage.workshop.common.DocumentNumbers;
import com.garage.workshop.common.PageResult;
import com.garage.workshop.common.Paging;
import com.garage.workshop.common.Problem;
import com.garage.workshop.common.Search;
import com.garage.workshop.events.Events;
import com.garage.workshop.offering.OfferingService;
import com.garage.workshop.settings.SettingsService;
import com.garage.workshop.staff.CurrentUser;
import com.garage.workshop.staff.StaffMember;
import com.garage.workshop.staff.StaffService;
import com.garage.workshop.stock.PartCatalog;

/** The workflow of docs/04-workflow-and-events.md. */
@Service
@Transactional(readOnly = true)
public class RepairOrderService {

	private static final String SYSTEM = "System";

	private final RepairOrderRepository orders;
	private final OfferingService offerings;
	private final StaffService staff;
	private final SettingsService settings;
	private final PartCatalog catalog;
	private final DocumentNumbers numbers;
	private final Events events;
	private final Clock clock;

	RepairOrderService(RepairOrderRepository orders, OfferingService offerings,
			StaffService staff, SettingsService settings, PartCatalog catalog, DocumentNumbers numbers, Events events,
			Clock clock) {
		this.orders = orders;
		this.offerings = offerings;
		this.staff = staff;
		this.settings = settings;
		this.catalog = catalog;
		this.numbers = numbers;
		this.events = events;
		this.clock = clock;
	}

	// ---- Reading

	PageResult<OrderSummary> list(String search, Set<OrderStatus> statuses, Paging paging, CurrentUser user) {
		return PageResult.of(orders.search(user.isManager() ? null : user.keycloakId(),
				statuses.isEmpty() ? EnumSet.allOf(OrderStatus.class) : statuses, Search.key(search), paging.request()),
				OrderSummary::of);
	}

	OrderDetail detail(long id, CurrentUser user) {
		return detail(order(id, user));
	}

	private OrderDetail detail(RepairOrder order) {
		return OrderDetail.of(order);
	}

	/** A mechanic can only reach the orders assigned to them. */
	private RepairOrder order(long id, CurrentUser user) {
		var order = orders.findById(id).orElseThrow(Problem::notFound);
		if (!user.isManager() && !order.isAssignedTo(user)) {
			throw Problem.forbidden();
		}
		return order;
	}

	/** For the actions a manager cannot do in place of the mechanic. */
	private RepairOrder assignedOrder(long id, CurrentUser user) {
		var order = order(id, user);
		if (!order.isAssignedTo(user)) {
			throw Problem.forbidden();
		}
		return order;
	}

	// ---- Check-in

	@Transactional
	public OrderDetail open(Appointment visit, String mechanicId, CurrentUser user) {
		StaffMember mechanic = mechanicId == null || mechanicId.isBlank() ? null : staff.mechanic(mechanicId);
		var shop = settings.current();
		boolean fixedPrice = !visit.services().isEmpty();
		var order = new RepairOrder(numbers.next("RO", shop.timeZone()), visit, mechanic,
				fixedPrice ? Quote.fixedPrice(visit.services(), shop.taxRate(), visit.createdAt()) : null);
		if (!fixedPrice) {
			order.moveTo(OrderStatus.RECEIVED, user.fullName(), clock.instant());
			return detail(orders.save(order));
		}
		var parts = partsOf(visit);
		order.moveTo(afterApproval(parts), user.fullName(), clock.instant());
		orders.save(order);
		requestParts(order, parts);
		return detail(order);
	}

	/** Part ids with their total quantity: two services may need the same part. */
	private Map<Long, Integer> partsOf(Appointment visit) {
		var parts = new TreeMap<Long, Integer>();
		offerings.withIds(visit.services().stream().map(BookedService::serviceId).toList()).stream()
			.flatMap(offering -> offering.parts().stream())
			.forEach(part -> parts.merge(part.partId(), part.quantity(), Integer::sum));
		return parts;
	}

	// ---- Actions of the staff

	@Transactional
	OrderDetail assign(long id, String mechanicId, CurrentUser user) {
		var order = order(id, user);
		if (order.status().isClosed() || order.status() == OrderStatus.COMPLETED) {
			order.expect(); // Too late: always refused.
		}
		order.assign(staff.mechanic(mechanicId), clock.instant());
		return detail(order);
	}

	@Transactional
	OrderDetail diagnose(long id, QuoteDraft draft, CurrentUser user) {
		var order = assignedOrder(id, user);
		order.expect(OrderStatus.RECEIVED, OrderStatus.DIAGNOSED);
		writeQuote(order, draft);
		if (order.status() == OrderStatus.RECEIVED) {
			order.moveTo(OrderStatus.DIAGNOSED, user.fullName(), clock.instant());
		}
		return detail(order);
	}

	@Transactional
	OrderDetail changeQuote(long id, QuoteDraft draft, CurrentUser user) {
		var order = order(id, user);
		order.expect(OrderStatus.DIAGNOSED);
		writeQuote(order, draft);
		return detail(order);
	}

	private void writeQuote(RepairOrder order, QuoteDraft draft) {
		var lines = draft.lines() == null ? List.<QuoteDraft.Line>of() : draft.lines();
		order.writeQuote(draft.diagnosis().trim(), lines.stream().map(this::price).toList(),
				settings.current().taxRate(), clock.instant());
	}

	private PriceLine price(QuoteDraft.Line line) {
		return switch (line.type()) {
			case PART -> {
				if (line.partId() == null || line.quantity().stripTrailingZeros().scale() > 0) {
					throw Problem.invalid(QuoteDraft.CHECK);
				}
				var part = catalog.part(line.partId());
				yield PriceLine.of(line.type(), part.id(), part.name(), line.quantity(), part.unitPrice());
			}
			case LABOR, SERVICE -> {
				if (line.unitPrice() == null || line.description() == null || line.description().isBlank()) {
					throw Problem.invalid(QuoteDraft.CHECK);
				}
				yield PriceLine.of(line.type(), null, line.description().trim(), line.quantity(), line.unitPrice());
			}
		};
	}

	@Transactional
	OrderDetail sendQuote(long id, CurrentUser user) {
		var order = order(id, user);
		order.expect(OrderStatus.DIAGNOSED);
		if (order.quote().lines().isEmpty()) {
			throw Problem.invalid("Add at least one line to the quote.");
		}
		order.quote().send(clock.instant());
		order.moveTo(OrderStatus.AWAITING_APPROVAL, user.fullName(), clock.instant());
		events.publishForClient("quote.sent", order.appointment(),
				Map.of("orderNumber", order.number(), "total", order.quote().total()));
		return detail(order);
	}

	@Transactional
	OrderDetail takeBackQuote(long id, CurrentUser user) {
		var order = order(id, user);
		order.expect(OrderStatus.AWAITING_APPROVAL);
		order.quote().takeBack();
		order.moveTo(OrderStatus.DIAGNOSED, user.fullName(), clock.instant());
		return detail(order);
	}

	@Transactional
	OrderDetail start(long id, CurrentUser user) {
		var order = assignedOrder(id, user);
		order.moveTo(OrderStatus.IN_PROGRESS, user.fullName(), clock.instant());
		return detail(order);
	}

	/** Billing makes the invoice when it receives the event, which therefore holds all that an invoice shows. */
	@Transactional
	OrderDetail complete(long id, CurrentUser user) {
		var order = assignedOrder(id, user);
		order.moveTo(OrderStatus.COMPLETED, user.fullName(), clock.instant());
		events.publishForClient("repair.completed", order.appointment(), completed(order));
		return detail(order);
	}

	private Map<String, Object> completed(RepairOrder order) {
		var customer = order.appointment().customer();
		var payer = new LinkedHashMap<String, Object>();
		payer.put("id", customer.id());
		payer.put("name", customer.name());
		payer.put("email", customer.email());
		payer.put("phone", customer.phone());
		payer.put("taxNumber", customer.taxNumber());
		payer.put("address", customer.address());

		var quote = order.quote();
		return Map.ofEntries(Map.entry("repairOrderId", order.id()), Map.entry("orderNumber", order.number()),
				Map.entry("mechanicId", order.mechanic().keycloakId()),
				Map.entry("vehicle", order.appointment().vehicle().label()), Map.entry("customer", payer),
				Map.entry("lines", quote.lines()), Map.entry("subtotal", quote.subtotal()),
				Map.entry("taxRate", quote.taxRate()), Map.entry("taxAmount", quote.taxAmount()),
				Map.entry("total", quote.total()), Map.entry("completedAt", clock.instant().toString()));
	}

	@Transactional
	OrderDetail deliver(long id, CurrentUser user) {
		var order = order(id, user);
		order.moveTo(OrderStatus.DELIVERED, user.fullName(), clock.instant());
		return detail(order);
	}

	@Transactional
	OrderDetail cancel(long id, CurrentUser user) {
		var order = order(id, user);
		order.moveTo(OrderStatus.CANCELLED, user.fullName(), clock.instant());
		events.publishForClient("order.cancelled", order.appointment(),
				Map.of("repairOrderId", order.id(), "orderNumber", order.number()));
		return detail(order);
	}

	// ---- Answer of the client

	/** @param by who answered, for the history and the email to the shop */
	@Transactional
	public void approve(RepairOrder order, int revision, String by) {
		decide(order, revision);
		var parts = new TreeMap<Long, Integer>();
		order.quote().lines().stream()
			.filter(line -> line.partId() != null)
			.forEach(line -> parts.merge(line.partId(), line.quantity().intValueExact(), Integer::sum));
		order.moveTo(afterApproval(parts), by, clock.instant());
		events.publish("quote.approved", answer(order, by, ""));
		requestParts(order, parts);
	}

	@Transactional
	public void refuse(RepairOrder order, int revision, String reason, String by) {
		decide(order, revision);
		order.moveTo(OrderStatus.REFUSED, by, clock.instant());
		events.publish("quote.refused", answer(order, by, reason == null ? "" : reason.trim()));
	}

	private void decide(RepairOrder order, int revision) {
		if (order == null || order.status() != OrderStatus.AWAITING_APPROVAL) {
			throw Problem.conflict("QUOTE_ALREADY_DECIDED", "This quote has already been answered.");
		}
		if (order.quote().revision() != revision) {
			throw Problem.conflict("QUOTE_CHANGED", "The quote has changed. Check the new version.");
		}
		order.quote().decide(clock.instant());
	}

	private static Map<String, Object> answer(RepairOrder order, String by, String reason) {
		return Map.of("repairOrderId", order.id(), "orderNumber", order.number(), "contactName", by,
				"reason", reason);
	}

	// ---- Parts

	private static OrderStatus afterApproval(Map<Long, Integer> parts) {
		return parts.isEmpty() ? OrderStatus.READY_FOR_REPAIR : OrderStatus.APPROVED;
	}

	private void requestParts(RepairOrder order, Map<Long, Integer> parts) {
		if (!parts.isEmpty()) {
			events.publish("parts.requested", Map.of("repairOrderId", order.id(), "orderNumber", order.number(),
					"parts", parts.entrySet().stream()
						.map(part -> Map.of("partId", part.getKey(), "quantity", part.getValue()))
						.toList()));
		}
	}

	/** Answer of Inventory. Ignored when the order was cancelled in the meantime. */
	@Transactional
	public void partsReserved(long orderId) {
		var order = orders.findById(orderId).orElseThrow();
		if (order.status() == OrderStatus.APPROVED || order.status() == OrderStatus.WAITING_PARTS) {
			order.moveTo(OrderStatus.READY_FOR_REPAIR, SYSTEM, clock.instant());
		}
	}

	/** Answer of Inventory, with texts such as "1 × Timing belt kit". */
	@Transactional
	public void partsMissing(long orderId, List<String> missing) {
		var order = orders.findById(orderId).orElseThrow();
		if (order.status() == OrderStatus.APPROVED) {
			order.moveTo(OrderStatus.WAITING_PARTS, SYSTEM, clock.instant());
		}
		if (order.status() == OrderStatus.WAITING_PARTS) {
			order.missingParts(missing, clock.instant());
		}
	}

}
