package com.slotsync.messaging;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology for SlotSync.
 *
 * Exchanges (each used where it fits naturally):
 *  - TopicExchange  (slotsync.events.topic)        : routes domain events by pattern (appointment.created, appointment.*)
 *  - FanoutExchange (slotsync.cancellation.fanout) : broadcasts cancellations to both patient and provider queues
 *  - DirectExchange (slotsync.dlx.direct)          : routes permanently failed messages to the DLQ
 *  - DirectExchange (slotsync.retry.direct)        : routes failed messages to a TTL retry queue before re-delivery
 */
@Configuration
public class RabbitMQConfig {

    // Exchanges
    public static final String EVENTS_TOPIC_EXCHANGE = "slotsync.events.topic";
    public static final String CANCELLATION_FANOUT_EXCHANGE = "slotsync.cancellation.fanout";
    public static final String DLX_EXCHANGE = "slotsync.dlx.direct";
    public static final String RETRY_EXCHANGE = "slotsync.retry.direct";

    // Routing Keys
    public static final String RK_APPOINTMENT_CREATED = "appointment.created";
    public static final String RK_APPOINTMENT_CANCELLED = "appointment.cancelled";
    public static final String RK_APPOINTMENT_RESCHEDULED = "appointment.rescheduled";
    public static final String RK_APPOINTMENT_COMPLETED = "appointment.completed";
    public static final String RK_APPOINTMENT_REMINDER = "appointment.reminder";
    public static final String RK_APPOINTMENT_ALL = "appointment.*";
    public static final String RK_DLQ = "appointment.dlq";
    public static final String RK_RETRY = "appointment.retry";

    // Queues
    public static final String CONFIRMATION_QUEUE = "appointment.confirmation.queue";
    public static final String CANCELLATION_QUEUE = "appointment.cancellation.queue";
    public static final String CANCELLATION_PATIENT_QUEUE = "appointment.cancellation.patient.queue";
    public static final String CANCELLATION_PROVIDER_QUEUE = "appointment.cancellation.provider.queue";
    public static final String CANCELLATION_WAITLIST_QUEUE = "appointment.waitlist.queue";
    public static final String REVIEW_PROMPT_QUEUE = "appointment.review.prompt.queue";
    public static final String REMINDER_QUEUE = "appointment.reminder.queue";
    public static final String AUDIT_QUEUE = "appointment.audit.queue";
    public static final String RETRY_QUEUE = "appointment.retry.queue";
    public static final String DLQ = "appointment.dlq";

    @Bean
    public TopicExchange eventsTopicExchange() {
        return new TopicExchange(EVENTS_TOPIC_EXCHANGE, true, false);
    }

    @Bean
    public FanoutExchange cancellationFanoutExchange() {
        return new FanoutExchange(CANCELLATION_FANOUT_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange retryExchange() {
        return new DirectExchange(RETRY_EXCHANGE, true, false);
    }

    @Bean
    public Queue confirmationQueue() {
        return durableWithDlx(CONFIRMATION_QUEUE);
    }

    @Bean
    public Queue cancellationQueue() {
        return durableWithDlx(CANCELLATION_QUEUE);
    }

    @Bean
    public Queue cancellationPatientQueue() {
        return durableWithDlx(CANCELLATION_PATIENT_QUEUE);
    }

    @Bean
    public Queue cancellationProviderQueue() {
        return durableWithDlx(CANCELLATION_PROVIDER_QUEUE);
    }

    @Bean
    public Queue cancellationWaitlistQueue() {
        return durableWithDlx(CANCELLATION_WAITLIST_QUEUE);
    }

    @Bean
    public Queue reviewPromptQueue() {
        return durableWithDlx(REVIEW_PROMPT_QUEUE);
    }

    @Bean
    public Queue reminderQueue() {
        return durableWithDlx(REMINDER_QUEUE);
    }

    @Bean
    public Queue auditQueue() {
        return durableWithDlx(AUDIT_QUEUE);
    }

    @Bean
    public Queue retryQueue() {
        return QueueBuilder.durable(RETRY_QUEUE)
                .ttl(5000)
                .deadLetterExchange(EVENTS_TOPIC_EXCHANGE)
                .build();
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(DLQ).build();
    }

    @Bean
    public Binding confirmationBinding(Queue confirmationQueue, TopicExchange eventsTopicExchange) {
        return BindingBuilder.bind(confirmationQueue).to(eventsTopicExchange).with(RK_APPOINTMENT_CREATED);
    }

    @Bean
    public Binding cancellationBinding(Queue cancellationQueue, TopicExchange eventsTopicExchange) {
        return BindingBuilder.bind(cancellationQueue).to(eventsTopicExchange).with(RK_APPOINTMENT_CANCELLED);
    }

    @Bean
    public Binding reminderBinding(Queue reminderQueue, TopicExchange eventsTopicExchange) {
        return BindingBuilder.bind(reminderQueue).to(eventsTopicExchange).with(RK_APPOINTMENT_REMINDER);
    }

    @Bean
    public Binding auditBinding(Queue auditQueue, TopicExchange eventsTopicExchange) {
        return BindingBuilder.bind(auditQueue).to(eventsTopicExchange).with(RK_APPOINTMENT_ALL);
    }

    @Bean
    public Binding cancellationPatientBinding(Queue cancellationPatientQueue, FanoutExchange cancellationFanoutExchange) {
        return BindingBuilder.bind(cancellationPatientQueue).to(cancellationFanoutExchange);
    }

    @Bean
    public Binding cancellationProviderBinding(Queue cancellationProviderQueue, FanoutExchange cancellationFanoutExchange) {
        return BindingBuilder.bind(cancellationProviderQueue).to(cancellationFanoutExchange);
    }

    @Bean
    public Binding cancellationWaitlistBinding(Queue cancellationWaitlistQueue, FanoutExchange cancellationFanoutExchange) {
        return BindingBuilder.bind(cancellationWaitlistQueue).to(cancellationFanoutExchange);
    }

    @Bean
    public Binding reviewPromptBinding(Queue reviewPromptQueue, TopicExchange eventsTopicExchange) {
        return BindingBuilder.bind(reviewPromptQueue).to(eventsTopicExchange).with(RK_APPOINTMENT_COMPLETED);
    }

    @Bean
    public Binding retryBinding(Queue retryQueue, DirectExchange retryExchange) {
        return BindingBuilder.bind(retryQueue).to(retryExchange).with(RK_RETRY);
    }

    @Bean
    public Binding dlqBinding(Queue deadLetterQueue, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(RK_DLQ);
    }

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter converter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(converter);
        return template;
    }

    private Queue durableWithDlx(String name) {
        return QueueBuilder.durable(name)
                .deadLetterExchange(DLX_EXCHANGE)
                .deadLetterRoutingKey(RK_DLQ)
                .build();
    }
}
