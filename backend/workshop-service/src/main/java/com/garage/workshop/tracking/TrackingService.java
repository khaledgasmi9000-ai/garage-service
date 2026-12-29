package com.garage.workshop.tracking;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.garage.workshop.appointment.Appointment;
import com.garage.workshop.appointment.AppointmentRepository;
import com.garage.workshop.appointment.AppointmentStatus;
import com.garage.workshop.appointment.BookingType;
import com.garage.workshop.common.Problem;
import com.garage.workshop.order.OrderStatus;
import com.garage.workshop.order.Quote;
import com.garage.workshop.order.QuoteView;
import com.garage.workshop.order.RepairOrder;
import com.garage.workshop.order.RepairOrderRepository;
import com.garage.workshop.order.RepairOrderService;
import com.garage.workshop.settings.SettingsService;

/** What a client sees through their private link, and their answer to the quote. */
@Service
@Transactional(readOnly = true)
public class TrackingService {

	private static final Duration LINK_LIFETIME = Duration.ofDays(30);

	public record Tracking(BookingType type, String title, String plateNumber, String vehicle, Instant preferredAt,
			Instant scheduledAt, AppointmentStatus appointmentStatus, String orderNumber, OrderStatus orderStatus,
			String diagnosis, QuoteView quote, BigDecimal totalToPay) {
	}

	private final AppointmentRepository appointments;
	private final RepairOrderRepository orders;
	private final RepairOrderService repairs;
	private final SettingsService settings;
	private final Clock clock;

	TrackingService(AppointmentRepository appointments, RepairOrderRepository orders, RepairOrderService repairs,
			SettingsService settings, Clock clock) {
		this.appointments = appointments;
		this.orders = orders;
		this.repairs = repairs;
		this.settings = settings;
		this.clock = clock;
	}

	Tracking track(String token) {
		var visit = visit(token);
		return view(visit, order(visit));
	}

	@Transactional
	Tracking approve(String token, int revision) {
		var visit = visit(token);
		var order = order(visit);
		repairs.approve(order, revision, visit.contactName());
		return view(visit, order);
	}

	@Transactional
	Tracking refuse(String token, int revision, String reason) {
		var visit = visit(token);
		var order = order(visit);
		repairs.refuse(order, revision, reason, visit.contactName());
		return view(visit, order);
	}

	/** The same page, for a company that is signed in. */
	public Tracking view(RepairOrder order) {
		return view(order.appointment(), order);
	}

	private Appointment visit(String token) {
		return appointments.findByTrackingToken(token)
			.filter(visit -> !isExpired(order(visit)))
			.orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "NOT_FOUND",
					"This link is not valid or has expired."));
	}

	/** Null before check-in. */
	private RepairOrder order(Appointment visit) {
		return orders.findByAppointmentId(visit.id()).orElse(null);
	}

	private boolean isExpired(RepairOrder order) {
		return order != null && order.closedAt() != null
				&& order.closedAt().plus(LINK_LIFETIME).isBefore(clock.instant());
	}

	private Tracking view(Appointment visit, RepairOrder order) {
		Quote quote = visibleQuote(visit, order);
		return new Tracking(visit.type(), visit.title(), visit.plateNumber(), visit.make() + " " + visit.model(),
				visit.preferredAt(), visit.scheduledAt(), visit.status(), order == null ? null : order.number(),
				order == null ? null : order.status(), order == null || quote == null ? "" : order.diagnosis(),
				QuoteView.of(quote),
				totalToPay(order));
	}

	/** Null until the repair is finished. */
	private static BigDecimal totalToPay(RepairOrder order) {
		return order != null && (order.status() == OrderStatus.COMPLETED || order.status() == OrderStatus.DELIVERED)
				? order.quote().total() : null;
	}

	/** A quote that is still being written is not shown. */
	private Quote visibleQuote(Appointment visit, RepairOrder order) {
		if (order != null) {
			return order.quote() == null || order.quote().sentAt() == null ? null : order.quote();
		}
		return visit.services().isEmpty() ? null
				: Quote.fixedPrice(visit.services(), settings.current().taxRate(), visit.createdAt());
	}

}
