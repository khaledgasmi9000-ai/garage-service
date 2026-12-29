package com.garage.workshop.customer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.garage.workshop.common.PageResult;
import com.garage.workshop.common.Paging;
import com.garage.workshop.common.Problem;
import com.garage.workshop.events.Events;
import com.garage.workshop.order.OrderSummary;
import com.garage.workshop.order.RepairOrderRepository;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Service
@Transactional(readOnly = true)
class CustomerService {

	private static final String COMPANY = "Check the name, tax number and address of the company.";
	private static final String CHECK = "Check the name, phone and email.";

	record CustomerInput(@NotBlank(message = CHECK) @Size(max = 120, message = CHECK) String fullName,
			@NotNull(message = CHECK) @Email(regexp = "\\S+@\\S+\\.\\S+", message = CHECK) @Size(max = 255, message = CHECK) String email,
			@NotNull(message = CHECK) @Pattern(regexp = "\\+?[\\d\\s().-]{8,20}", message = CHECK) String phone,
			@Valid Company company) {
	}

	/** Absent for an individual. */
	record Company(@NotBlank(message = COMPANY) @Size(max = 120, message = COMPANY) String name,
			@NotBlank(message = COMPANY) @Size(max = 40, message = COMPANY) String taxNumber,
			@NotBlank(message = COMPANY) @Size(max = 255, message = COMPANY) String address) {

		static Company of(Customer c) {
			return c.isCompany() ? new Company(c.name(), c.taxNumber(), c.address()) : null;
		}

	}

	record CustomerRow(long id, String fullName, String email, String phone, Company company, int vehicleCount) {

		static CustomerRow of(Customer c) {
			return new CustomerRow(c.id(), c.fullName(), c.email(), c.phone(), Company.of(c), c.vehicles().size());
		}

	}

	record VehicleView(long id, String plateNumber, String make, String model, Integer mileage) {

		static VehicleView of(Vehicle v) {
			return new VehicleView(v.id(), v.plateNumber(), v.make(), v.model(), v.mileage());
		}

	}

	record CustomerDetail(long id, String fullName, String email, String phone, Company company,
			int vehicleCount,
			List<VehicleView> vehicles, List<OrderSummary> orders) {
	}

	private final CustomerRepository customers;
	private final RepairOrderRepository orders;
	private final Events events;

	CustomerService(CustomerRepository customers, RepairOrderRepository orders, Events events) {
		this.customers = customers;
		this.orders = orders;
		this.events = events;
	}

	PageResult<CustomerRow> list(String search, Paging paging) {
		return PageResult.of(customers.search(search.trim().toLowerCase(Locale.ROOT), paging.request()),
				CustomerRow::of);
	}

	CustomerDetail detail(long id) {
		var c = customers.findById(id).orElseThrow(Problem::notFound);
		var vehicles = c.vehicles().stream().map(VehicleView::of).toList();
		return new CustomerDetail(c.id(), c.fullName(), c.email(), c.phone(), Company.of(c), vehicles.size(), vehicles,
				orders.ofCustomer(id).stream().map(OrderSummary::of).toList());
	}

	/** Individuals are added when their car is checked in. A company needs a record first, for its accounts. */
	@Transactional
	CustomerDetail addCompany(CustomerInput input) {
		if (input.company() == null) {
			throw Problem.invalid(COMPANY);
		}
		var customer = new Customer(input.fullName().trim(), input.email(), input.phone().trim());
		describe(customer, input.company());
		customers.save(customer);
		tellBilling(customer);
		return detail(customer.id());
	}

	/** Billing keeps a copy of the companies, for the monthly invoices. */
	private void tellBilling(Customer customer) {
		var client = new LinkedHashMap<String, Object>();
		client.put("customerId", customer.id());
		client.put("name", customer.name());
		client.put("contactName", customer.fullName());
		client.put("email", customer.email());
		client.put("phone", customer.phone());
		client.put("taxNumber", customer.taxNumber());
		client.put("address", customer.address());
		events.publish("client.updated", client);
	}

	private static void describe(Customer customer, Company company) {
		if (company == null) {
			customer.describeCompany(null, null, null);
		}
		else {
			customer.describeCompany(company.name().trim(), company.taxNumber().trim(), company.address().trim());
		}
	}

	/**
	 * A wrong email may have reached a stranger. When it changes, each repair in progress gets a new private
	 * link, sent to the new address, and the old link stops working. Issued invoices keep the old details.
	 * In a company, the visits booked by someone else keep their own contact.
	 */
	@Transactional
	CustomerDetail change(long id, CustomerInput input) {
		var customer = customers.findById(id).orElseThrow(Problem::notFound);
		String oldEmail = customer.email();
		boolean wasCompany = customer.isCompany();
		boolean newEmail = !oldEmail.equalsIgnoreCase(input.email());
		customer.update(input.fullName().trim(), input.email(), input.phone().trim());
		describe(customer, input.company());
		if (wasCompany || customer.isCompany()) {
			tellBilling(customer);
		}
		if (newEmail) {
			for (var order : orders.ofCustomer(id)) {
				boolean theirs = !customer.isCompany()
						|| oldEmail.equalsIgnoreCase(order.appointment().contactEmail());
				if (theirs && !order.status().isClosed()) {
					order.appointment().renewLink(customer.email());
					events.publishForClient("tracking.link-renewed", order.appointment(),
							Map.of("orderNumber", order.number()));
				}
			}
		}
		return detail(id);
	}

}
