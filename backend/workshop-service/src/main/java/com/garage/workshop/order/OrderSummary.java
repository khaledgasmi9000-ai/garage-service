package com.garage.workshop.order;

import java.time.Instant;

import com.garage.workshop.appointment.BookingType;

public record OrderSummary(long id, String number, BookingType type, OrderStatus status, String title,
		String customerName, String plateNumber, String vehicle, String mechanicId, String mechanicName,
		Instant updatedAt) {

	public static OrderSummary of(RepairOrder o) {
		var visit = o.appointment();
		var mechanic = o.mechanic();
		return new OrderSummary(o.id(), o.number(), visit.type(), o.status(), visit.title(),
				visit.customer().fullName(), visit.vehicle().plateNumber(), visit.vehicle().label(),
				mechanic == null ? null : mechanic.username(), mechanic == null ? null : mechanic.fullName(),
				o.updatedAt());
	}

}
