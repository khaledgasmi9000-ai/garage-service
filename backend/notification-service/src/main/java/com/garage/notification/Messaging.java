package com.garage.notification;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

import org.springframework.amqp.core.Declarable;

/** Creates the exchange, the queue of this service, and its dead-letter queue for the events that keep failing. */
@Configuration
class Messaging {

	static final String EXCHANGE = "garage.events";
	static final String QUEUE = "notification.events";

	private static final List<String> EVENTS = List.of("appointment.*", "tracking.*", "quote.*", "parts.unavailable", "stock.low",
			"repair.completed", "order.cancelled", "invoice.issued");

	@Bean
	Declarables topology() {
		var exchange = new TopicExchange(EXCHANGE);
		Queue failed = QueueBuilder.durable(QUEUE + ".dlq").build();
		Queue queue = QueueBuilder.durable(QUEUE).deadLetterExchange("").deadLetterRoutingKey(failed.getName()).build();
		var all = new ArrayList<Declarable>(List.of(exchange, failed, queue));
		for (String event : EVENTS) {
			Binding binding = BindingBuilder.bind(queue).to(exchange).with(event);
			all.add(binding);
		}
		return new Declarables(all);
	}

}
