package com.slotsync.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.slotsync.entity.OutboxEvent;
import com.slotsync.entity.OutboxStatus;
import com.slotsync.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Writes domain events into the `outbox_events` table inside the caller's active
 * MySQL transaction (Transactional Outbox Pattern).
 *
 * This ensures appointment booking NEVER depends on RabbitMQ availability during
 * the synchronous booking transaction.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxEventWriter {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public OutboxEvent recordAppointmentEvent(String eventType, AppointmentEventPayload payload) {
        String eventId = UUID.randomUUID().toString();
        payload.setEventId(eventId);
        payload.setEventType(eventType);

        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize outbox event payload for " + eventType, ex);
        }

        OutboxEvent event = OutboxEvent.builder()
                .eventId(eventId)
                .aggregateType("APPOINTMENT")
                .aggregateId(payload.getAppointmentId())
                .eventType(eventType)
                .payload(json)
                .status(OutboxStatus.PENDING)
                .retryCount(0)
                .build();

        OutboxEvent saved = outboxEventRepository.save(event);
        log.debug("Recorded outbox event {} ({}) for appointment {}", eventId, eventType, payload.getAppointmentId());
        return saved;
    }
}
