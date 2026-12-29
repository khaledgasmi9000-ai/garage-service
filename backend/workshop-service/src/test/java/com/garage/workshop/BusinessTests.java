package com.garage.workshop;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;

/** Companies, their portal, and above all what separates them. */
class BusinessTests extends ApiTest {

	private static final String BASE = "/api/business";
	private static final Map<String, Object> REVISION = Map.of("revision", 1);

	@BeforeEach
	void signIn() {
		staffSignIn();
	}

	private static Map<String, Object> customer(String email, String companyName) {
		var input = new LinkedHashMap<String, Object>();
		input.put("fullName", "Ines Mejri");
		input.put("email", email);
		input.put("phone", "+216 71 555 200");
		if (companyName != null) {
			input.put("company", Map.of("name", companyName, "taxNumber", "1234567/A/M/000", "address", "Tunis"));
		}
		return input;
	}

	/** An employee of a new company. */
	private User employee(String name, String companyName) {
		long id = post(LEILA, "/api/workshop/customers", customer(name + "@company.example", companyName)).ok()
			.get("id").asLong();
		return new User(name, "Employee " + name, "" + id, List.of("BUSINESS"));
	}

	private static Map<String, Object> visit(String plate, String problem, Long... services) {
		var form = new LinkedHashMap<String, Object>();
		form.put("type", services.length > 0 ? "FIXED_PRICE" : "DIAGNOSIS");
		form.put("serviceIds", List.of(services));
		form.put("problem", problem);
		form.put("phone", "+216 20 555 300");
		form.put("plateNumber", plate);
		form.put("make", "Citroen");
		form.put("model", "Berlingo");
		form.put("preferredAt", Instant.now().plus(Duration.ofDays(3)).toString());
		return form;
	}

	/** Books from the portal, checks the car in, and returns the number of the repair. */
	private long repair(User employee, String plate, String problem, Long... services) {
		post(employee, BASE + "/appointments", visit(plate, problem, services)).ok();
		long visit = jdbc.queryForObject("SELECT MAX(id) FROM appointment WHERE plate_number = ?", Long.class, plate);
		String order = checkIn(visit, SAMI);
		return Long.parseLong(order.substring(order.lastIndexOf('/') + 1));
	}

	private void sendQuote(long order) {
		String address = "/api/workshop/repair-orders/" + order;
		post(SAMI, address + "/diagnosis", Map.of("diagnosis", "Worn pads", "lines",
				List.of(Map.of("type", "LABOR", "description", "Replace", "quantity", 1, "unitPrice", 35)))).ok();
		post(SAMI, address + "/quote/send").ok();
	}

	@Test
	void aCompanyBooksFollowsAndApproves() {
		var ines = employee("ines", "Carthage Livraison");
		assertThat(get(ines, BASE + "/me").ok().get("companyName").asString()).isEqualTo("Carthage Livraison");

		long id = repair(ines, "700 TU 1", "Noise when braking");
		var row = get(ines, BASE + "/repair-orders?search=7001").ok().get("content").get(0);
		assertThat(row.get("bookedBy").asString()).isEqualTo("Employee ines");
		assertThat(row.has("mechanicName")).isFalse();
		assertThat(get(ines, BASE + "/vehicles").ok().get(0).get("plateNumber").asString()).isEqualTo("700 TU 1");

		String address = BASE + "/repair-orders/" + id;
		assertThat(get(ines, address).ok().get("quote").isNull()).as("a quote being written is hidden").isTrue();
		sendQuote(id);
		assertThat(get(ines, address).ok().at("/quote/total").asDouble()).isEqualTo(41.65);
		post(ines, address + "/quote/approve", Map.of("revision", 2)).refused(409, "QUOTE_CHANGED");
		assertThat(post(ines, address + "/quote/approve", REVISION).ok().get("orderStatus").asString())
			.isEqualTo("READY_FOR_REPAIR");
		post(ines, address + "/quote/refuse", REVISION).refused(409, "QUOTE_ALREADY_DECIDED");

		var staffView = get(LEILA, "/api/workshop/repair-orders/" + id).ok();
		assertThat(staffView.get("customerName").asString()).isEqualTo("Carthage Livraison");
		assertThat(staffView.get("history").valueStream().map(h -> h.get("changedBy").asString()))
			.contains("Employee ines");
	}

	@Test
	void theBookingGoesToTheEmployeeAndStaysWithTheCompany() {
		var ines = employee("ines2", "Company Two");
		long other = post(LEILA, "/api/workshop/customers", customer("other@company.example", "Other")).ok().get("id").asLong();
		post(ines, BASE + "/appointments", visit("701 tu 1", "Noise")).ok();
		assertThat(get(ines, BASE + "/appointments").ok()).hasSize(1);
		long id = jdbc.queryForObject("SELECT MAX(id) FROM appointment WHERE plate_number = '701 TU 1'", Long.class);
		assertThat(jdbc.queryForObject("SELECT contact_email FROM appointment WHERE id = ?", String.class, id))
			.isEqualTo("ines2@garage.example");

		String visit = "/api/workshop/appointments/" + id;
		post(LEILA, visit + "/confirm", Map.of("scheduledAt", Instant.now().toString())).ok();
		var order = post(LEILA, visit + "/check-in", Map.of("customerId", other)).ok();
		assertThat(order.get("customerName").asString()).as("the choice of the manager is ignored").isEqualTo("Company Two");
		assertThat(get(ines, BASE + "/appointments").ok()).as("started").isEmpty();

		post(ines, BASE + "/appointments", visit("701 TU 2", " ")).refused(400, "INVALID_FIELDS");
		var past = visit("701 TU 2", "Noise");
		past.put("preferredAt", "2020-01-01T08:00:00Z");
		post(ines, BASE + "/appointments", past).refused(400, "INVALID_FIELDS");
	}

	@Test
	void aCompanyCannotReachAnother() {
		var ines = employee("ines3", "Company Three");
		var youssef = employee("youssef", "Company Four");
		long id = repair(ines, "702 TU 1", "Noise");
		sendQuote(id);

		String address = BASE + "/repair-orders/" + id;
		get(youssef, address).refused(404, "NOT_FOUND");
		post(youssef, address + "/quote/approve", REVISION).refused(404, "NOT_FOUND");
		post(youssef, address + "/quote/refuse", REVISION).refused(404, "NOT_FOUND");
		assertThat(statusOf("/api/workshop/repair-orders/" + id)).isEqualTo("AWAITING_APPROVAL");
		for (String list : List.of("/repair-orders?search=7021", "/repair-orders?customerId=" + ines.company())) {
			assertThat(get(youssef, BASE + list).ok().get("totalElements").asInt()).as(list).isZero();
		}
		assertThat(get(youssef, BASE + "/vehicles").ok()).isEmpty();
		assertThat(get(youssef, BASE + "/appointments").ok()).isEmpty();
	}

	@Test
	void theRepairOfAnIndividualIsNotReachableEither() {
		String order = checkIn(book("703 TU 1", "Noise"), SAMI);
		var ines = employee("ines4", "Company Five");
		get(ines, BASE + order.substring("/api/workshop".length())).refused(404, "NOT_FOUND");
	}

	@Test
	void theAreasAreClosedToEachOther() {
		var ines = employee("ines5", "Company Six");
		for (String path : List.of("me", "repair-orders", "customers", "appointments", "settings", "invoices",
				"dashboard", "staff?role=MECHANIC")) {
			assertThat(get(ines, "/api/workshop/" + path).status()).as(path).isEqualTo(403);
		}
		for (String path : List.of("me", "vehicles", "appointments", "repair-orders", "repair-orders/1")) {
			assertThat(get(LEILA, BASE + "/" + path).status()).as(path).isEqualTo(403);
			assertThat(get(CLIENT, BASE + "/" + path).status()).as(path).isEqualTo(401);
		}
	}

	@Test
	void anAccountWithoutAValidCompanyReachesNothing() {
		checkIn(book("704 TU 1", "Noise"), SAMI);
		String individual = "" + get(LEILA, "/api/workshop/customers?search=704 tu 1").ok().at("/content/0/id").asLong();
		for (String company : new String[] { null, "", "0", "-1", "abc", "1 OR 1=1", "999999999", individual,
				"99999999999999999999999" }) {
			var user = new User("nobody", "Nobody", company, List.of("BUSINESS"));
			for (String path : List.of("/me", "/vehicles", "/appointments", "/repair-orders", "/repair-orders/1")) {
				get(user, BASE + path).refused(403, "FORBIDDEN");
			}
			post(user, BASE + "/appointments", visit("704 TU 2", "Noise")).refused(403, "FORBIDDEN");
		}
	}

	@Test
	void aCustomerBecomesACompanyAndTheirCarIsRecognised() {
		String order = checkIn(book("705 TU 1", "Noise"), SAMI);
		long id = get(LEILA, "/api/workshop/customers?search=705 tu 1").ok().at("/content/0/id").asLong();
		String address = "/api/workshop/customers/" + id;
		assertThat(updates(id)).as("individuals stay in Workshop").isEmpty();
		var incomplete = customer("fleet@company.example", "Fleet");
		incomplete.put("company", Map.of("name", "Fleet", "taxNumber", " ", "address", "Tunis"));
		call(LEILA, "PUT", address, incomplete).refused(400, "INVALID_FIELDS");
		post(LEILA, "/api/workshop/customers", customer("x@mail.example", null)).refused(400, "INVALID_FIELDS");
		assertThat(post(SAMI, "/api/workshop/customers", customer("x@mail.example", "X")).status()).isEqualTo(403);

		call(LEILA, "PUT", address, customer("fleet@company.example", "Fleet")).ok();
		assertThat(get(LEILA, "/api/workshop/customers?search=fleet").ok().at("/content/0/company/name").asString())
			.isEqualTo("Fleet");
		get(LEILA, order).ok();
		assertThat(updates(id)).singleElement().satisfies(client -> {
			assertThat(client.get("name").asString()).isEqualTo("Fleet");
			assertThat(client.get("contactName").asString()).isEqualTo("Ines Mejri");
			assertThat(client.get("taxNumber").asString()).isEqualTo("1234567/A/M/000");
		});

		// An employee uses the public form: the manager is told whose car it is.
		long visit = book("705 TU 1", "Again");
		var row = get(LEILA, "/api/workshop/appointments").ok().get("content").valueStream()
			.filter(v -> v.get("id").asLong() == visit).findFirst().orElseThrow();
		assertThat(row.at("/company/id").asLong()).isEqualTo(id);
	}

	@Test
	void billingIsToldWhenACompanyIsNoLongerOne() {
		var ines = employee("ines7", "Company Eight");
		call(LEILA, "PUT", "/api/workshop/customers/" + ines.company(), customer("ines7@company.example", null)).ok();
		assertThat(updates(Long.parseLong(ines.company()))).hasSize(2).last()
			.satisfies(client -> assertThat(client.get("taxNumber").isNull()).isTrue());
		get(ines, BASE + "/me").refused(403, "FORBIDDEN");
	}

	private List<JsonNode> updates(long customer) {
		return jdbc.queryForList("""
				SELECT payload FROM outbox_event
				WHERE type = 'client.updated' AND JSON_VALUE(payload, '$.customerId' RETURNING SIGNED) = ? ORDER BY id""",
				String.class, customer).stream().map(json::readTree).toList();
	}

	@Test
	void aNewCompanyEmailOnlyRenewsTheLinksOfItsContact() {
		var ines = employee("ines6", "Company Seven");
		repair(ines, "706 TU 1", "Noise");
		String link = link("706 TU 1");
		call(LEILA, "PUT", "/api/workshop/customers/" + ines.company(), customer("new@company.example", "Company Seven")).ok();
		get(CLIENT, link).ok();
	}

}
