package com.garage.workshop.order;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record OrderDetail(@JsonUnwrapped OrderSummary summary, String customerPhone, String customerEmail,
		Integer mileage, String diagnosis, QuoteView quote, List<String> missingParts, List<StatusChange> history,
		Long invoiceId) {

	static OrderDetail of(RepairOrder o, Long invoiceId) {
		var visit = o.appointment();
		return new OrderDetail(OrderSummary.of(o), visit.customer().phone(), visit.customer().email(),
				visit.vehicle().mileage(), o.diagnosis(), QuoteView.of(o.quote()), List.copyOf(o.missingParts()),
				List.copyOf(o.history()), invoiceId);
	}

}
