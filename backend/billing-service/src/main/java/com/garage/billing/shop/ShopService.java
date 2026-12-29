package com.garage.billing.shop;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShopService {

	/** Content of the event shop.updated. */
	public record ShopUpdated(String name, String address, String phone, String currency, String timeZone) {
	}

	private final ShopRepository shops;

	ShopService(ShopRepository shops) {
		this.shops = shops;
	}

	public ShopDetails current() {
		return shops.findById(ShopDetails.ID).orElseThrow();
	}

	@Transactional
	public void update(ShopUpdated shop) {
		current().update(shop);
	}

}
