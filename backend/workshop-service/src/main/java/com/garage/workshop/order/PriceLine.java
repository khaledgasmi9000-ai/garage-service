package com.garage.workshop.order;

import java.math.BigDecimal;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.garage.workshop.common.Money;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Line of a quote or of an invoice. Amounts are before tax. */
@Embeddable
public record PriceLine(@Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) Type type, Long partId,
		String description, BigDecimal quantity, BigDecimal unitPrice, BigDecimal lineTotal) {

	public enum Type {

		SERVICE, PART, LABOR

	}

	static PriceLine of(Type type, Long partId, String description, BigDecimal quantity, BigDecimal unitPrice) {
		return new PriceLine(type, partId, description, quantity, unitPrice, Money.round(quantity.multiply(unitPrice)));
	}

}
