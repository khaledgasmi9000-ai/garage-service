package com.garage.workshop.order;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Embeddable
public record StatusChange(@Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) OrderStatus status,
		String changedBy, Instant changedAt) {
}
