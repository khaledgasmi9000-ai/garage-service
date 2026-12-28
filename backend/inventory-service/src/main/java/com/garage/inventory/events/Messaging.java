package com.garage.inventory.events;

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
public class Messaging {

	public static final String EXCHANGE = "garage.events";
	public static final String QUEUE = "inventory.events";

	private static final List<String> EVENTS = List.of("parts.requested", "repair.completed", "order.cancelled");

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
