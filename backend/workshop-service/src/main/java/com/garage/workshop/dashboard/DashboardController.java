package com.garage.workshop.dashboard;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.garage.workshop.appointment.AppointmentRepository;
import com.garage.workshop.appointment.AppointmentStatus;
import com.garage.workshop.order.OrderStatus;
import com.garage.workshop.order.RepairOrderRepository;
import com.garage.workshop.settings.SettingsService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Days and months are those of the shop, not of the server. The low stock comes from Inventory, the amounts from Billing. */
@Tag(name = "Dashboard")
@RestController
class DashboardController {

	/** @param openOrders number of repairs in each status, without the closed ones */
	record Dashboard(long visitsToConfirm, long visitsToday, Map<OrderStatus, Long> openOrders) {
	}

	private final AppointmentRepository appointments;
	private final RepairOrderRepository orders;
	private final SettingsService settings;
	private final Clock clock;

	DashboardController(AppointmentRepository appointments, RepairOrderRepository orders, SettingsService settings, Clock clock) {
		this.appointments = appointments;
		this.orders = orders;
		this.settings = settings;
		this.clock = clock;
	}

	@Operation(summary = "Visits and open repairs")
	@GetMapping("/api/workshop/dashboard")
	@PreAuthorize("hasRole('MANAGER')")
	@Transactional(readOnly = true)
	Dashboard dashboard() {
		var zone = settings.current().timeZone();
		var today = LocalDate.ofInstant(clock.instant(), zone);

		var open = new EnumMap<OrderStatus, Long>(OrderStatus.class);
		orders.countByStatus().stream().filter(row -> !row.status().isClosed())
			.forEach(row -> open.put(row.status(), row.number()));

		return new Dashboard(appointments.countByStatus(AppointmentStatus.REQUESTED),
				appointments.countExpected(today.atStartOfDay(zone).toInstant(),
						today.plusDays(1).atStartOfDay(zone).toInstant()),
				open);
	}

}
