package com.slotsync.messaging;

import com.rabbitmq.client.Channel;
import com.slotsync.entity.AuditLog;
import com.slotsync.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;

@Component
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class AuditEventConsumer {

    private final AuditLogRepository auditLogRepository;
    private final IdempotencyService idempotencyService;

    @RabbitListener(queues = RabbitMQConfig.AUDIT_QUEUE)
    @Transactional
    public void handleAuditEvent(AppointmentEventPayload event, Message message, Channel channel) throws IOException {
        long tag = message.getMessageProperties().getDeliveryTag();
        try {
            if (!idempotencyService.tryMarkProcessed(event.getEventId(), "audit-consumer")) {
                channel.basicAck(tag, false);
                return;
            }

            String details = String.format(
                    "Appointment #%d | Patient: %s | Provider: %s | Slot: %s | Status: %s%s",
                    event.getAppointmentId(),
                    event.getPatientEmail(),
                    event.getProviderName(),
                    event.getSlotStartTime(),
                    event.getStatus(),
                    event.getCancellationReason() != null ? " | Reason: " + event.getCancellationReason() : ""
            );

            auditLogRepository.save(AuditLog.builder()
                    .appointmentId(event.getAppointmentId())
                    .actorId(event.getActorId())
                    .action(event.getEventType())
                    .details(details)
                    .build());

            log.info("Recorded audit log for {} on appointment {}", event.getEventType(), event.getAppointmentId());
            channel.basicAck(tag, false);
        } catch (Exception ex) {
            log.error("Failed to process audit event {}: {}", event.getEventId(), ex.getMessage());
            channel.basicNack(tag, false, false);
        }
    }
}
