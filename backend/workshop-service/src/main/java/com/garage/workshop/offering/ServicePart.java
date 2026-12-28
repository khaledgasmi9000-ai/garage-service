package com.garage.workshop.offering;

import jakarta.persistence.Embeddable;

/** A part used by a fixed-price service, for one car. */
@Embeddable
public record ServicePart(long partId, String partName, int quantity) {
}
