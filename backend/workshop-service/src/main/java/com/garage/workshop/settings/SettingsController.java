package com.garage.workshop.settings;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;

@RestController
class SettingsController {

	private final SettingsService settings;

	SettingsController(SettingsService settings) {
		this.settings = settings;
	}

	record Shop(String name, String address, String phone, String currency) {
	}

	@Operation(tags = "Client site", summary = "Shop name, address and phone")
	@GetMapping("/api/public/shop")
	Shop shop() {
		var s = settings.current();
		return new Shop(s.shopName(), s.address(), s.phone(), s.currency());
	}

	@Operation(tags = "Settings", summary = "Shop settings")
	@GetMapping("/api/workshop/settings")
	SettingsView settings() {
		return settings.current().view();
	}

	@Operation(tags = "Settings", summary = "Change the settings")
	@PutMapping("/api/workshop/settings")
	@PreAuthorize("hasRole('ADMIN')")
	SettingsView change(@Valid @RequestBody SettingsView values) {
		return settings.change(values);
	}

}
