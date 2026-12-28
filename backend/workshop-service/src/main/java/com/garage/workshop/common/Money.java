package com.garage.workshop.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Amounts have three decimals, because the Tunisian dinar has three. */
public final class Money {

	public static final int DECIMALS = 3;

	private Money() {
	}

	public static BigDecimal round(BigDecimal amount) {
		return amount.setScale(DECIMALS, RoundingMode.HALF_UP);
	}

	public static BigDecimal percent(BigDecimal amount, BigDecimal rate) {
		return round(amount.multiply(rate).movePointLeft(2));
	}

	/** Removes the tax from an amount that includes it. */
	public static BigDecimal beforeTax(BigDecimal amount, BigDecimal rate) {
		return amount.divide(BigDecimal.ONE.add(rate.movePointLeft(2)), DECIMALS, RoundingMode.HALF_UP);
	}

}
