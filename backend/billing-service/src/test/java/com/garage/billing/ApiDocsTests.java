package com.garage.billing;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ApiDocsTests extends ApiTest {

	@Test
	void theDescriptionIsPublicAndShowsTheRoles() {
		var paths = get(CLIENT, "/api/docs/billing").ok().get("paths");
		assertThat(paths.propertyNames()).hasSize(9);
		assertThat(role(paths, "/api/billing/invoices")).endsWith("MANAGER");
		assertThat(role(paths, "/api/billing/invoices/{id}")).endsWith("all staff");
		assertThat(role(paths, "/api/billing/business/invoices")).endsWith("BUSINESS");
	}

	private static String role(tools.jackson.databind.JsonNode paths, String path) {
		return paths.get(path).get("get").get("description").asString();
	}

}
