package com.garage.billing.invoice;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;

/** A finished repair, with the amounts that the client accepted. They are never calculated again. */
@Entity
class BilledRepair {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private long repairOrderId;
	private String orderNumber;
	private long customerId;
	private String mechanicId;
	private String plateNumber;
	private String vehicle;
	private BigDecimal subtotal;
	private BigDecimal taxRate;
	private BigDecimal taxAmount;
	private BigDecimal total;
	private Instant completedAt;
	@ManyToOne(fetch = FetchType.LAZY)
	private Invoice invoice;

	@ElementCollection
	@CollectionTable(name = "billed_repair_line", joinColumns = @JoinColumn(name = "repair_id"))
	@OrderColumn(name = "position")
	private List<PriceLine> lines = new ArrayList<>();

	protected BilledRepair() {
	}

	BilledRepair(RepairCompleted repair) {
		repairOrderId = repair.repairOrderId();
		orderNumber = repair.orderNumber();
		customerId = repair.customer().id();
		mechanicId = repair.mechanicId();
		plateNumber = repair.plateNumber();
		vehicle = repair.vehicle();
		subtotal = repair.subtotal();
		taxRate = repair.taxRate();
		taxAmount = repair.taxAmount();
		total = repair.total();
		completedAt = repair.completedAt();
		lines.addAll(repair.lines());
	}

	void putOn(Invoice newInvoice) {
		if (invoice != null) {
			throw new IllegalStateException(orderNumber + " is already on " + invoice.number());
		}
		invoice = newInvoice;
	}

	long repairOrderId() {
		return repairOrderId;
	}

	String orderNumber() {
		return orderNumber;
	}

	long customerId() {
		return customerId;
	}

	String mechanicId() {
		return mechanicId;
	}

	String plateNumber() {
		return plateNumber;
	}

	String vehicle() {
		return vehicle;
	}

	BigDecimal subtotal() {
		return subtotal;
	}

	BigDecimal taxRate() {
		return taxRate;
	}

	BigDecimal taxAmount() {
		return taxAmount;
	}

	BigDecimal total() {
		return total;
	}

	Instant completedAt() {
		return completedAt;
	}

	Invoice invoice() {
		return invoice;
	}

	List<PriceLine> lines() {
		return lines;
	}

}
