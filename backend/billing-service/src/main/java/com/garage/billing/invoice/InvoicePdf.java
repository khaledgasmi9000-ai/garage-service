package com.garage.billing.invoice;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Currency;
import java.util.Locale;

import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.PageSize;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import com.garage.billing.invoice.InvoiceService.InvoiceDetail;
import com.garage.billing.invoice.InvoiceService.InvoiceRepair;
import com.garage.billing.shop.ShopDetails;

/** Draws an invoice on A4 pages, with the same content as the screen. */
@Component
class InvoicePdf {

	private static final Color LINE = new Color(0xD9DAD6);
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

	private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

	private final BaseFont regular = load("DejaVuSans.ttf");
	private final BaseFont bold = load("DejaVuSans-Bold.ttf");

	byte[] write(InvoiceDetail invoice, ShopDetails shop) {
		var summary = invoice.summary();
		var money = money(shop.currency());
		var out = new ByteArrayOutputStream();
		var document = new Document(PageSize.A4, 48, 48, 48, 48);
		PdfWriter.getInstance(document, out);
		document.addTitle("Invoice " + summary.number());
		document.open();

		var head = table(1, 1);
		head.addCell(text(shop.name(), font(bold, 15), Element.ALIGN_LEFT));
		head.addCell(text("Invoice", font(bold, 18), Element.ALIGN_RIGHT));
		head.addCell(text(shop.address() + "\n" + shop.phone(), font(regular, 9), Element.ALIGN_LEFT));
		head.addCell(text(summary.number() + "\n" + DATE.format(summary.issuedAt().atZone(shop.timeZone())),
				font(regular, 9), Element.ALIGN_RIGHT));
		head.setSpacingAfter(28);
		document.add(head);

		var parties = table(1, 1);
		parties.addCell(text(summary.customerName(), font(bold, 10), Element.ALIGN_LEFT));
		boolean monthly = summary.month() != null;
		parties.addCell(text(monthly ? MONTH.format(YearMonth.parse(summary.month())) : summary.plateNumber(),
				font(bold, 10), Element.ALIGN_LEFT));
		String company = invoice.taxNumber() == null ? ""
				: invoice.address() + "\nTax number: " + invoice.taxNumber() + "\n";
		parties.addCell(text(company + invoice.customerPhone() + "\n" + invoice.customerEmail(), font(regular, 9),
				Element.ALIGN_LEFT));
		var first = invoice.details().getFirst();
		parties.addCell(text(monthly ? "Repairs: " + summary.repairs() : first.vehicle() + "\n" + first.orderNumber(),
				font(regular, 9), Element.ALIGN_LEFT));
		parties.setSpacingAfter(28);
		document.add(parties);

		var lines = table(5, 1.4f, 2.2f, 2.2f);
		lines.setHeaderRows(1); // Repeated on every page.
		for (String title : new String[] { "Description", "Quantity", "Unit price", "Amount" }) {
			lines.addCell(underlined(text(title, font(bold, 9), side(title.equals("Description"))), Color.BLACK));
		}
		for (var repair : invoice.details()) {
			if (monthly) {
				lines.addCell(repairTitle(repair, shop.timeZone()));
				var subtotal = underlined(text(money.format(repair.subtotal()), font(bold, 9), Element.ALIGN_RIGHT), LINE);
				subtotal.setPaddingTop(12);
				lines.addCell(subtotal);
			}
			addLines(lines, repair, money);
		}
		lines.setSpacingAfter(16);
		document.add(lines);

		var totals = table(1, 1);
		totals.setWidthPercentage(50);
		totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
		totals.setKeepTogether(true);
		String currency = " " + shop.currency();
		total(totals, "Before tax", money.format(invoice.subtotal()) + currency, regular, 9);
		total(totals, "Tax (" + percent(invoice.taxRate()) + "%)", money.format(invoice.taxAmount()) + currency, regular, 9);
		total(totals, "Total", money.format(summary.total()) + currency, bold, 13);
		document.add(totals);

		document.close();
		return out.toByteArray();
	}

	private void addLines(PdfPTable lines, InvoiceRepair repair, NumberFormat money) {
		for (var line : repair.lines()) {
			String quantity = line.quantity().stripTrailingZeros().toPlainString()
					+ (line.type() == PriceLine.Type.LABOR ? " h" : "");
			lines.addCell(underlined(text(line.description(), font(regular, 9), Element.ALIGN_LEFT), LINE));
			lines.addCell(underlined(text(quantity, font(regular, 9), Element.ALIGN_RIGHT), LINE));
			lines.addCell(underlined(text(money.format(line.unitPrice()), font(regular, 9), Element.ALIGN_RIGHT), LINE));
			lines.addCell(underlined(text(money.format(line.lineTotal()), font(regular, 9), Element.ALIGN_RIGHT), LINE));
		}
	}

	private PdfPCell repairTitle(InvoiceRepair repair, ZoneId zone) {
		var cell = underlined(text("%s, %s, %s, %s".formatted(repair.orderNumber(), repair.plateNumber(),
				repair.vehicle(), DATE.format(repair.completedAt().atZone(zone))), font(bold, 9), Element.ALIGN_LEFT), LINE);
		cell.setColspan(3);
		cell.setPaddingTop(12);
		return cell;
	}

	private static void total(PdfPTable table, String label, String amount, BaseFont font, int size) {
		table.addCell(text(label, font(font, size), Element.ALIGN_LEFT));
		table.addCell(text(amount, font(font, size), Element.ALIGN_RIGHT));
	}

	private static PdfPTable table(float... widths) {
		var table = new PdfPTable(widths);
		table.setWidthPercentage(100);
		return table;
	}

	private static PdfPCell text(String content, Font font, int alignment) {
		var cell = new PdfPCell(new Phrase(content, font));
		// Joins the Arabic letters and puts them in the right order.
		cell.setRunDirection(PdfWriter.RUN_DIRECTION_LTR);
		cell.setHorizontalAlignment(alignment);
		cell.setBorder(Rectangle.NO_BORDER);
		cell.setPadding(0);
		cell.setPaddingTop(3);
		cell.setPaddingBottom(3);
		cell.setLeading(0, 1.4f);
		return cell;
	}

	private static PdfPCell underlined(PdfPCell cell, Color color) {
		cell.setBorder(Rectangle.BOTTOM);
		cell.setBorderColor(color);
		cell.setPaddingBottom(7);
		return cell;
	}

	private static int side(boolean left) {
		return left ? Element.ALIGN_LEFT : Element.ALIGN_RIGHT;
	}

	private static Font font(BaseFont base, float size) {
		return new Font(base, size);
	}

	private static String percent(BigDecimal rate) {
		return rate.stripTrailingZeros().toPlainString();
	}

	/** 1,145.000 for the dinar, 1,145.00 for the euro. */
	private static NumberFormat money(String currency) {
		int decimals = Math.max(0, Currency.getInstance(currency).getDefaultFractionDigits());
		var format = NumberFormat.getNumberInstance(Locale.ENGLISH);
		format.setMinimumFractionDigits(decimals);
		format.setMaximumFractionDigits(decimals);
		return format;
	}

	private static BaseFont load(String file) {
		try (var font = new ClassPathResource("net/sf/jasperreports/fonts/dejavu/" + file).getInputStream()) {
			return BaseFont.createFont(file, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, font.readAllBytes(), null);
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

}
