package com.garage.workshop.appointment;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.garage.workshop.common.PageResult;
import com.garage.workshop.common.Paging;
import com.garage.workshop.common.Problem;
import com.garage.workshop.common.Search;
import com.garage.workshop.customer.Customer;
import com.garage.workshop.customer.CustomerRepository;
import com.garage.workshop.customer.Vehicle;
import com.garage.workshop.customer.VehicleRepository;
import com.garage.workshop.events.Events;
import com.garage.workshop.offering.OfferingService;
import com.garage.workshop.order.OrderDetail;
import com.garage.workshop.order.RepairOrder;
import com.garage.workshop.order.RepairOrderRepository;
import com.garage.workshop.order.RepairOrderService;
import com.garage.workshop.staff.CurrentUser;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;

@Service
@Transactional(readOnly = true)
public class AppointmentService {

	/** Company that booked, or that owns a car with this plate. */
	record CompanyView(long id, String name) {

		static CompanyView of(Customer c) {
			return c == null || !c.isCompany() ? null : new CompanyView(c.id(), c.name());
		}

	}

	record AppointmentView(long id, BookingType type, Appointment.Source source, AppointmentStatus status,
			List<BookedService> services, BigDecimal total, String problem, String contactName, String contactEmail,
			String contactPhone, String plateNumber, String make, String model, Instant preferredAt,
			Instant scheduledAt, Instant createdAt, Long repairOrderId, CompanyView company) {

		static AppointmentView of(Appointment a, Long repairOrderId, Customer owner) {
			return new AppointmentView(a.id(), a.type(), a.source(), a.status(), List.copyOf(a.services()), a.total(),
					a.problem(), a.contactName(), a.contactEmail(), a.contactPhone(), a.plateNumber(), a.make(),
					a.model(), a.preferredAt(), a.scheduledAt(), a.createdAt(), repairOrderId,
					CompanyView.of(a.customer() == null ? owner : a.customer()));
		}

	}

	record CheckIn(Long customerId,
			@PositiveOrZero(message = "Check the mileage.") @Max(value = 9_999_999, message = "Check the mileage.") Integer mileage,
			String mechanicId) {
	}

	private final AppointmentRepository appointments;
	private final CustomerRepository customers;
	private final VehicleRepository vehicles;
	private final OfferingService offerings;
	private final RepairOrderRepository orders;
	private final RepairOrderService repairs;
	private final Events events;
	private final Clock clock;

	AppointmentService(AppointmentRepository appointments, CustomerRepository customers, VehicleRepository vehicles,
			OfferingService offerings, RepairOrderRepository orders, RepairOrderService repairs, Events events,
			Clock clock) {
		this.appointments = appointments;
		this.customers = customers;
		this.vehicles = vehicles;
		this.offerings = offerings;
		this.orders = orders;
		this.repairs = repairs;
		this.events = events;
		this.clock = clock;
	}

	PageResult<AppointmentView> list(Instant from, Instant to, Paging paging) {
		var page = appointments.list(Search.from(from), Search.to(to), paging.request());
		Map<Long, Long> orderIds = orders.findByAppointmentIn(page.getContent()).stream()
			.collect(Collectors.toMap(order -> order.appointment().id(), RepairOrder::id));
		Map<String, Customer> owners = vehicles
			.ofCompanies(page.getContent().stream().map(Appointment::plateNumber).collect(Collectors.toSet()))
			.stream()
			.collect(Collectors.toMap(Vehicle::plateNumber, Vehicle::customer));
		return PageResult.of(page, a -> AppointmentView.of(a, orderIds.get(a.id()), owners.get(a.plateNumber())));
	}

	@Transactional
	void book(BookingRequest request) {
		checkDate(request);
		announce(Appointment.online(request, services(request), clock.instant()));
	}

	/** The company was checked by the caller. */
	@Transactional
	public void bookForCompany(Customer company, BookingRequest request) {
		checkDate(request);
		announce(Appointment.business(company, request, services(request), clock.instant()));
	}

	private void checkDate(BookingRequest request) {
		if (request.preferredAt() == null || !request.preferredAt().isAfter(clock.instant())) {
			throw Problem.invalid("Choose a date in the future.");
		}
	}

	private void announce(Appointment booked) {
		var visit = appointments.save(booked);
		events.publishForClient("appointment.requested", visit,
				visit.total() == null ? Map.of() : Map.of("total", visit.total()));
	}

	@Transactional
	AppointmentView walkIn(BookingRequest request) {
		return AppointmentView.of(appointments.save(Appointment.walkIn(request, services(request), clock.instant())),
				null, null);
	}

	/** The browser only sends the ids: names and prices come from the database. */
	private List<BookedService> services(BookingRequest request) {
		if (request.type() == BookingType.DIAGNOSIS) {
			if (request.problem() == null || request.problem().isBlank()) {
				throw Problem.invalid(BookingRequest.REQUIRED);
			}
			return List.of();
		}
		if (request.serviceIds() == null || request.serviceIds().isEmpty()) {
			throw Problem.invalid("Choose at least one service.");
		}
		return request.serviceIds().stream().distinct()
			.map(offerings::bookable)
			.map(o -> new BookedService(o.id(), o.name(), o.price()))
			.toList();
	}

	@Transactional
	AppointmentView confirm(long id, Instant time) {
		var visit = visit(id);
		visit.confirm(time);
		events.publishForClient("appointment.confirmed", visit, Map.of("scheduledAt", time));
		return AppointmentView.of(visit, null, null);
	}

	@Transactional
	AppointmentView reject(long id, String reason) {
		var visit = visit(id);
		visit.reject();
		events.publishForClient("appointment.rejected", visit, Map.of("reason", reason == null ? "" : reason.trim()));
		return AppointmentView.of(visit, null, null);
	}

	@Transactional
	AppointmentView cancel(long id) {
		var visit = visit(id);
		visit.cancel();
		events.publishForClient("appointment.cancelled", visit, Map.of("scheduledAt", visit.scheduledAt()));
		return AppointmentView.of(visit, null, null);
	}

	/** Creates or links the customer, unless a company booked, and the vehicle. Then opens the repair order. */
	@Transactional
	OrderDetail checkIn(long id, CheckIn input, CurrentUser user) {
		var visit = visit(id);
		Customer customer = visit.customer() != null ? visit.customer() : customer(visit, input.customerId());
		Vehicle vehicle = vehicles.findByPlateNumber(visit.plateNumber())
			.orElseGet(() -> new Vehicle(visit.plateNumber(), visit.make(), visit.model()));
		vehicle.arrive(customer, input.mileage());
		visit.checkIn(customer, vehicles.save(vehicle));
		return repairs.open(visit, input.mechanicId(), user);
	}

	private Customer customer(Appointment visit, Long id) {
		return id == null
				? customers.save(new Customer(visit.contactName(), visit.contactEmail(), visit.contactPhone()))
				: customers.findById(id).orElseThrow(Problem::notFound);
	}

	private Appointment visit(long id) {
		return appointments.findById(id).orElseThrow(Problem::notFound);
	}

}
