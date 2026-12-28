package com.garage.workshop.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.garage.workshop.appointment.Appointment;
import com.garage.workshop.common.Problem;
import com.garage.workshop.staff.CurrentUser;
import com.garage.workshop.staff.StaffMember;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Version;

/** Every change also changes updatedAt, so the version detects two people working on the same order. */
@Entity
public class RepairOrder {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@Version
	private long version;
	private String number;
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	private Appointment appointment;
	@ManyToOne(fetch = FetchType.LAZY)
	private StaffMember mechanic;
	@OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
	private Quote quote;
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private OrderStatus status;
	private String diagnosis = "";
	private Instant updatedAt;
	private Instant closedAt;

	@ElementCollection
	@CollectionTable(name = "repair_order_missing_part", joinColumns = @JoinColumn(name = "repair_order_id"))
	@OrderColumn(name = "position")
	@Column(name = "description")
	private List<String> missingParts = new ArrayList<>();

	@ElementCollection
	@CollectionTable(name = "order_status_history", joinColumns = @JoinColumn(name = "repair_order_id"))
	@OrderColumn(name = "position")
	private List<StatusChange> history = new ArrayList<>();

	protected RepairOrder() {
	}

	RepairOrder(String number, Appointment appointment, StaffMember mechanic, Quote quote) {
		this.number = number;
		this.appointment = appointment;
		this.mechanic = mechanic;
		this.quote = quote;
	}

	/** The only way to change the status. */
	void moveTo(OrderStatus next, String changedBy, Instant now) {
		if (status == null ? !next.canBeFirst() : !status.canBecome(next)) {
			throw notNow();
		}
		status = next;
		updatedAt = now;
		history.add(new StatusChange(next, changedBy, now));
		if (next != OrderStatus.WAITING_PARTS) {
			missingParts.clear();
		}
		if (next.isClosed()) {
			closedAt = now;
		}
	}

	void expect(OrderStatus... allowed) {
		if (!List.of(allowed).contains(status)) {
			throw notNow();
		}
	}

	private static Problem notNow() {
		return Problem.conflict("ORDER_INVALID_TRANSITION", "This is not possible at the current stage of the repair.");
	}

	void assign(StaffMember mechanic, Instant now) {
		this.mechanic = mechanic;
		updatedAt = now;
	}

	void writeQuote(String diagnosis, List<PriceLine> lines, BigDecimal taxRate, Instant now) {
		this.diagnosis = diagnosis;
		if (quote == null) {
			quote = Quote.fromLines(lines, taxRate);
		}
		else {
			quote.replaceLines(lines, taxRate);
		}
		updatedAt = now;
	}

	void missingParts(List<String> parts, Instant now) {
		missingParts.clear();
		missingParts.addAll(parts);
		updatedAt = now;
	}

	public boolean isAssignedTo(CurrentUser user) {
		return mechanic != null && mechanic.keycloakId().equals(user.keycloakId());
	}

	public Long id() {
		return id;
	}

	public String number() {
		return number;
	}

	public Appointment appointment() {
		return appointment;
	}

	public StaffMember mechanic() {
		return mechanic;
	}

	public Quote quote() {
		return quote;
	}

	public OrderStatus status() {
		return status;
	}

	public String diagnosis() {
		return diagnosis;
	}

	public Instant updatedAt() {
		return updatedAt;
	}

	public Instant closedAt() {
		return closedAt;
	}

	public List<String> missingParts() {
		return missingParts;
	}

	public List<StatusChange> history() {
		return history;
	}

}
