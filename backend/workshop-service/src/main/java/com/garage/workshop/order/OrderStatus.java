package com.garage.workshop.order;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Statuses of a repair order. {@link #canBecome} is the only place that says which changes are allowed. */
public enum OrderStatus {

	RECEIVED, DIAGNOSED, AWAITING_APPROVAL, APPROVED, WAITING_PARTS, READY_FOR_REPAIR, IN_PROGRESS, COMPLETED,
	DELIVERED, REFUSED, CANCELLED;

	/** A repair starts in one of these: a fixed price is already approved when the car arrives. */
	private static final Set<OrderStatus> FIRST = EnumSet.of(RECEIVED, APPROVED, READY_FOR_REPAIR);

	private static final Map<OrderStatus, Set<OrderStatus>> NEXT = Map.of(
			RECEIVED, EnumSet.of(DIAGNOSED, CANCELLED),
			DIAGNOSED, EnumSet.of(AWAITING_APPROVAL, CANCELLED),
			AWAITING_APPROVAL, EnumSet.of(DIAGNOSED, REFUSED, APPROVED, READY_FOR_REPAIR, CANCELLED),
			APPROVED, EnumSet.of(READY_FOR_REPAIR, WAITING_PARTS, CANCELLED),
			WAITING_PARTS, EnumSet.of(READY_FOR_REPAIR, CANCELLED),
			READY_FOR_REPAIR, EnumSet.of(IN_PROGRESS, CANCELLED),
			IN_PROGRESS, EnumSet.of(COMPLETED),
			COMPLETED, EnumSet.of(DELIVERED));

	boolean canBecome(OrderStatus next) {
		return NEXT.getOrDefault(this, Set.of()).contains(next);
	}

	boolean canBeFirst() {
		return FIRST.contains(this);
	}

	/** Nothing more will happen to the order. */
	public boolean isClosed() {
		return !NEXT.containsKey(this);
	}

}
