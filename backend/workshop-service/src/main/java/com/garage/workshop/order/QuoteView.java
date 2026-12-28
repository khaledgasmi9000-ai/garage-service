package com.garage.workshop.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record QuoteView(int revision, List<PriceLine> lines, BigDecimal subtotal, BigDecimal taxRate,
		BigDecimal taxAmount, BigDecimal total, Instant sentAt, Instant decidedAt) {

	public static QuoteView of(Quote q) {
		return q == null ? null
				: new QuoteView(q.revision(), List.copyOf(q.lines()), q.subtotal(), q.taxRate(), q.taxAmount(),
						q.total(), q.sentAt(), q.decidedAt());
	}

}
