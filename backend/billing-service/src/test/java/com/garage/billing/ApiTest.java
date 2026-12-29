package com.garage.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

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

/** Calls the API like the frontend does, on a real MySQL. The tests share one database: each uses its own parts. */
@SpringBootTest(properties = { "garage.outbox-delay-ms=3600000", "garage.monthly-first-look=600" })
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

	/** @param company number of the company in the token, as text */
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

	Answer get(User user, String path) {
		return call(user, "GET", path, Map.of());
	}

	Answer post(User user, String path) {
		return call(user, "POST", path, Map.of());
	}

	Answer post(User user, String path, Object body) {
		return call(user, "POST", path, body);
	}

	org.springframework.mock.web.MockHttpServletResponse download(User user, String path) throws Exception {
		return mvc.perform(request(HttpMethod.GET, path).with(token(user))).andReturn().getResponse();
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

}
