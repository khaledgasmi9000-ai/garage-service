package com.garage.billing.invoice;

import java.math.BigDecimal;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Line of the quote that the client accepted. Amounts are before tax. */
@Embeddable
public record PriceLine(@Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) Type type, String description,
		BigDecimal quantity, BigDecimal unitPrice, BigDecimal lineTotal) {

	public enum Type {

		SERVICE, PART, LABOR

	}

}
