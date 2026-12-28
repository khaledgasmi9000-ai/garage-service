package com.garage.inventory.reservation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.garage.inventory.events.Events;
import com.garage.inventory.part.Part;
import com.garage.inventory.part.PartRepository;
import com.garage.inventory.part.PartService;
import com.garage.inventory.reservation.Reservation.Line;
import com.garage.inventory.reservation.Reservation.Status;

@Service
public class ReservationService {

	private static final Logger log = LoggerFactory.getLogger(ReservationService.class);

	private final ReservationRepository reservations;
	private final PartRepository parts;
	private final PartService stock;
	private final Events events;
	private final TransactionTemplate transaction;

	ReservationService(ReservationRepository reservations, PartRepository parts, PartService stock, Events events,
			TransactionTemplate transaction) {
		this.reservations = reservations;
		this.parts = parts;
		this.stock = stock;
		this.events = events;
		this.transaction = transaction;
	}

	@Transactional(propagation = Propagation.MANDATORY)
	void request(long repairOrderId, String orderNumber, List<Line> lines) {
		attempt(reservations.saveAndFlush(new Reservation(repairOrderId, orderNumber, lines)));
	}

	/** Reserves every part, or none. The answer goes back to Workshop as an event. */
	private void attempt(Reservation reservation) {
		Map<Long, Part> locked = lock(reservation);
		var missing = new ArrayList<String>();
		for (var line : reservation.lines()) {
			Part part = locked.get(line.partId());
			if (part.available() < line.quantity()) {
				missing.add(line.quantity() - part.available() + " × " + part.name());
			}
		}
		if (missing.isEmpty()) {
			var fine = PartService.notLow(locked.values());
			reservation.lines().forEach(line -> locked.get(line.partId()).reserve(line.quantity()));
			stock.warnIfLow(fine);
			reservation.become(Status.RESERVED);
			events.publish("parts.reserved", Map.of("repairOrderId", reservation.repairOrderId()));
			return;
		}
		boolean first = !reservation.wasTried();
		if (reservation.missing(String.join(", ", missing))) {
			events.publish("parts.unavailable", Map.of("repairOrderId", reservation.repairOrderId(), "orderNumber",
					reservation.orderNumber(), "missing", missing, "first", first));
		}
	}

	private Map<Long, Part> lock(Reservation reservation) {
		return parts.lock(reservation.lines().stream().map(Line::partId).toList()).stream()
			.collect(Collectors.toMap(Part::id, Function.identity()));
	}

	/** The repair is finished: the reserved parts leave the stock. */
	@Transactional(propagation = Propagation.MANDATORY)
	void consume(long repairOrderId) {
		reservations.lockForOrder(repairOrderId).filter(r -> r.status() == Status.RESERVED).ifPresent(r -> {
			var locked = lock(r);
			r.lines().forEach(line -> stock.consume(locked.get(line.partId()), line.quantity(), r.orderNumber()));
			r.become(Status.CONSUMED);
		});
	}

	/** The order is cancelled: its parts are available again. */
	@Transactional(propagation = Propagation.MANDATORY)
	void release(long repairOrderId) {
		reservations.lockForOrder(repairOrderId).ifPresent(r -> {
			if (r.status() == Status.RESERVED) {
				var locked = lock(r);
				r.lines().forEach(line -> locked.get(line.partId()).release(line.quantity()));
			}
			if (r.status() == Status.RESERVED || r.status() == Status.PENDING) {
				r.become(Status.RELEASED);
			}
		});
	}

	/**
	 * Oldest order first, each in its own transaction. Called after the stock has changed, once that change is saved.
	 * The regular call covers a service that stopped between the two.
	 */
	@Scheduled(initialDelay = 60_000, fixedDelay = 60_000)
	public void retryPending() {
		for (long id : reservations.pending()) {
			try {
				transaction.executeWithoutResult(status -> reservations.lock(id)
					.filter(r -> r.status() == Status.PENDING)
					.ifPresent(this::attempt));
			}
			catch (RuntimeException e) {
				// The change of stock itself is already saved: it must not look like a failure.
				log.warn("Reservation {} will be tried again: {}", id, e.getMessage());
			}
		}
	}

}
