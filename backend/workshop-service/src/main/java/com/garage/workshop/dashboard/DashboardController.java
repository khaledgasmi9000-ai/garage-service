package com.garage.workshop.dashboard;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.garage.workshop.appointment.AppointmentRepository;
import com.garage.workshop.appointment.AppointmentStatus;
import com.garage.workshop.invoice.InvoiceService;
import com.garage.workshop.order.OrderStatus;
import com.garage.workshop.order.RepairOrderRepository;
import com.garage.workshop.settings.SettingsService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/** Days and months are those of the shop, not of the server. The low stock comes from Inventory. */
@Tag(name = "Dashboard")
@RestController
class DashboardController {

	private static final int MONTHS = 6;

	/** @param total tax included */
	record MonthTotal(YearMonth month, long invoices, BigDecimal total) {
	}

	/**
	 * @param openOrders number of repairs in each status, without the closed ones
	 * @param months oldest first, the current month last
	 */
	record Dashboard(long visitsToConfirm, long visitsToday, Map<OrderStatus, Long> openOrders,
			List<MonthTotal> months) {
	}

	private final AppointmentRepository appointments;
	private final RepairOrderRepository orders;
	private final InvoiceService invoices;
	private final SettingsService settings;
	private final Clock clock;

	DashboardController(AppointmentRepository appointments, RepairOrderRepository orders, InvoiceService invoices,
			SettingsService settings, Clock clock) {
		this.appointments = appointments;
		this.orders = orders;
		this.invoices = invoices;
		this.settings = settings;
		this.clock = clock;
	}

	@Operation(summary = "Visits, open repairs and amounts invoiced in the last six months")
	@GetMapping("/api/workshop/dashboard")
	@PreAuthorize("hasRole('MANAGER')")
	@Transactional(readOnly = true)
	Dashboard dashboard() {
		var zone = settings.current().timeZone();
		var today = LocalDate.ofInstant(clock.instant(), zone);
		var first = YearMonth.from(today).minusMonths(MONTHS - 1);

		var open = new EnumMap<OrderStatus, Long>(OrderStatus.class);
		orders.countByStatus().stream().filter(row -> !row.status().isClosed())
			.forEach(row -> open.put(row.status(), row.number()));

		var amounts = invoices.amountsSince(first.atDay(1).atStartOfDay(zone).toInstant());
		var months = IntStream.range(0, MONTHS).mapToObj(first::plusMonths).map(month -> {
			var inMonth = amounts.stream().filter(a -> YearMonth.from(a.issuedAt().atZone(zone)).equals(month)).toList();
			return new MonthTotal(month, inMonth.size(),
					inMonth.stream().map(InvoiceService.Amount::total).reduce(BigDecimal.ZERO, BigDecimal::add));
		}).toList();

		return new Dashboard(appointments.countByStatus(AppointmentStatus.REQUESTED),
				appointments.countExpected(today.atStartOfDay(zone).toInstant(),
						today.plusDays(1).atStartOfDay(zone).toInstant()),
				open, months);
	}

}
