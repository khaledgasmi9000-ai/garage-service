package com.garage.workshop.business;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.garage.workshop.appointment.Appointment;
import com.garage.workshop.appointment.AppointmentRepository;
import com.garage.workshop.appointment.AppointmentService;
import com.garage.workshop.appointment.AppointmentStatus;
import com.garage.workshop.appointment.BookingRequest;
import com.garage.workshop.appointment.BookingType;
import com.garage.workshop.common.PageResult;
import com.garage.workshop.common.Paging;
import com.garage.workshop.common.Problem;
import com.garage.workshop.common.Search;
import com.garage.workshop.customer.Customer;
import com.garage.workshop.customer.CustomerRepository;
import com.garage.workshop.customer.Vehicle;
import com.garage.workshop.order.OrderStatus;
import com.garage.workshop.order.RepairOrder;
import com.garage.workshop.order.RepairOrderRepository;
import com.garage.workshop.order.RepairOrderService;
import com.garage.workshop.tracking.TrackingService;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** What a company sees and does. Every method starts from the company of the token. */
@Service
@Transactional(readOnly = true)
class BusinessService {

	private static final String REQUIRED = "Fill in all the required fields.";

	record Me(String fullName, String companyName, String phone) {
	}

	record CompanyVehicle(long id, String plateNumber, String make, String model) {

		static CompanyVehicle of(Vehicle v) {
			return new CompanyVehicle(v.id(), v.plateNumber(), v.make(), v.model());
		}

	}

	record CompanyVisit(long id, BookingType type, AppointmentStatus status, String title, String plateNumber,
			String vehicle, String bookedBy, Instant preferredAt, Instant scheduledAt) {

		static CompanyVisit of(Appointment a) {
			return new CompanyVisit(a.id(), a.type(), a.status(), a.title(), a.plateNumber(),
					a.make() + " " + a.model(), a.contactName(), a.preferredAt(), a.scheduledAt());
		}

	}

	/** Without the mechanic: this is internal to the shop. */
	record CompanyOrder(long id, String number, BookingType type, OrderStatus status, String title,
			String plateNumber, String vehicle, String bookedBy, Instant updatedAt) {

		static CompanyOrder of(RepairOrder o) {
			var visit = o.appointment();
			return new CompanyOrder(o.id(), o.number(), visit.type(), o.status(), visit.title(),
					visit.vehicle().plateNumber(), visit.vehicle().label(), visit.contactName(), o.updatedAt());
		}

	}

	record CompanyBooking(@NotNull(message = REQUIRED) BookingType type,
			@Size(max = 20, message = "Choose 20 services at most.") List<@NotNull(message = REQUIRED) Long> serviceIds,
			@Size(max = 1000, message = "The description of the problem is too long.") String problem,
			@NotBlank(message = REQUIRED) @Size(max = 30, message = "The phone number is too long.") String phone,
			@NotBlank(message = REQUIRED) @Size(max = 30, message = "The number plate is too long.") String plateNumber,
			@NotBlank(message = REQUIRED) @Size(max = 60, message = "The make is too long.") String make,
			@NotBlank(message = REQUIRED) @Size(max = 60, message = "The model is too long.") String model,
			Instant preferredAt) {
	}

	private final CustomerRepository customers;
	private final AppointmentRepository appointments;
	private final AppointmentService booking;
	private final RepairOrderRepository orders;
	private final RepairOrderService repairs;
	private final TrackingService tracking;

	BusinessService(CustomerRepository customers, AppointmentRepository appointments, AppointmentService booking,
			RepairOrderRepository orders, RepairOrderService repairs, TrackingService tracking) {
		this.customers = customers;
		this.appointments = appointments;
		this.booking = booking;
		this.orders = orders;
		this.repairs = repairs;
		this.tracking = tracking;
	}

	/** A number that is missing, unknown, or of an individual client gives access to nothing. */
	private Customer company(BusinessUser user) {
		return Optional.ofNullable(user.customerId())
			.flatMap(customers::findById)
			.filter(Customer::isCompany)
			.orElseThrow(Problem::forbidden);
	}

	Me me(BusinessUser user) {
		var company = company(user);
		return new Me(user.fullName(), company.name(), company.phone());
	}

	List<CompanyVehicle> vehicles(BusinessUser user) {
		return company(user).vehicles().stream().map(CompanyVehicle::of).toList();
	}

	/** Those that have not started yet, soonest first. */
	List<CompanyVisit> visits(BusinessUser user) {
		return appointments.toCome(company(user).id()).stream().map(CompanyVisit::of).toList();
	}

	@Transactional
	void book(CompanyBooking form, BusinessUser user) {
		var company = company(user);
		String email = user.email() == null || user.email().isBlank() ? company.email() : user.email();
		booking.bookForCompany(company, new BookingRequest(form.type(), form.serviceIds(), form.problem(),
				user.fullName(), email, form.phone(), form.plateNumber(), form.make(), form.model(),
				form.preferredAt(), null));
	}

	PageResult<CompanyOrder> orders(String search, Set<OrderStatus> statuses, Paging paging, BusinessUser user) {
		return PageResult.of(orders.searchOfCustomer(company(user).id(),
				statuses.isEmpty() ? EnumSet.allOf(OrderStatus.class) : statuses, Search.key(search),
				paging.request()), CompanyOrder::of);
	}

	TrackingService.Tracking order(long id, BusinessUser user) {
		return tracking.view(find(id, user));
	}

	@Transactional
	TrackingService.Tracking approve(long id, int revision, BusinessUser user) {
		var order = find(id, user);
		repairs.approve(order, revision, user.fullName());
		return tracking.view(order);
	}

	@Transactional
	TrackingService.Tracking refuse(long id, int revision, String reason, BusinessUser user) {
		var order = find(id, user);
		repairs.refuse(order, revision, reason, user.fullName());
		return tracking.view(order);
	}

	/** The repair of another company answers as if it did not exist. */
	private RepairOrder find(long id, BusinessUser user) {
		var company = company(user);
		return orders.findById(id)
			.filter(order -> order.appointment().customer().id().equals(company.id()))
			.orElseThrow(Problem::notFound);
	}

}
