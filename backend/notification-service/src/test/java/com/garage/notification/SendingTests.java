package com.garage.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;

/** From the event to the inbox, on a real RabbitMQ, MySQL and mail server. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SendingTests {

	static final GenericContainer<?> MAILPIT = new GenericContainer<>("axllent/mailpit:v1.35.1").withExposedPorts(1025, 8025);

	@DynamicPropertySource
	static void mail(DynamicPropertyRegistry registry) {
		MAILPIT.start();
		registry.add("spring.mail.host", MAILPIT::getHost);
		registry.add("spring.mail.port", () -> MAILPIT.getMappedPort(1025));
	}

	@Autowired
	RabbitTemplate rabbit;
	@Autowired
	JdbcTemplate jdbc;

	@Test
	void anEventReceivedTwiceSendsOneEmail() {
		String id = UUID.randomUUID().toString();
		quoteApproved(id, "RO-1");
		quoteApproved(id, "RO-1");
		String last = UUID.randomUUID().toString();
		quoteApproved(last, "RO-2");
		await().atMost(Duration.ofSeconds(20)).until(() -> log(last).equals(List.of("SENT")));

		assertThat(log(id)).containsExactly("SENT");
		assertThat(inbox()).containsOnlyOnce("Quote approved: RO-1").contains("Quote approved: RO-2");
	}

	@Test
	void anEmailThatCannotBeSentIsLoggedAndPutAside() {
		String id = UUID.randomUUID().toString();
		send(id, "appointment.rejected", """
				{"contactName": "x", "contactEmail": "not an address", "plateNumber": "1", "reason": "Full",
				 "shop": {"name": "Garage", "phone": ""}}""");

		assertThat(rabbit.receive(Messaging.QUEUE + ".dlq", 20_000)).isNotNull();
		assertThat(log(id)).containsOnly("FAILED").hasSize(3);
	}

	@Test
	void lowStockReachesTheShop() {
		String id = UUID.randomUUID().toString();
		send(id, "stock.low", """
				{"parts": [{"reference": "BLT", "name": "Belt", "available": 1, "limit": 2}]}""");
		await().atMost(Duration.ofSeconds(20)).until(() -> log(id).equals(List.of("SENT")));
		assertThat(inbox()).contains("Low stock: Belt");
	}

	private void quoteApproved(String id, String order) {
		send(id, "quote.approved",
				"{\"repairOrderId\": 1, \"orderNumber\": \"" + order + "\", \"contactName\": \"Hela\", \"reason\": \"\"}");
	}

	private void send(String id, String type, String payload) {
		rabbit.send(Messaging.EXCHANGE, type, MessageBuilder.withBody(
				("{\"eventId\": \"" + id + "\", \"type\": \"" + type + "\", \"payload\": " + payload + "}").getBytes())
			.build());
	}

	private List<String> log(String eventId) {
		return jdbc.queryForList("SELECT status FROM email_log WHERE event_id = ?", String.class, eventId);
	}

	private static String inbox() {
		return RestClient.create("http://" + MAILPIT.getHost() + ":" + MAILPIT.getMappedPort(8025)).get()
			.uri("/api/v1/messages").retrieve().body(String.class);
	}

}
