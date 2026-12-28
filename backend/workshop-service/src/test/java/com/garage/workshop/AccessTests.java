package com.garage.workshop;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest
@Import(SecurityConfig.class)
class AccessTests {

	@Autowired
	MockMvc mvc;

	@Test
	void noTokenIsRefused() throws Exception {
		mvc.perform(get("/api/workshop/me")).andExpect(status().isUnauthorized());
	}

	@Test
	void aTokenWithoutAStaffRoleIsForbidden() throws Exception {
		mvc.perform(get("/api/workshop/me").with(staff("visitor"))).andExpect(status().isForbidden());
	}

	@Test
	void meReturnsTheWidestRole() throws Exception {
		mvc.perform(get("/api/workshop/me").with(staff("karim", "MANAGER", "ADMIN")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.role").value("ADMIN"))
			.andExpect(jsonPath("$.fullName").value("Full Name"));
	}

	/** A token like the ones Keycloak issues, read with the real converter. */
	static RequestPostProcessor staff(String username, String... roles) {
		Jwt token = Jwt.withTokenValue("test").header("alg", "none")
			.claim("preferred_username", username)
			.claim("name", "Full Name")
			.claim("email", username + "@garage.example")
			.claim("realm_access", Map.of("roles", List.of(roles)))
			.build();
		return jwt().jwt(token).authorities(SecurityConfig.tokenConverter().convert(token).getAuthorities());
	}

}
