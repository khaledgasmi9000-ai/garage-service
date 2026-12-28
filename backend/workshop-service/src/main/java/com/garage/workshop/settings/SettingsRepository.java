package com.garage.workshop.settings;

import org.springframework.data.jpa.repository.JpaRepository;

interface SettingsRepository extends JpaRepository<ShopSettings, Long> {
}
