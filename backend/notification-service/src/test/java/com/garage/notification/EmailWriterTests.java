package com.garage.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

class EmailWriterTests {

	private final EmailWriter writer = new EmailWriter("http://web.example", "shop@garage.example");

	private static final String CLIENT = """
			"contactName": "Hela", "contactEmail": "hela@mail.example", "plateNumber": "187 TU 902",
			"title": "Oil change", "trackingToken": "abc",
			"shop": {"name": "Garage", "phone": "71", "currency": "TND", "timeZone": "Africa/Tunis"}""";

	private Email write(String type, String fields) {
		return writer.write(type, JsonMapper.shared().readTree("{" + fields + "}")).orElseThrow();
	}

	@Test
	void theQuoteOfABookingHasThreeDecimalsAndTheLink() {
		var email = write("appointment.requested", CLIENT + ", \"total\": 145.0");
		assertThat(email.to()).isEqualTo("hela@mail.example");
		assertThat(email.subject()).isEqualTo("Your quote: Oil change");
		assertThat(email.body()).contains("145.000 TND", "http://web.example/track/abc", "Garage\n71");
	}

	@Test
	void timesAreThoseOfTheShop() {
		assertThat(write("appointment.confirmed", CLIENT + ", \"scheduledAt\": \"2027-01-04T09:30:00Z\"").body())
			.contains("Monday 4 January 2027 at 10:30");
	}

	@Test
	void aSubjectStaysOnOneLine() {
		var email = write("quote.approved",
				"\"repairOrderId\": 1, \"contactName\": \"x\", \"orderNumber\": \"RO-1\\r\\nBcc: all@mail.example\"");
		assertThat(email.subject()).isEqualTo("Quote approved: RO-1 Bcc: all@mail.example");
	}

	@Test
	void theShopHearsAboutMissingPartsOnce() {
		String parts = "\"repairOrderId\": 7, \"orderNumber\": \"RO-7\", \"missing\": [\"1 × Belt\"], \"first\": ";
		assertThat(write("parts.unavailable", parts + "true").body()).contains("1 × Belt", "/staff/orders/7");
		assertThat(writer.write("parts.unavailable", JsonMapper.shared().readTree("{" + parts + "false}"))).isEmpty();
	}

	@Test
	void lowStockListsThePartsToOrder() {
		String belt = "{\"reference\": \"BLT\", \"name\": \"Belt\", \"available\": 1, \"limit\": 2}";
		var one = write("stock.low", "\"parts\": [" + belt + "]");
		assertThat(one.to()).isEqualTo("shop@garage.example");
		assertThat(one.subject()).isEqualTo("Low stock: Belt");
		assertThat(one.body()).contains("- Belt (BLT): 1 available, limit 2", "http://web.example/staff/parts?low=true");
		assertThat(write("stock.low", "\"parts\": [" + belt + "," + belt + "]").subject()).isEqualTo("Low stock: 2 parts");
	}

}
