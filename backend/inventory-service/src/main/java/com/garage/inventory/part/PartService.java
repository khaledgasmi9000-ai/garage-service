package com.garage.inventory.part;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.garage.inventory.common.PageResult;
import com.garage.inventory.common.Paging;
import com.garage.inventory.common.Problem;
import com.garage.inventory.events.Events;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

@Service
@Transactional(readOnly = true)
public class PartService {

	private static final String CHECK = "Check the reference, name and price.";

	record PartInput(@NotBlank(message = CHECK) @Size(max = 60, message = CHECK) String reference,
			@NotBlank(message = CHECK) @Size(max = 120, message = CHECK) String name,
			@NotNull(message = CHECK) @PositiveOrZero(message = CHECK) @Digits(integer = 6, fraction = 3, message = CHECK) BigDecimal unitPrice,
			@PositiveOrZero(message = "Check the low stock limit.") @Max(value = 1_000_000, message = "Check the low stock limit.") Integer lowStockThreshold,
			Boolean active) {
	}

	record PartView(long id, String reference, String name, BigDecimal unitPrice, int onHand, int reserved,
			int available, int lowStockThreshold, boolean active) {

		static PartView of(Part p) {
			return new PartView(p.id(), p.reference(), p.name(), p.unitPrice(), p.quantityOnHand(),
					p.quantityReserved(), p.available(), p.lowStockThreshold(), p.active());
		}

	}

	private final PartRepository parts;
	private final MovementRepository movements;
	private final Events events;
	private final Clock clock;

	PartService(PartRepository parts, MovementRepository movements, Events events, Clock clock) {
		this.parts = parts;
		this.movements = movements;
		this.events = events;
		this.clock = clock;
	}

	PageResult<PartView> list(String search, boolean low, Paging paging) {
		return PageResult.of(parts.search(search.trim().toLowerCase(Locale.ROOT), low, paging.request()), PartView::of);
	}

	PartView one(long id) {
		return PartView.of(parts.findById(id).orElseThrow(Problem::notFound));
	}

	PageResult<StockMovement.View> movements(long id, Paging paging) {
		return PageResult.of(movements.findByPartIdOrderByIdDesc(id, paging.request()), StockMovement::view);
	}

	@Transactional
	PartView save(Long id, PartInput input) {
		// Locked, because saving writes every column, quantities included.
		Part part = id == null ? new Part() : locked(id);
		String reference = input.reference().trim().toUpperCase(Locale.ROOT);
		parts.findByReference(reference).filter(other -> !other.id().equals(id)).ifPresent(other -> {
			throw Problem.conflict("DUPLICATE_REFERENCE", "This reference already exists.");
		});
		part.describe(reference, input.name().trim(), input.unitPrice(),
				input.lowStockThreshold() == null ? 0 : input.lowStockThreshold(), !Boolean.FALSE.equals(input.active()));
		return PartView.of(parts.save(part));
	}

	@Transactional
	PartView receive(long id, int quantity, String reason, String by) {
		return change(id, StockMovement.Type.RECEIPT, quantity,
				reason == null || reason.isBlank() ? "Delivery" : reason.trim(), by);
	}

	@Transactional
	PartView adjust(long id, int quantity, String reason, String by) {
		return change(id, StockMovement.Type.ADJUSTMENT, quantity, reason.trim(), by);
	}

	private PartView change(long id, StockMovement.Type type, int quantity, String reason, String by) {
		Part part = locked(id);
		var fine = notLow(List.of(part));
		part.add(quantity);
		warnIfLow(fine);
		movements.save(new StockMovement(id, type, quantity, reason, by, clock.instant()));
		return PartView.of(part);
	}

	/** The part must already be locked. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void consume(Part part, int quantity, String orderNumber) {
		part.consume(quantity);
		movements.save(new StockMovement(part.id(), StockMovement.Type.CONSUMPTION, -quantity, orderNumber, "System",
				clock.instant()));
	}

	/** To call before the stock goes down: the parts that warnIfLow must then look at. */
	public static List<Part> notLow(Collection<Part> parts) {
		return parts.stream().filter(part -> !part.isLow()).toList();
	}

	/** Tells the shop once, when a part reaches its limit, and not again while it stays low. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void warnIfLow(List<Part> wereFine) {
		var low = wereFine.stream().filter(Part::isLow)
			.map(part -> Map.of("reference", part.reference(), "name", part.name(), "available", part.available(),
					"limit", part.lowStockThreshold()))
			.toList();
		if (!low.isEmpty()) {
			events.publish("stock.low", Map.of("parts", low));
		}
	}

	private Part locked(long id) {
		return parts.lock(List.of(id)).stream().findFirst().orElseThrow(Problem::notFound);
	}

}
