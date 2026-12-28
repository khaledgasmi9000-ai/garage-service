package com.garage.workshop.appointment;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Copy of the service at booking time: a later price change does not affect the client. */
@Embeddable
public record BookedService(@Column(name = "service_offering_id") long serviceId,
		@Column(name = "service_name") String name, @Column(name = "service_price") BigDecimal price) {
}
