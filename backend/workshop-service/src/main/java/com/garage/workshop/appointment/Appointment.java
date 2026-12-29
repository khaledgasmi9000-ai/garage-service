package com.garage.workshop.appointment;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.garage.workshop.common.Problem;
import com.garage.workshop.customer.Customer;
import com.garage.workshop.customer.Vehicle;

import jakarta.persistence.CollectionTable;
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
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Version;

/** A visit. Holds what the client typed: customer and vehicle records are only linked at check-in,
 * except the customer of a company that is signed in. */
@Entity
public class Appointment {

	public enum Source {

		ONLINE, WALK_IN, BUSINESS

	}

	private static final SecureRandom RANDOM = new SecureRandom();

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@Version
	private long version;
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private BookingType type;
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private Source source;
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private AppointmentStatus status;
	private String contactName;
	private String contactEmail;
	private String contactPhone;
	private String plateNumber;
	private String make;
	private String model;
	private String problem;
	private Instant preferredAt;
	private Instant scheduledAt;
	private String trackingToken;
	private Instant createdAt;
	@ManyToOne(fetch = FetchType.LAZY)
	private Customer customer;
	@ManyToOne(fetch = FetchType.LAZY)
	private Vehicle vehicle;

	/** Empty for a diagnosis. */
	@ElementCollection
	@CollectionTable(name = "appointment_service", joinColumns = @JoinColumn(name = "appointment_id"))
	@OrderColumn(name = "position")
	private List<BookedService> services = new ArrayList<>();

	protected Appointment() {
	}

	static Appointment online(BookingRequest request, List<BookedService> services, Instant now) {
		var visit = new Appointment(request, services, now);
		visit.source = Source.ONLINE;
		visit.status = AppointmentStatus.REQUESTED;
		visit.preferredAt = request.preferredAt();
		return visit;
	}

	/** Booked by a company from its portal: the customer is known, and stays the same at check-in. */
	static Appointment business(Customer company, BookingRequest request, List<BookedService> services, Instant now) {
		var visit = online(request, services, now);
		visit.source = Source.BUSINESS;
		visit.customer = company;
		return visit;
	}

	/** The client is already here, so there is nothing to confirm. */
	static Appointment walkIn(BookingRequest request, List<BookedService> services, Instant now) {
		var visit = new Appointment(request, services, now);
		visit.source = Source.WALK_IN;
		visit.status = AppointmentStatus.CONFIRMED;
		visit.preferredAt = now;
		visit.scheduledAt = now;
		return visit;
	}

	private Appointment(BookingRequest request, List<BookedService> services, Instant now) {
		type = request.type();
		contactName = request.contactName().trim();
		contactEmail = request.contactEmail().trim();
		contactPhone = request.contactPhone().trim();
		plateNumber = request.plateNumber().trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
		make = request.make().trim();
		model = request.model().trim();
		problem = request.problem() == null ? "" : request.problem().trim();
		createdAt = now;
		trackingToken = newToken();
		this.services.addAll(services);
	}

	void confirm(Instant time) {
		move(AppointmentStatus.REQUESTED, AppointmentStatus.CONFIRMED);
		scheduledAt = time;
	}

	void reject() {
		move(AppointmentStatus.REQUESTED, AppointmentStatus.REJECTED);
	}

	void cancel() {
		move(AppointmentStatus.CONFIRMED, AppointmentStatus.CANCELLED);
	}

	void checkIn(Customer customer, Vehicle vehicle) {
		move(AppointmentStatus.CONFIRMED, AppointmentStatus.CHECKED_IN);
		this.customer = customer;
		this.vehicle = vehicle;
	}

	private void move(AppointmentStatus from, AppointmentStatus to) {
		if (status != from) {
			throw Problem.conflict("INVALID_TRANSITION", "This appointment has already been handled.");
		}
		status = to;
	}

	/** The old link stops working. */
	public void renewLink(String email) {
		contactEmail = email;
		trackingToken = newToken();
	}

	/** 256 random bits: it cannot be guessed. */
	private static String newToken() {
		var bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		return HexFormat.of().formatHex(bytes);
	}

	/** Names of the services, or the problem described by the client. */
	public String title() {
		return services.isEmpty() ? problem
				: services.stream().map(BookedService::name).collect(Collectors.joining(", "));
	}

	/** Tax included. Null for a diagnosis, which has no price yet. */
	public BigDecimal total() {
		return services.isEmpty() ? null
				: services.stream().map(BookedService::price).reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	public Long id() {
		return id;
	}

	public BookingType type() {
		return type;
	}

	public Source source() {
		return source;
	}

	public AppointmentStatus status() {
		return status;
	}

	public String contactName() {
		return contactName;
	}

	public String contactEmail() {
		return contactEmail;
	}

	public String contactPhone() {
		return contactPhone;
	}

	public String plateNumber() {
		return plateNumber;
	}

	public String make() {
		return make;
	}

	public String model() {
		return model;
	}

	public String problem() {
		return problem;
	}

	public Instant preferredAt() {
		return preferredAt;
	}

	public Instant scheduledAt() {
		return scheduledAt;
	}

	public String trackingToken() {
		return trackingToken;
	}

	public Instant createdAt() {
		return createdAt;
	}

	public Customer customer() {
		return customer;
	}

	public Vehicle vehicle() {
		return vehicle;
	}

	public List<BookedService> services() {
		return services;
	}

}
