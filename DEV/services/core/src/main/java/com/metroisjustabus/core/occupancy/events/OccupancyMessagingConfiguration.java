package com.metroisjustabus.core.occupancy.events;

import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "core.occupancy.events.enabled", havingValue = "true")
public class OccupancyMessagingConfiguration {

    static final String EXCHANGE = "ticketing.validation.events";
    static final String ACCEPTED = "validation.accepted";
    static final String QUEUE = "core.occupancy.validation-accepted";
    static final String DLQ = QUEUE + ".dlq";
    static final String LISTENER = "occupancyValidationListener";
    private static final String DLX = "core.occupancy.dlx";

    @Bean
    Declarables occupancyValidationTopology() {
        TopicExchange exchange = new TopicExchange(EXCHANGE);
        DirectExchange deadLetterExchange = new DirectExchange(DLX);
        Queue deadLetters = QueueBuilder.durable(DLQ).build();
        Queue queue = QueueBuilder.durable(QUEUE).quorum()
                .deadLetterExchange(DLX)
                .deadLetterRoutingKey(DLQ)
                .withArgument("x-dead-letter-strategy", "at-least-once")
                .withArgument("x-overflow", "reject-publish")
                .build();
        return new Declarables(exchange, deadLetterExchange, deadLetters, queue,
                BindingBuilder.bind(deadLetters).to(deadLetterExchange).with(DLQ),
                BindingBuilder.bind(queue).to(exchange).with(ACCEPTED));
    }

    @Bean
    SimpleRabbitListenerContainerFactory occupancyListenerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setAcknowledgeMode(AcknowledgeMode.AUTO);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }
}
