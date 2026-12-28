package com.garage.workshop.stock;

import java.math.BigDecimal;

/** What Workshop needs to know about a part. The price always comes from Inventory, never from the browser. */
public interface PartCatalog {

	record Part(long id, String name, BigDecimal unitPrice) {
	}

	/** Fails with a clear message when the part does not exist. */
	Part part(long id);

}
