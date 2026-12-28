package com.garage.workshop.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.garage.workshop.appointment.BookedService;
import com.garage.workshop.common.Money;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;

@Entity
public class Quote {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	/** The client approves a precise revision. It changes each time a sent quote is taken back. */
	private int revision = 1;
	private BigDecimal subtotal;
	private BigDecimal taxRate;
	private BigDecimal taxAmount;
	private BigDecimal total;
	private Instant sentAt;
	private Instant decidedAt;

	@ElementCollection
	@CollectionTable(name = "quote_line", joinColumns = @JoinColumn(name = "quote_id"))
	@OrderColumn(name = "position")
	private List<PriceLine> lines = new ArrayList<>();

	protected Quote() {
	}

	/** Quote of a diagnosis: the tax is added to the lines. */
	static Quote fromLines(List<PriceLine> lines, BigDecimal taxRate) {
		var quote = new Quote();
		quote.replaceLines(lines, taxRate);
		return quote;
	}

	/**
	 * Quote of fixed-price services. Their price includes tax, so the amount before tax is calculated backwards
	 * from the total. The last line takes the rounding difference: the lines always add up to the subtotal.
	 * The client accepted the price when booking.
	 */
	public static Quote fixedPrice(List<BookedService> services, BigDecimal taxRate, Instant acceptedAt) {
		var quote = new Quote();
		quote.taxRate = taxRate;
		quote.total = Money.round(services.stream().map(BookedService::price).reduce(BigDecimal.ZERO, BigDecimal::add));
		quote.subtotal = Money.beforeTax(quote.total, taxRate);
		quote.taxAmount = quote.total.subtract(quote.subtotal);
		quote.sentAt = acceptedAt;
		quote.decidedAt = acceptedAt;
		BigDecimal left = quote.subtotal;
		for (int i = 0; i < services.size(); i++) {
			var service = services.get(i);
			BigDecimal amount = i == services.size() - 1 ? left : Money.beforeTax(service.price(), taxRate);
			left = left.subtract(amount);
			quote.lines.add(PriceLine.of(PriceLine.Type.SERVICE, null, service.name(), BigDecimal.ONE, amount));
		}
		return quote;
	}

	void replaceLines(List<PriceLine> newLines, BigDecimal taxRate) {
		lines.clear();
		lines.addAll(newLines);
		this.taxRate = taxRate;
		subtotal = Money.round(lines.stream().map(PriceLine::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add));
		taxAmount = Money.percent(subtotal, taxRate);
		total = subtotal.add(taxAmount);
	}

	void send(Instant now) {
		sentAt = now;
	}

	void takeBack() {
		revision++;
		sentAt = null;
	}

	void decide(Instant now) {
		decidedAt = now;
	}

	public int revision() {
		return revision;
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

	public Instant sentAt() {
		return sentAt;
	}

	public Instant decidedAt() {
		return decidedAt;
	}

	public List<PriceLine> lines() {
		return lines;
	}

}
