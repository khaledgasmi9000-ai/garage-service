package com.garage.notification;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Sends the email of each event. A crash between sending and saving may send one twice: this is accepted. */
@Component
class EventListener {

	private final JsonMapper json;
	private final Inbox inbox;
	private final EmailWriter writer;
	private final JavaMailSender mail;
	private final EmailLog log;
	private final TransactionTemplate transaction;
	private final String from;

	EventListener(JsonMapper json, Inbox inbox, EmailWriter writer, JavaMailSender mail, EmailLog log,
			TransactionTemplate transaction, @Value("${garage.mail-from}") String from) {
		this.json = json;
		this.inbox = inbox;
		this.writer = writer;
		this.mail = mail;
		this.log = log;
		this.transaction = transaction;
		this.from = from;
	}

	@RabbitListener(queues = Messaging.QUEUE)
	void receive(Message message) {
		JsonNode event = json.readTree(message.getBody());
		String id = event.get("eventId").asString();
		String type = event.get("type").asString();
		transaction.executeWithoutResult(status -> {
			if (inbox.isNew(id)) {
				writer.write(type, event.get("payload")).ifPresent(email -> send(id, type, email));
			}
		});
	}

	private void send(String eventId, String type, Email email) {
		var message = new SimpleMailMessage();
		message.setFrom(from);
		message.setTo(email.to());
		message.setSubject(email.subject());
		message.setText(email.body());
		try {
			mail.send(message);
		}
		catch (MailException e) {
			log.failed(eventId, type, email, e.getMessage());
			throw e;
		}
		log.sent(eventId, type, email);
	}

}
