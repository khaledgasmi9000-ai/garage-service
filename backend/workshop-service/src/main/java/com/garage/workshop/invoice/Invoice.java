package com.garage.workshop.invoice;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.garage.workshop.order.PriceLine;
import com.garage.workshop.order.RepairOrder;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderColumn;

/** Everything is copied, and nothing can be changed: later corrections never alter an issued invoice. */
@Entity
public class Invoice {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private String number;
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	private RepairOrder repairOrder;
	private String customerName;
	private String customerEmail;
	private String customerPhone;
	private String plateNumber;
	private String vehicle;
	private BigDecimal subtotal;
	private BigDecimal taxRate;
	private BigDecimal taxAmount;
	private BigDecimal total;
	private Instant issuedAt;

	@ElementCollection
	@CollectionTable(name = "invoice_line", joinColumns = @JoinColumn(name = "invoice_id"))
	@OrderColumn(name = "position")
	private List<PriceLine> lines = new ArrayList<>();

	protected Invoice() {
	}

	Invoice(String number, RepairOrder order, Instant issuedAt) {
		var customer = order.appointment().customer();
		var car = order.appointment().vehicle();
		var quote = order.quote();
		this.number = number;
		this.repairOrder = order;
		this.customerName = customer.fullName();
		this.customerEmail = customer.email();
		this.customerPhone = customer.phone();
		this.plateNumber = car.plateNumber();
		this.vehicle = car.label();
		this.subtotal = quote.subtotal();
		this.taxRate = quote.taxRate();
		this.taxAmount = quote.taxAmount();
		this.total = quote.total();
		this.issuedAt = issuedAt;
		this.lines.addAll(quote.lines());
	}

	public Long id() {
		return id;
	}

	public String number() {
		return number;
	}

	public RepairOrder repairOrder() {
		return repairOrder;
	}

	public String customerName() {
		return customerName;
	}

	public String customerEmail() {
		return customerEmail;
	}

	public String customerPhone() {
		return customerPhone;
	}

	public String plateNumber() {
		return plateNumber;
	}

	public String vehicle() {
		return vehicle;
	}

	public BigDecimal subtotal() {
		return subtotal;
	}

	public BigDecimal taxRate() {
		return taxRate;
	}

	public BigDecimal taxAmount() {
		return taxAmount;
	}

	public BigDecimal total() {
		return total;
	}

	public Instant issuedAt() {
		return issuedAt;
	}

	public List<PriceLine> lines() {
		return lines;
	}

}
