package com.garage.workshop.settings;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettingsService {

	private final SettingsRepository settings;

	SettingsService(SettingsRepository settings) {
		this.settings = settings;
	}

	public ShopSettings current() {
		return settings.findById(ShopSettings.ID).orElseThrow();
	}

	@Transactional
	SettingsView change(SettingsView values) {
		ShopSettings row = current();
		row.update(values);
		return row.view();
	}

}
