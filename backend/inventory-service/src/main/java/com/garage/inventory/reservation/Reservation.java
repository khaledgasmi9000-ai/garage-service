package com.garage.inventory.reservation;

import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;

/** The parts of one repair order: all of them are reserved, or none. */
@Entity
public class Reservation {

	enum Status {

		PENDING, RESERVED, CONSUMED, RELEASED

	}

	@Embeddable
	record Line(long partId, int quantity) {
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private long repairOrderId;
	private String orderNumber;
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private Status status = Status.PENDING;
	private String missing;

	@ElementCollection
	@CollectionTable(name = "reservation_line", joinColumns = @JoinColumn(name = "reservation_id"))
	@OrderColumn(name = "position")
	private List<Line> lines = new ArrayList<>();

	protected Reservation() {
	}

	Reservation(long repairOrderId, String orderNumber, List<Line> lines) {
		this.repairOrderId = repairOrderId;
		this.orderNumber = orderNumber;
		this.lines.addAll(lines);
	}

	public void become(Status next) {
		status = next;
	}

	/** Returns false when the same parts were already missing. */
	public boolean missing(String parts) {
		boolean changed = !parts.equals(missing);
		missing = parts;
		return changed;
	}

	public boolean wasTried() {
		return missing != null;
	}

	public long repairOrderId() {
		return repairOrderId;
	}

	public String orderNumber() {
		return orderNumber;
	}

	public Status status() {
		return status;
	}

	public List<Line> lines() {
		return lines;
	}

}
