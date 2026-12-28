package com.garage.workshop.settings;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
class SettingsController {

	private final SettingsService settings;

	SettingsController(SettingsService settings) {
		this.settings = settings;
	}

	record Shop(String name, String address, String phone, String currency) {
	}

	@GetMapping("/api/public/shop")
	Shop shop() {
		var s = settings.current();
		return new Shop(s.shopName(), s.address(), s.phone(), s.currency());
	}

	@GetMapping("/api/workshop/settings")
	SettingsView settings() {
		return settings.current().view();
	}

	@PutMapping("/api/workshop/settings")
	@PreAuthorize("hasRole('ADMIN')")
	SettingsView change(@Valid @RequestBody SettingsView values) {
		return settings.change(values);
	}

}
