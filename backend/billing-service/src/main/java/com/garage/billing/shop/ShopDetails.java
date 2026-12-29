package com.garage.billing.shop;

import java.time.ZoneId;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** One row, created by Flyway. */
@Entity
public class ShopDetails {

	static final long ID = 1;

	@Id
	private Long id;
	private String name;
	private String address;
	private String phone;
	@JdbcTypeCode(SqlTypes.CHAR)
	private String currency;
	private String timeZone;

	protected ShopDetails() {
	}

	void update(ShopService.ShopUpdated shop) {
		name = shop.name();
		address = shop.address();
		phone = shop.phone();
		currency = shop.currency();
		timeZone = shop.timeZone();
	}

	public String name() {
		return name;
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

	public ZoneId timeZone() {
		return ZoneId.of(timeZone);
	}

}
