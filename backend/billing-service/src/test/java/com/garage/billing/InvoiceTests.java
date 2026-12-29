package com.garage.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;

import com.garage.billing.events.Messaging;
import com.garage.billing.invoice.BillingService;

import tools.jackson.databind.JsonNode;

/** From the events of Workshop to the invoices, on a real MySQL and RabbitMQ. */
class InvoiceTests extends ApiTest {

	private static final AtomicLong NEXT = new AtomicLong(1);
	private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");
	private static final YearMonth THIS_MONTH = YearMonth.now(TUNIS);
	private static final YearMonth LAST_MONTH = THIS_MONTH.minusMonths(1);

	@Autowired
	RabbitTemplate rabbit;
	@Autowired
	BillingService billing;

	// ---- Events

	private void send(String eventId, String type, Map<String, ?> payload) {
		rabbit.send(Messaging.EXCHANGE, type, MessageBuilder
			.withBody(json.writeValueAsBytes(Map.of("eventId", eventId, "type", type, "payload", payload))).build());
		await().atMost(Duration.ofSeconds(10)).until(() -> jdbc
			.queryForObject("SELECT COUNT(*) FROM processed_event WHERE event_id = ?", Integer.class, eventId) == 1);
	}

	private void send(String type, Map<String, ?> payload) {
		send(UUID.randomUUID().toString(), type, payload);
	}

	/** A new customer, individual or company. */
	private long customer(boolean company) {
		long id = NEXT.getAndIncrement();
		if (company) {
			describe(id, "Company " + id, "TAX-" + id);
		}
		return id;
	}

	private void describe(long customer, String name, String taxNumber) {
		var client = new LinkedHashMap<String, Object>();
		client.put("customerId", customer);
		client.put("name", name);
		client.put("contactName", "Ines Mejri");
		client.put("email", "c" + customer + "@company.example");
		client.put("phone", "+216 71 555 200");
		client.put("taxNumber", taxNumber);
		client.put("address", taxNumber == null ? null : "Tunis");
		send("client.updated", client);
	}

	private void bill(long customer, String mode) {
		call(LEILA, "PUT", "/api/billing/clients/" + customer, Map.of("mode", mode)).ok();
	}

	private static User employee(long customer) {
		return new User("ines", "Ines Mejri", "" + customer, List.of("BUSINESS"));
	}

	private static Map<String, Object> payload(long order, long customer, String taxRate, Instant completedAt) {
		boolean twenty = taxRate.equals("20");
		var payload = new LinkedHashMap<String, Object>();
		payload.put("repairOrderId", order);
		payload.put("orderNumber", "RO-2026-" + order);
		payload.put("mechanicId", "id-of-sami");
		payload.put("plateNumber", order + " TU 77");
		payload.put("vehicle", "Peugeot 208");
		payload.put("customer", Map.of("id", customer, "name", "Client " + customer, "email", "c@mail.example", "phone",
				"+216 20 555 101"));
		payload.put("lines", List.of(Map.of("type", "LABOR", "description", "Work", "quantity", 1.5, "unitPrice", 35,
				"lineTotal", 52.5)));
		payload.put("subtotal", 52.5);
		payload.put("taxRate", new BigDecimal(taxRate));
		payload.put("taxAmount", twenty ? 10.5 : 9.975);
		payload.put("total", twenty ? 63 : 62.475);
		payload.put("completedAt", completedAt.toString());
		return payload;
	}

	/** Returns the number of the repair. */
	private long repair(long customer, String taxRate, Instant completedAt) {
		long order = NEXT.getAndIncrement();
		send("repair.completed", payload(order, customer, taxRate, completedAt));
		return order;
	}

	private long repair(long customer) {
		return repair(customer, "19", Instant.now());
	}

	private static Instant inTunis(LocalDateTime time) {
		return time.atZone(TUNIS).toInstant();
	}

	private JsonNode ofRepair(long order) {
		return get(LEILA, "/api/billing/repairs/" + order).ok();
	}

	private JsonNode invoiceOf(long order) {
		var state = ofRepair(order);
		assertThat(state.get("state").asString()).isEqualTo("ISSUED");
		return get(LEILA, "/api/billing/invoices/" + state.get("invoiceId").asLong()).ok();
	}

	private static void assertAmount(JsonNode actual, String expected) {
		assertThat(actual.decimalValue()).isEqualByComparingTo(expected);
	}

	// ---- One invoice per repair

	@Test
	void aFinishedRepairIsInvoicedAtOnce() {
		assertThat(ofRepair(987_654).get("state").asString()).isEqualTo("PREPARING");
		long order = repair(customer(false));
		var invoice = invoiceOf(order);
		assertThat(invoice.get("number").asString()).matches("INV-\\d{4}-\\d{4}");
		assertThat(invoice.get("month").isNull()).isTrue();
		assertThat(invoice.get("repairOrderId").asLong()).isEqualTo(order);
		assertThat(invoice.at("/details/0/lines")).hasSize(1);
		assertAmount(invoice.at("/details/0/lines/0/quantity"), "1.5");
		assertAmount(invoice.get("subtotal"), "52.5");
		assertAmount(invoice.get("total"), "62.475");
		for (String search : List.of(invoice.get("number").asString(), order + "77", "Client", "RO-2026-" + order)) {
			assertThat(get(LEILA, "/api/billing/invoices?search=" + search).ok().get("content").valueStream()
				.map(i -> i.get("id").asLong())).as(search).contains(invoice.get("id").asLong());
		}
	}

	@Test
	void theSameRepairIsNeverInvoicedTwice() {
		long customer = customer(false);
		long order = NEXT.getAndIncrement();
		var payload = payload(order, customer, "19", Instant.now());
		String eventId = UUID.randomUUID().toString();
		send(eventId, "repair.completed", payload);
		String number = invoiceOf(order).get("number").asString();
		send(eventId, "repair.completed", payload);
		send("repair.completed", payload); // Another event for the same repair.
		send("repair.completed", Map.of("repairOrderId", order, "invoiceNumber", "INV-2026-0001")); // The old format.

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM invoice WHERE customer_id = ?", Integer.class, customer))
			.isEqualTo(1);
		var next = invoiceOf(repair(customer)).get("number").asString();
		assertThat(last(next)).as("no number is lost").isEqualTo(last(number) + 1);
	}

	private static int last(String number) {
		return Integer.parseInt(number.substring(number.lastIndexOf('-') + 1));
	}

	@Test
	void anIssuedInvoiceNeverChanges() {
		long company = customer(true);
		long order = repair(company);
		var before = invoiceOf(order);
		describe(company, "Another name", "TAX-OTHER");
		assertThat(invoiceOf(order)).isEqualTo(before);

		String search = "/api/billing/invoices?search=" + before.get("number").asString();
		assertThat(get(LEILA, search).ok().get("totalElements").asInt()).isEqualTo(1);
		assertThat(get(LEILA, search + "&to=2020-01-01T00:00:00Z").ok().get("totalElements").asInt()).isZero();
	}

	@Test
	void theSettingsOfTheShopAreCopied() {
		send("shop.updated", Map.of("name", "Garage Test", "address", "Tunis", "phone", "71", "currency", "TND",
				"timeZone", "Africa/Tunis"));
		assertThat(jdbc.queryForObject("SELECT name FROM shop_details", String.class)).isEqualTo("Garage Test");
	}

	// ---- Rights

	@Test
	void onlyTheMechanicOfTheRepairAndTheManagersOpenAnInvoice() throws Exception {
		long order = repair(customer(false));
		long id = ofRepair(order).get("invoiceId").asLong();
		for (String path : List.of("/api/billing/invoices/" + id, "/api/billing/invoices/" + id + "/pdf",
				"/api/billing/repairs/" + order)) {
			assertThat(get(CLIENT, path).status()).as(path).isEqualTo(401);
			get(NOUR, path).refused(403, "FORBIDDEN");
			assertThat(download(SAMI, path).getStatus()).as(path).isEqualTo(200);
		}
		for (String path : List.of("invoices", "summary", "clients/1")) {
			assertThat(get(SAMI, "/api/billing/" + path).status()).as(path).isEqualTo(403);
		}
		var file = download(LEILA, "/api/billing/invoices/" + id + "/pdf");
		assertThat(file.getContentType()).isEqualTo("application/pdf");
		assertThat(file.getHeader("Content-Disposition")).startsWith("attachment").contains("INV-", ".pdf");
		assertThat(file.getContentAsByteArray()).startsWith("%PDF".getBytes());
		get(LEILA, "/api/billing/invoices/999999/pdf").refused(404, "NOT_FOUND");
	}

	@Test
	void aCompanyOnlyReachesItsOwnInvoices() throws Exception {
		long mine = customer(true);
		long other = customer(true);
		long id = ofRepair(repair(mine)).get("invoiceId").asLong();
		String base = "/api/billing/business/invoices";

		assertThat(get(employee(mine), base).ok().get("totalElements").asInt()).isEqualTo(1);
		get(employee(mine), base + "/" + id).ok();
		assertThat(download(employee(mine), base + "/" + id + "/pdf").getStatus()).isEqualTo(200);

		assertThat(get(employee(other), base + "?customerId=" + mine).ok().get("totalElements").asInt()).isZero();
		get(employee(other), base + "/" + id).refused(404, "NOT_FOUND");
		get(employee(other), base + "/" + id + "/pdf").refused(404, "NOT_FOUND");
		for (String path : List.of("invoices", "invoices/" + id, "invoices/" + id + "/pdf", "summary", "repairs/1",
				"clients/" + mine)) {
			assertThat(get(employee(mine), "/api/billing/" + path).status()).as(path).isEqualTo(403);
		}
		assertThat(get(LEILA, base).status()).isEqualTo(403);
		assertThat(get(CLIENT, base).status()).isEqualTo(401);
	}

	@Test
	void anAccountWithoutAValidCompanyReachesNothing() {
		long individual = customer(false);
		long id = ofRepair(repair(individual)).get("invoiceId").asLong();
		for (String company : new String[] { null, "", "0", "-1", "abc", "1 OR 1=1", "999999999", "" + individual,
				"99999999999999999999999" }) {
			var user = new User("nobody", "Nobody", company, List.of("BUSINESS"));
			get(user, "/api/billing/business/invoices").refused(403, "FORBIDDEN");
			get(user, "/api/billing/business/invoices/" + id).refused(403, "FORBIDDEN");
		}
	}

	// ---- One invoice per month

	@Test
	void aCompanyGetsOneInvoiceForTheMonth() {
		long company = customer(true);
		bill(company, "MONTHLY");
		long first = repair(company, "19", inTunis(LAST_MONTH.atDay(1).atStartOfDay()));
		// The last minute of the month in Tunis. The next one is already this month, but still the last one in UTC.
		long last = repair(company, "19", inTunis(THIS_MONTH.atDay(1).atStartOfDay()).minusSeconds(60));
		long next = repair(company, "19", inTunis(THIS_MONTH.atDay(1).atStartOfDay()).plusSeconds(60));
		long before = repair(company, "19", inTunis(LAST_MONTH.atDay(1).atStartOfDay()).minusSeconds(60));
		assertThat(ofRepair(first).get("state").asString()).isEqualTo("MONTHLY");

		billing.invoiceEndedMonths();
		assertThat(ofRepair(next).get("state").asString()).isEqualTo("MONTHLY");
		var invoice = invoiceOf(first);
		assertThat(invoice.get("month").asString()).isEqualTo(LAST_MONTH.toString());
		assertThat(invoice.get("customerName").asString()).isEqualTo("Company " + company);
		assertThat(invoice.get("taxNumber").asString()).isEqualTo("TAX-" + company);
		assertThat(invoice.get("details").valueStream().map(r -> r.get("repairOrderId").asLong()))
			.containsExactly(first, last);
		assertAmount(invoice.get("subtotal"), "105");
		assertAmount(invoice.get("taxAmount"), "19.95");
		assertAmount(invoice.get("total"), "124.95");
		assertThat(invoiceOf(before).get("month").asString()).isEqualTo(LAST_MONTH.minusMonths(1).toString());

		assertThat(billing.invoiceEndedMonths()).as("nothing left").isZero();
		assertThat(get(LEILA, "/api/billing/invoices?search=" + last + "77").ok().get("content").valueStream()
			.map(i -> i.get("id"))).as("found by any of its cars").contains(invoice.get("id"));

		// The mechanic learns the number, but the invoice also holds the repairs of others.
		var forSami = get(SAMI, "/api/billing/repairs/" + first).ok();
		assertThat(forSami.get("number")).isEqualTo(invoice.get("number"));
		assertThat(forSami.get("invoiceId").isNull()).isTrue();
		get(SAMI, "/api/billing/invoices/" + invoice.get("id").asLong()).refused(403, "FORBIDDEN");
		assertThat(get(employee(company), "/api/billing/business/invoices").ok().get("totalElements").asInt()).isEqualTo(2);

		var event = json.readTree(jdbc.queryForObject("""
				SELECT payload FROM outbox_event
				WHERE type = 'invoice.issued' AND JSON_VALUE(payload, '$.invoiceNumber') = ?""", String.class,
				invoice.get("number").asString()));
		assertThat(event.get("repairs").asInt()).isEqualTo(2);
		assertThat(event.get("contactEmail").asString()).isEqualTo("c" + company + "@company.example");
		assertAmount(event.get("total"), "124.95");
	}

	@Test
	void aLateRepairAndANewTaxRateHaveTheirOwnInvoice() {
		long company = customer(true);
		bill(company, "MONTHLY");
		var day = inTunis(LAST_MONTH.atDay(10).atTime(10, 0));
		long at19 = repair(company, "19", day);
		long at20 = repair(company, "20", day.plusSeconds(60));
		billing.invoiceEndedMonths();
		assertAmount(invoiceOf(at19).get("total"), "62.475");
		assertAmount(invoiceOf(at20).get("total"), "63");

		long late = repair(company, "19", day);
		billing.invoiceEndedMonths();
		assertThat(invoiceOf(late).get("number")).isNotEqualTo(invoiceOf(at19).get("number"));
		assertThat(invoiceOf(at19).get("details")).as("unchanged").hasSize(1);
		assertThat(invoiceOf(late).get("month").asString()).isEqualTo(LAST_MONTH.toString());
	}

	@Test
	void aChangeOfModeKeepsTheWaitingRepairs() {
		long company = customer(true);
		assertThat(get(LEILA, "/api/billing/clients/" + company).ok().get("mode").asString()).isEqualTo("PER_REPAIR");
		bill(company, "MONTHLY");
		long waiting = repair(company, "19", inTunis(LAST_MONTH.atDay(3).atTime(9, 0)));
		describe(company, "New name", "TAX-NEW");
		assertThat(get(LEILA, "/api/billing/clients/" + company).ok().get("mode").asString()).as("kept").isEqualTo("MONTHLY");
		bill(company, "PER_REPAIR");
		assertThat(ofRepair(waiting).get("state").asString()).isEqualTo("MONTHLY");
		assertThat(invoiceOf(repair(company)).get("month").isNull()).isTrue();

		// Even when the client is no longer a company.
		describe(company, "Ines Mejri", null);
		get(LEILA, "/api/billing/clients/" + company).refused(404, "NOT_FOUND");
		get(employee(company), "/api/billing/business/invoices").refused(403, "FORBIDDEN");
		billing.invoiceEndedMonths();
		assertThat(invoiceOf(waiting).get("customerName").asString()).isEqualTo("Ines Mejri");

		call(LEILA, "PUT", "/api/billing/clients/999999", Map.of("mode", "MONTHLY")).refused(404, "NOT_FOUND");
		call(LEILA, "PUT", "/api/billing/clients/" + company, Map.of()).refused(400, "INVALID_FIELDS");
	}

	// ---- Dashboard

	@Test
	void amountsAreInTheMonthOfTheShop() {
		var before = months();
		long invoice = ofRepair(repair(customer(false))).get("invoiceId").asLong();
		assertThat(months()).hasSize(6);
		assertThat(months().get(5).get("month").asString()).isEqualTo(THIS_MONTH.toString());
		assertThat(added(before, 5)).isEqualByComparingTo("62.475");

		// The first minute of the month in Tunis is still the month before in UTC.
		move(invoice, inTunis(THIS_MONTH.atDay(1).atTime(0, 1)));
		assertThat(added(before, 5)).isEqualByComparingTo("62.475");
		move(invoice, inTunis(THIS_MONTH.atDay(1).atTime(0, 1)).minusSeconds(120));
		assertThat(added(before, 5)).isZero();
		assertThat(added(before, 4)).isEqualByComparingTo("62.475");
	}

	private JsonNode months() {
		return get(LEILA, "/api/billing/summary").ok().get("months");
	}

	private BigDecimal added(JsonNode before, int month) {
		return months().get(month).get("total").decimalValue().subtract(before.get(month).get("total").decimalValue());
	}

	private void move(long invoice, Instant issuedAt) {
		String utc = issuedAt.toString().replace("T", " ").replace("Z", "");
		assertThat(jdbc.update("UPDATE invoice SET issued_at = '" + utc + "' WHERE id = ?", invoice)).isEqualTo(1);
	}

}
