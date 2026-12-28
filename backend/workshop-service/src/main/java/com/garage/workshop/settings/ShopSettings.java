package com.garage.workshop.settings;

import java.math.BigDecimal;
import java.time.ZoneId;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** One row, created by Flyway. */
@Entity
public class ShopSettings {

	static final long ID = 1;

	@Id
	private Long id;
	private String shopName;
	private String address;
	private String phone;
	@JdbcTypeCode(SqlTypes.CHAR)
	private String currency;
	private BigDecimal taxRate;
	private BigDecimal laborRate;
	private String timeZone;

	protected ShopSettings() {
	}

	void update(SettingsView values) {
		shopName = values.shopName().trim();
		address = values.address().trim();
		phone = values.phone().trim();
		currency = values.currency();
		taxRate = values.taxRate();
		laborRate = values.laborRate();
	}

	SettingsView view() {
		return new SettingsView(shopName, address, phone, currency, taxRate, laborRate);
	}

	public String shopName() {
		return shopName;
	}

	public String address() {
		return address;
	}

	public String phone() {
		return phone;
	}

	public String currency() {
		return currency;
	}

	public BigDecimal taxRate() {
		return taxRate;
	}

	public ZoneId timeZone() {
		return ZoneId.of(timeZone);
	}

}
