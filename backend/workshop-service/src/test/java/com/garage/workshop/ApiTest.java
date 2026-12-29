package com.garage.workshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Calls the API like the frontend does, on a real MySQL. The tests share one database: each uses its own plate. */
@SpringBootTest(properties = { "garage.booking-limit=1000", "garage.outbox-delay-ms=3600000" })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
abstract class ApiTest {

	static final User SAMI = new User("sami", "Sami Trabelsi", "MECHANIC");
	static final User NOUR = new User("nour", "Nour Ben Ali", "MECHANIC");
	static final User LEILA = new User("leila", "Leila Mansour", "MANAGER");
	static final User KARIM = new User("karim", "Karim Haddad", "ADMIN", "MANAGER");
	static final User CLIENT = null;

	@Autowired
	MockMvc mvc;
	@Autowired
	JsonMapper json;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	FakeInventory inventory;

	/** @param company number of the company in the token, as text: Keycloak holds what the administrator typed */
	record User(String username, String fullName, String company, List<String> roles) {

		User(String username, String fullName, String... roles) {
			this(username, fullName, null, List.of(roles));
		}

	}

	record Answer(int status, JsonNode body) {

		JsonNode ok() {
			assertThat(status).as("%s", body).isBetween(200, 299);
			return body;
		}

		void refused(int expected, String code) {
			assertThat(status).as("%s", body).isEqualTo(expected);
			assertThat(body.path("code").asString("")).isEqualTo(code);
		}

	}

	Answer call(User user, String method, String path, Object body) {
		try {
			var request = request(HttpMethod.valueOf(method), path).contentType(MediaType.APPLICATION_JSON)
				.content(json.writeValueAsString(body));
			var response = mvc.perform(user == null ? request : request.with(token(user))).andReturn().getResponse();
			String text = response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
			return new Answer(response.getStatus(), json.readTree(text.isEmpty() ? "{}" : text));
		}
		catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	org.springframework.mock.web.MockHttpServletResponse download(User user, String path) throws Exception {
		return mvc.perform(request(HttpMethod.GET, path).with(token(user))).andReturn().getResponse();
	}

	Answer get(User user, String path) {
		return call(user, "GET", path, Map.of());
	}

	Answer post(User user, String path) {
		return call(user, "POST", path, Map.of());
	}

	Answer post(User user, String path, Object body) {
		return call(user, "POST", path, body);
	}

	/** A token like the ones Keycloak issues, read with the real converter. */
	private static RequestPostProcessor token(User user) {
		var token = Jwt.withTokenValue("test").header("alg", "none")
			.subject("id-of-" + user.username())
			.claim("preferred_username", user.username())
			.claim("name", user.fullName())
			.claim("email", user.username() + "@garage.example")
			.claim("realm_access", Map.of("roles", user.roles()));
		if (user.company() != null) {
			token.claim("customer_id", user.company());
		}
		return signed(token.build());
	}

	private static RequestPostProcessor signed(Jwt token) {
		return jwt().jwt(token).authorities(SecurityConfig.tokenConverter().convert(token).getAuthorities());
	}

	// ---- Steps shared by the tests

	void staffSignIn() {
		for (var user : List.of(SAMI, NOUR, LEILA, KARIM)) {
			get(user, "/api/workshop/me").ok();
		}
	}

	long service(String name, String price, long... partIds) {
		var parts = java.util.Arrays.stream(partIds).mapToObj(id -> Map.of("partId", id, "quantity", 1)).toList();
		return post(LEILA, "/api/workshop/services", Map.of("name", name, "description", "", "price", price, "parts", parts))
			.ok().get("id").asLong();
	}

	Map<String, Object> booking(String plate, String problem, Long... services) {
		var form = new LinkedHashMap<String, Object>();
		form.put("type", services.length > 0 ? "FIXED_PRICE" : "DIAGNOSIS");
		form.put("serviceIds", List.of(services));
		form.put("problem", problem);
		form.put("contactName", "Hela Gharbi");
		form.put("contactEmail", "hela@mail.example");
		form.put("contactPhone", "+216 22 555 102");
		form.put("plateNumber", plate);
		form.put("make", "Peugeot");
		form.put("model", "208");
		form.put("preferredAt", Instant.now().plus(Duration.ofDays(2)).toString());
		return form;
	}

	/** Books online and returns the id of the visit. */
	long book(String plate, String problem, Long... services) {
		post(CLIENT, "/api/public/appointments", booking(plate, problem, services)).ok();
		return jdbc.queryForObject("SELECT MAX(id) FROM appointment WHERE plate_number = ?", Long.class, plate);
	}

	String link(String plate) {
		return "/api/public/tracking/" + jdbc.queryForObject(
				"SELECT tracking_token FROM appointment WHERE plate_number = ? ORDER BY id DESC LIMIT 1", String.class,
				plate);
	}

	/** Confirms the visit, checks the car in and returns the address of the repair order. */
	String checkIn(long visit, User mechanic) {
		post(LEILA, "/api/workshop/appointments/" + visit + "/confirm", Map.of("scheduledAt", Instant.now().toString()))
			.ok();
		var order = post(LEILA, "/api/workshop/appointments/" + visit + "/check-in",
				Map.of("mechanicId", mechanic.username(), "mileage", 61250))
			.ok();
		return "/api/workshop/repair-orders/" + order.get("id").asLong();
	}

	String statusOf(String order) {
		return get(LEILA, order).ok().get("status").asString();
	}

	List<String> events(String plate) {
		return jdbc.queryForList(
				"SELECT type FROM outbox_event WHERE payload ->> '$.plateNumber' = ? ORDER BY id", String.class, plate);
	}

}
