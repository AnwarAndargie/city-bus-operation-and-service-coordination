package com.busnexus.mq;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EVENTS_EXCHANGE = "busnexus.events";
    public static final String NOTIFICATION_QUEUE = "busnexus.notifications";
    public static final String WORKFLOW_QUEUE = "busnexus.workflow";
    public static final String ESCALATION_QUEUE = "busnexus.escalation";

    @Bean
    public DirectExchange eventsExchange() {
        return new DirectExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public Queue notificationQueue() {
        return new Queue(NOTIFICATION_QUEUE, true);
    }

    @Bean
    public Queue workflowQueue() {
        return new Queue(WORKFLOW_QUEUE, true);
    }

    @Bean
    public Queue escalationQueue() {
        return new Queue(ESCALATION_QUEUE, true);
    }

    @Bean
    public Binding notificationBinding(Queue notificationQueue, DirectExchange eventsExchange) {
        return BindingBuilder.bind(notificationQueue).to(eventsExchange).with("notification");
    }

    @Bean
    public Binding workflowBinding(Queue workflowQueue, DirectExchange eventsExchange) {
        return BindingBuilder.bind(workflowQueue).to(eventsExchange).with("workflow");
    }

    @Bean
    public Binding escalationBinding(Queue escalationQueue, DirectExchange eventsExchange) {
        return BindingBuilder.bind(escalationQueue).to(eventsExchange).with("escalation");
    }

    @Bean
    public Jackson2JsonMessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        return new RabbitAdmin(connectionFactory);
    }
}
