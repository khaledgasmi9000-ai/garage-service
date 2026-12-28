package com.garage.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ApiDocsTests extends ApiTest {

	@Test
	void theDescriptionIsPublicAndShowsTheRoles() {
		var paths = get(CLIENT, "/api/docs/inventory").ok().get("paths");
		assertThat(paths.propertyNames()).hasSize(5);
		assertThat(paths.get("/api/inventory/parts").get("post").get("description").asString()).endsWith("MANAGER");
		assertThat(paths.get("/api/inventory/parts").get("get").get("description").asString()).endsWith("all staff");
		assertThat(paths.get("/api/inventory/parts").get("get").get("security")).isNotEmpty();
	}

}
