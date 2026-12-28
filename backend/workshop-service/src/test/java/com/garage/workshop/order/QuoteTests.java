package com.garage.workshop.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.garage.workshop.appointment.BookedService;

class QuoteTests {

	private static final BigDecimal TAX = new BigDecimal("19");

	@Test
	void taxIsAddedToTheLinesOfADiagnosis() {
		var quote = Quote.fromLines(List.of(
				PriceLine.of(PriceLine.Type.PART, 7L, "Battery", new BigDecimal("1"), new BigDecimal("245")),
				PriceLine.of(PriceLine.Type.LABOR, null, "Replace", new BigDecimal("0.5"), new BigDecimal("35"))), TAX);

		assertThat(quote.subtotal()).isEqualByComparingTo("262.500");
		assertThat(quote.taxAmount()).isEqualByComparingTo("49.875");
		assertThat(quote.total()).isEqualByComparingTo("312.375");
	}

	@Test
	void halfAMillimeIsRoundedUp() {
		var line = PriceLine.of(PriceLine.Type.LABOR, null, "Work", new BigDecimal("0.5"), new BigDecimal("0.001"));

		assertThat(line.lineTotal()).isEqualByComparingTo("0.001");
	}

	@Test
	void theAmountBeforeTaxOfAFixedPriceIsCalculatedBackwards() {
		var quote = fixedPrice("145");

		assertThat(quote.total()).isEqualByComparingTo("145");
		assertThat(quote.subtotal()).isEqualByComparingTo("121.849");
		assertThat(quote.taxAmount()).isEqualByComparingTo("23.151");
	}

	@ParameterizedTest
	@CsvSource({ "10;10;10", "135;60", "0.001;0.001;0.001", "99.999;33.333;145;0.5" })
	void theClientPaysExactlyTheDisplayedPrices(String prices) {
		var quote = fixedPrice(prices.split(";"));

		assertThat(quote.total())
			.isEqualByComparingTo(Stream.of(prices.split(";")).map(BigDecimal::new).reduce(BigDecimal::add).orElseThrow());
		assertThat(quote.subtotal().add(quote.taxAmount())).isEqualByComparingTo(quote.total());
		assertThat(quote.lines().stream().map(PriceLine::lineTotal).reduce(BigDecimal::add).orElseThrow())
			.isEqualByComparingTo(quote.subtotal());
	}

	private static Quote fixedPrice(String... prices) {
		return Quote.fixedPrice(
				Stream.of(prices).map(price -> new BookedService(1, "Service", new BigDecimal(price))).toList(), TAX,
				Instant.EPOCH);
	}

}
