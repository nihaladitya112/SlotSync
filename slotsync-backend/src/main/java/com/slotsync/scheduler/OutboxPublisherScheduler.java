package com.slotsync.scheduler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.slotsync.entity.OutboxEvent;
import com.slotsync.entity.OutboxStatus;
import com.slotsync.messaging.AppointmentEventPayload;
import com.slotsync.messaging.RabbitMQConfig;
import com.slotsync.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Outbox Relay: polls PENDING rows from `outbox_events` and publishes them to RabbitMQ.
 * Guarantees at-least-once delivery even if RabbitMQ was temporarily unreachable
 * during the original appointment booking transaction.
 */
@Component
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class OutboxPublisherScheduler {

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    @Value("${app.outbox.batch-size:50}")
    private int batchSize;

    @Value("${app.outbox.max-retries:5}")
    private int maxRetries;

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:3000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pending = outboxEventRepository.findByStatusOrderByCreatedAtAsc(
                OutboxStatus.PENDING,
                PageRequest.of(0, batchSize)
        );
        if (pending.isEmpty()) {
            return;
        }

        for (OutboxEvent event : pending) {
            try {
                AppointmentEventPayload payload = objectMapper.readValue(
                        event.getPayload(), AppointmentEventPayload.class
                );

                rabbitTemplate.convertAndSend(
                        RabbitMQConfig.EVENTS_TOPIC_EXCHANGE,
                        event.getEventType(),
                        payload,
                        msg -> {
                            msg.getMessageProperties().setMessageId(event.getEventId());
                            return msg;
                        }
                );

                event.setStatus(OutboxStatus.PUBLISHED);
                event.setPublishedAt(LocalDateTime.now());
                event.setLastError(null);
                outboxEventRepository.save(event);
                log.debug("Published outbox event {} ({})", event.getEventId(), event.getEventType());
            } catch (Exception ex) {
                int attempts = event.getRetryCount() + 1;
                event.setRetryCount(attempts);
                String msg = ex.getMessage();
                event.setLastError(msg != null && msg.length() > 990 ? msg.substring(0, 990) : msg);
                if (attempts >= maxRetries) {
                    event.setStatus(OutboxStatus.FAILED);
                    log.error("Outbox event {} permanently FAILED after {} attempts: {}",
                            event.getEventId(), attempts, ex.getMessage());
                } else {
                    log.warn("Outbox event {} publish attempt {} failed (will retry): {}",
                            event.getEventId(), attempts, ex.getMessage());
                }
                outboxEventRepository.save(event);
            }
        }
    }
}
