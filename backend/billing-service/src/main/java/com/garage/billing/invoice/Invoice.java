package com.garage.billing.invoice;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

/** For one repair, or for all those of a company in a month. Everything is copied, and nothing can be changed. */
@Entity
class Invoice {

	/** Who pays, as described at the time of the invoice. */
	record Payer(long id, String name, String email, String phone, String taxNumber, String address) {
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private String number;
	/** Such as 2026-12. Null for the invoice of one repair. */
	@JdbcTypeCode(SqlTypes.CHAR)
	private String month;
	private long customerId;
	private String customerName;
	private String customerEmail;
	private String customerPhone;
	private String taxNumber;
	private String address;
	private BigDecimal subtotal;
	private BigDecimal taxRate;
	private BigDecimal taxAmount;
	private BigDecimal total;
	private Instant issuedAt;

	@OneToMany(mappedBy = "invoice")
	@OrderBy("completedAt, id")
	private List<BilledRepair> repairs = new ArrayList<>();

	protected Invoice() {
	}

	/** @param repairs all with the same tax rate */
	Invoice(String number, YearMonth month, Payer payer, List<BilledRepair> repairs, Instant issuedAt) {
		this.number = number;
		this.month = month == null ? null : month.toString();
		this.customerId = payer.id();
		this.customerName = payer.name();
		this.customerEmail = payer.email();
		this.customerPhone = payer.phone();
		this.taxNumber = payer.taxNumber();
		this.address = payer.address();
		this.subtotal = sum(repairs, BilledRepair::subtotal);
		this.taxRate = repairs.getFirst().taxRate();
		this.taxAmount = sum(repairs, BilledRepair::taxAmount);
		this.total = sum(repairs, BilledRepair::total);
		this.issuedAt = issuedAt;
		this.repairs.addAll(repairs);
		repairs.forEach(repair -> repair.putOn(this));
	}

	private static BigDecimal sum(List<BilledRepair> repairs, Function<BilledRepair, BigDecimal> amount) {
		return repairs.stream().map(amount).reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	Long id() {
		return id;
	}

	String number() {
		return number;
	}

	String month() {
		return month;
	}

	long customerId() {
		return customerId;
	}

	String customerName() {
		return customerName;
	}

	String customerEmail() {
		return customerEmail;
	}

	String customerPhone() {
		return customerPhone;
	}

	String taxNumber() {
		return taxNumber;
	}

	String address() {
		return address;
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

	Instant issuedAt() {
		return issuedAt;
	}

	List<BilledRepair> repairs() {
		return repairs;
	}

}
