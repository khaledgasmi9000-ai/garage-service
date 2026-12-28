package com.garage.workshop.customer;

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

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Service
@Transactional(readOnly = true)
class CustomerService {

	private static final String CHECK = "Check the name, phone and email.";

	record CustomerInput(@NotBlank(message = CHECK) @Size(max = 120, message = CHECK) String fullName,
			@NotNull(message = CHECK) @Email(regexp = "\\S+@\\S+\\.\\S+", message = CHECK) @Size(max = 255, message = CHECK) String email,
			@NotNull(message = CHECK) @Pattern(regexp = "\\+?[\\d\\s().-]{8,20}", message = CHECK) String phone) {
	}

	record CustomerRow(long id, String fullName, String email, String phone, int vehicleCount) {

		static CustomerRow of(Customer c) {
			return new CustomerRow(c.id(), c.fullName(), c.email(), c.phone(), c.vehicles().size());
		}

	}

	record VehicleView(long id, String plateNumber, String make, String model, Integer mileage) {

		static VehicleView of(Vehicle v) {
			return new VehicleView(v.id(), v.plateNumber(), v.make(), v.model(), v.mileage());
		}

	}

	record CustomerDetail(long id, String fullName, String email, String phone, int vehicleCount,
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
		return new CustomerDetail(c.id(), c.fullName(), c.email(), c.phone(), vehicles.size(), vehicles,
				orders.ofCustomer(id).stream().map(OrderSummary::of).toList());
	}

	/**
	 * A wrong email may have reached a stranger. When it changes, each repair in progress gets a new private
	 * link, sent to the new address, and the old link stops working. Issued invoices keep the old details.
	 */
	@Transactional
	CustomerDetail change(long id, CustomerInput input) {
		var customer = customers.findById(id).orElseThrow(Problem::notFound);
		boolean newEmail = !customer.email().equalsIgnoreCase(input.email());
		customer.update(input.fullName().trim(), input.email(), input.phone().trim());
		if (newEmail) {
			for (var order : orders.ofCustomer(id)) {
				if (!order.status().isClosed()) {
					order.appointment().renewLink(customer.email());
					events.publishForClient("tracking.link-renewed", order.appointment(),
							Map.of("orderNumber", order.number()));
				}
			}
		}
		return detail(id);
	}

}
