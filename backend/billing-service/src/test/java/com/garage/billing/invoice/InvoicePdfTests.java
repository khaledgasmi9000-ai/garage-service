package com.garage.billing.invoice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import com.garage.billing.invoice.InvoiceService.InvoiceDetail;
import com.garage.billing.invoice.InvoiceService.InvoiceRepair;
import com.garage.billing.invoice.InvoiceService.InvoiceSummary;
import com.garage.billing.shop.ShopDetails;

/** The files stay in target, to look at them. */
class InvoicePdfTests {

	private final InvoicePdf pdf = new InvoicePdf();

	@Test
	void theFileHoldsWhatTheScreenShows() throws Exception {
		var file = write("invoice.pdf", "TND", "محمد الطرابلسي", 2);
		assertThat(file.getNumberOfPages()).isEqualTo(1);
		assertThat(text(file, 1)).contains("Garage El Medina", "INV-2026-0001", "1 January 2027", "187 TU 902",
				"Work 1, été", "1.5 h", "1,210.000", "Tax (19%)", "1,439.900 TND");
	}

	@Test
	void theCurrencyDecidesTheDecimals() throws Exception {
		assertThat(text(write("euro.pdf", "EUR", "Hela", 1), 1)).contains("1,439.90 EUR").doesNotContain("1,439.900");
	}

	@Test
	void aLongInvoiceContinuesWithItsTitles() throws Exception {
		var file = write("long.pdf", "TND", "Hela", 60);
		assertThat(file.getNumberOfPages()).isGreaterThan(1);
		assertThat(text(file, 2)).contains("Description", "Unit price");
	}

	@Test
	void aMonthlyInvoiceShowsTheCompanyAndEachRepair() throws Exception {
		assertThat(text(write("monthly.pdf", "TND", "Carthage Livraison", 2, "2026-12"), 1))
			.contains("Carthage Livraison", "Tax number: 1234567/A/M/000", "December 2026", "Repairs: 2", "RO-2026-0001",
					"RO-2026-0002", "Citroen Berlingo");
	}

	private PdfReader write(String name, String currency, String customer, int lines) throws Exception {
		return write(name, currency, customer, lines, null);
	}

	private PdfReader write(String name, String currency, String customer, int lines, String month) throws Exception {
		var shop = mock(ShopDetails.class);
		when(shop.name()).thenReturn("Garage El Medina");
		when(shop.address()).thenReturn("12 Rue des Ateliers, Tunis");
		when(shop.phone()).thenReturn("+216 71 555 012");
		when(shop.currency()).thenReturn(currency);
		when(shop.timeZone()).thenReturn(ZoneId.of("Africa/Tunis"));
		var amount = new BigDecimal("1210.000");
		var issuedAt = Instant.parse("2026-12-31T23:30:00Z"); // Already the next year in Tunis.
		var work = IntStream.rangeClosed(1, lines).mapToObj(i -> new PriceLine(PriceLine.Type.LABOR,
				"Work " + i + ", été", new BigDecimal("1.50"), amount, amount)).toList();
		var repairs = new java.util.ArrayList<InvoiceRepair>();
		repairs.add(new InvoiceRepair(1, "RO-2026-0001", "187 TU 902", "Peugeot 208", issuedAt, work, amount));
		if (month != null) {
			repairs.add(new InvoiceRepair(2, "RO-2026-0002", "201 TU 4410", "Citroen Berlingo", issuedAt, work, amount));
		}
		var invoice = new InvoiceDetail(
				new InvoiceSummary(1, "INV-2026-0001", month, repairs.size(), 1L, "RO-2026-0001", "187 TU 902", customer,
						new BigDecimal("1439.900"), issuedAt),
				"client@mail.example", "+216 22 555 102", month == null ? null : "1234567/A/M/000",
				month == null ? null : "8 Rue du Lac, Tunis", repairs, amount, new BigDecimal("19.00"),
				new BigDecimal("229.900"));
		byte[] content = pdf.write(invoice, shop);
		Files.write(Path.of("target", name), content);
		return new PdfReader(content);
	}

	private static String text(PdfReader file, int page) throws Exception {
		return new PdfTextExtractor(file).getTextFromPage(page);
	}

}
