package com.garage.notification;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;

/** Turns an event into an email. The events hold everything needed: no other service is called. */
@Component
class EmailWriter {

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy 'at' HH:mm",
			Locale.ENGLISH);

	private final String webUrl;
	private final String shopEmail;

	EmailWriter(@Value("${garage.web-url}") String webUrl, @Value("${garage.shop-email}") String shopEmail) {
		this.webUrl = webUrl;
		this.shopEmail = shopEmail;
	}

	/** Empty when the event does not need an email. */
	Optional<Email> write(String type, JsonNode e) {
		return Optional.ofNullable(switch (type) {
			case "appointment.requested" -> e.has("total")
					? toClient(e, "Your quote: " + text(e, "title"),
							"%s for %s: %s, tax included. We will confirm the time of your visit."
								.formatted(text(e, "title"), text(e, "plateNumber"), total(e)),
							true)
					: toClient(e, "We received your request",
							"We will confirm the time of your diagnosis visit for %s.".formatted(text(e, "plateNumber")),
							true);
			case "appointment.confirmed" -> toClient(e, "Your visit is confirmed",
					"We expect %s on %s.".formatted(text(e, "plateNumber"), time(e)), true);
			case "appointment.rejected" -> toClient(e, "We cannot take your request",
					text(e, "reason").isEmpty() ? "Please call us to find another solution." : text(e, "reason"), false);
			case "appointment.cancelled" -> toClient(e, "Your visit is cancelled",
					"The visit of %s on %s will not take place. Call us to find another time."
						.formatted(text(e, "plateNumber"), time(e)),
					false);
			case "tracking.link-renewed" -> toClient(e, "Your new private link",
					"Follow the repair of %s here. The previous link no longer works.".formatted(text(e, "plateNumber")),
					true);
			case "quote.sent" -> toClient(e, "Your quote is ready",
					"Total: %s, tax included. The repair starts after your approval.".formatted(total(e)), true);
			case "repair.completed" -> toClient(e, "Your car is ready", "You can collect %s. Total: %s, tax included."
				.formatted(text(e, "plateNumber"), total(e)), true);
			case "invoice.issued" -> monthlyInvoice(e);
			case "order.cancelled" -> toClient(e, "Your repair was cancelled",
					"The repair of %s was cancelled. Call us if you have any questions.".formatted(text(e, "plateNumber")),
					true);
			case "quote.approved" -> toShop(e, "Quote approved: " + text(e, "orderNumber"),
					text(e, "contactName") + " approved the quote.");
			case "quote.refused" -> toShop(e, "Quote refused: " + text(e, "orderNumber"),
					text(e, "contactName") + " refused the quote."
							+ (text(e, "reason").isEmpty() ? "" : " Reason: " + text(e, "reason")));
			// Later events for the same order only update the screen.
			case "parts.unavailable" -> e.path("first").asBoolean(true)
					? toShop(e, "Parts missing: " + text(e, "orderNumber"),
							e.get("missing").valueStream().map(JsonNode::asString).collect(Collectors.joining(", ")))
					: null;
			case "stock.low" -> lowStock(e.get("parts"));
			default -> null;
		});
	}

	private Email toClient(JsonNode e, String subject, String message, boolean withLink) {
		var shop = e.get("shop");
		String phone = text(shop, "phone");
		String body = "Hello %s,\n\n%s\n\n%s%s%s\n".formatted(text(e, "contactName"), message,
				withLink ? "Follow your car: " + webUrl + "/track/" + text(e, "trackingToken") + "\n\n" : "",
				text(shop, "name"), phone.isEmpty() ? "" : "\n" + phone);
		return new Email(text(e, "contactEmail"), subject, body);
	}

	private Email monthlyInvoice(JsonNode e) {
		int repairs = e.get("repairs").asInt();
		String phone = text(e.get("shop"), "phone");
		String body = "Hello %s,\n\nInvoice %s of %s: %s for %s, %s, tax included.\n\nOpen the invoice: %s\n\n%s%s\n".formatted(
				text(e, "contactName"), text(e, "invoiceNumber"), text(e, "companyName"), text(e, "month"),
				repairs == 1 ? "1 repair" : repairs + " repairs", total(e),
				webUrl + "/business/invoices/" + e.get("invoiceId").asLong(), text(e.get("shop"), "name"),
				phone.isEmpty() ? "" : "\n" + phone);
		return new Email(text(e, "contactEmail"), "Your invoice for " + text(e, "month"), body);
	}

	private Email toShop(JsonNode e, String subject, String message) {
		return new Email(shopEmail, subject,
				message + "\n\nOpen the order: " + webUrl + "/staff/orders/" + e.get("repairOrderId").asLong() + "\n");
	}

	private Email lowStock(JsonNode parts) {
		String subject = parts.size() == 1 ? text(parts.get(0), "name") : parts.size() + " parts";
		String list = parts.valueStream()
			.map(part -> "- %s (%s): %d available, limit %d".formatted(text(part, "name"), text(part, "reference"),
					part.get("available").asInt(), part.get("limit").asInt()))
			.collect(Collectors.joining("\n"));
		return new Email(shopEmail, "Low stock: " + subject,
				"Time to order:\n\n" + list + "\n\nSee the parts to order: " + webUrl + "/staff/parts?low=true\n");
	}

	private static String text(JsonNode node, String field) {
		return node.path(field).asString("");
	}

	private static String total(JsonNode e) {
		return new BigDecimal(text(e, "total")).setScale(3, RoundingMode.HALF_UP).toPlainString() + " "
				+ text(e.get("shop"), "currency");
	}

	private static String time(JsonNode e) {
		return TIME.format(Instant.parse(text(e, "scheduledAt")).atZone(ZoneId.of(text(e.get("shop"), "timeZone"))));
	}

}
