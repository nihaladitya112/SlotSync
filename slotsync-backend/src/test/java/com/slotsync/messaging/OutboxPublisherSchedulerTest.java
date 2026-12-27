package com.slotsync.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.slotsync.entity.OutboxEvent;
import com.slotsync.entity.OutboxStatus;
import com.slotsync.repository.OutboxEventRepository;
import com.slotsync.scheduler.OutboxPublisherScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherSchedulerTest {

    @Mock private OutboxEventRepository outboxEventRepository;
    @Mock private RabbitTemplate rabbitTemplate;

    private OutboxPublisherScheduler scheduler;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        scheduler = new OutboxPublisherScheduler(outboxEventRepository, rabbitTemplate, objectMapper);
        ReflectionTestUtils.setField(scheduler, "batchSize", 50);
        ReflectionTestUtils.setField(scheduler, "maxRetries", 3);
    }

    @Test
    void publishPendingEvents_marksPublishedOnSuccess() throws Exception {
        AppointmentEventPayload payload = AppointmentEventPayload.builder()
                .eventId("evt-1").eventType(RabbitMQConfig.RK_APPOINTMENT_CREATED)
                .appointmentId(1L).occurredAt(LocalDateTime.now()).build();
        OutboxEvent event = OutboxEvent.builder()
                .id(1L).eventId("evt-1").eventType(RabbitMQConfig.RK_APPOINTMENT_CREATED)
                .payload(objectMapper.writeValueAsString(payload))
                .status(OutboxStatus.PENDING).retryCount(0).build();

        when(outboxEventRepository.findByStatusOrderByCreatedAtAsc(eq(OutboxStatus.PENDING), any(Pageable.class)))
                .thenReturn(List.of(event));

        scheduler.publishPendingEvents();

        assertEquals(OutboxStatus.PUBLISHED, event.getStatus());
        assertNotNull(event.getPublishedAt());
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitMQConfig.EVENTS_TOPIC_EXCHANGE),
                eq(RabbitMQConfig.RK_APPOINTMENT_CREATED),
                any(AppointmentEventPayload.class),
                any(MessagePostProcessor.class)
        );
    }

    @Test
    void publishPendingEvents_marksFailedAfterMaxRetries() throws Exception {
        AppointmentEventPayload payload = AppointmentEventPayload.builder()
                .eventId("evt-2").eventType(RabbitMQConfig.RK_APPOINTMENT_CREATED)
                .appointmentId(2L).occurredAt(LocalDateTime.now()).build();
        OutboxEvent event = OutboxEvent.builder()
                .id(2L).eventId("evt-2").eventType(RabbitMQConfig.RK_APPOINTMENT_CREATED)
                .payload(objectMapper.writeValueAsString(payload))
                .status(OutboxStatus.PENDING).retryCount(2).build();

        when(outboxEventRepository.findByStatusOrderByCreatedAtAsc(eq(OutboxStatus.PENDING), any(Pageable.class)))
                .thenReturn(List.of(event));
        doThrow(new RuntimeException("RabbitMQ broker down"))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class), any(MessagePostProcessor.class));

        scheduler.publishPendingEvents();

        assertEquals(OutboxStatus.FAILED, event.getStatus());
        assertEquals(3, event.getRetryCount());
        assertTrue(event.getLastError().contains("RabbitMQ broker down"));
    }
}
