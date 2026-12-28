package com.garage.workshop;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import tools.jackson.databind.JsonNode;

class ApiDocsTests extends ApiTest {

	@Autowired
	RequestMappingHandlerMapping requestMappingHandlerMapping;

	private JsonNode docs() {
		return get(CLIENT, "/api/docs/workshop").ok();
	}

	@Test
	void everyEndpointIsDescribed() {
		var expected = new TreeSet<String>();
		requestMappingHandlerMapping.getHandlerMethods().forEach((mapping, method) -> {
			if (method.getBeanType().getPackageName().startsWith("com.garage")) {
				mapping.getMethodsCondition().getMethods().forEach(verb -> mapping.getPatternValues()
					.forEach(path -> expected.add(verb.name().toLowerCase() + " " + path)));
			}
		});
		var described = new TreeSet<String>();
		docs().get("paths").properties().forEach(path -> path.getValue().properties().forEach(operation -> {
			assertThat(operation.getValue().path("summary").asString("")).as(path.getKey()).isNotBlank();
			described.add(operation.getKey() + " " + path.getKey());
		}));
		assertThat(described).isNotEmpty().isEqualTo(expected);
	}

	@Test
	void theRoleComesFromTheRuleOfTheEndpoint() {
		var paths = docs().get("paths");
		assertThat(role(paths, "/api/workshop/customers", "get")).endsWith("**Role:** MANAGER");
		assertThat(role(paths, "/api/workshop/settings", "put")).endsWith("**Role:** ADMIN");
		assertThat(role(paths, "/api/workshop/settings", "get")).endsWith("**Role:** all staff");
	}

	@Test
	void onlyTheStaffAreaAsksForAToken() {
		docs().get("paths").properties().forEach(path -> path.getValue()
			.forEach(operation -> assertThat(operation.has("security")).as(path.getKey())
				.isEqualTo(!path.getKey().startsWith("/api/public/"))));
	}

	@Test
	void theFieldForBotsAndTheSignedInUserAreNotShown() {
		var docs = docs();
		var form = docs.at("/components/schemas/BookingRequest/properties");
		assertThat(form.has("plateNumber")).isTrue();
		assertThat(form.has("website")).isFalse();
		assertThat(docs.at("/paths/~1api~1workshop~1me/get").has("parameters")).isFalse();
	}

	private static String role(JsonNode paths, String path, String verb) {
		return paths.get(path).get(verb).get("description").asString();
	}

}
