package com.garage.billing.invoice;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * What Billing reads in the event repair.completed.
 *
 * @param mechanicId id in Keycloak of the mechanic, who may open the invoice
 */
public record RepairCompleted(long repairOrderId, String orderNumber, String mechanicId, String plateNumber,
		String vehicle, Customer customer, List<PriceLine> lines, BigDecimal subtotal, BigDecimal taxRate,
		BigDecimal taxAmount, BigDecimal total, Instant completedAt) {

	/** Tax number and address are null for an individual. */
	public record Customer(long id, String name, String email, String phone, String taxNumber, String address) {
	}

}
