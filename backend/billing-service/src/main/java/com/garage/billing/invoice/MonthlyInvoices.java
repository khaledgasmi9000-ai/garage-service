package com.garage.billing.invoice;

import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Looks every hour, and at the start: a computer that was off on the 1st makes the invoices when it is on again. */
@Component
class MonthlyInvoices {

	private static final Logger log = LoggerFactory.getLogger(MonthlyInvoices.class);

	private final BillingService billing;

	MonthlyInvoices(BillingService billing) {
		this.billing = billing;
	}

	/** The first look waits a little, for the events received while the service was stopped. */
	@Scheduled(initialDelayString = "${garage.monthly-first-look:2}", fixedDelay = 60, timeUnit = TimeUnit.MINUTES)
	void look() {
		int made = billing.invoiceEndedMonths();
		if (made > 0) {
			log.info("Monthly invoices made: {}", made);
		}
	}

}
