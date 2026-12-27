package com.slotsync.messaging;

import com.rabbitmq.client.Channel;
import com.slotsync.entity.Notification;
import com.slotsync.entity.NotificationType;
import com.slotsync.entity.WaitlistEntry;
import com.slotsync.entity.WaitlistStatus;
import com.slotsync.realtime.RealtimeEventService;
import com.slotsync.repository.NotificationRepository;
import com.slotsync.repository.WaitlistEntryRepository;
import com.slotsync.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Independent fanout consumer bound to `slotsync.cancellation.fanout`.
 * When any appointment is cancelled, it notifies the oldest WAITING patient
 * on that provider's waitlist via database notification + live SSE toast.
 */
@Component
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class WaitlistConsumer {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

    private final WaitlistEntryRepository waitlistEntryRepository;
    private final NotificationRepository notificationRepository;
    private final IdempotencyService idempotencyService;
    private final RealtimeEventService realtimeEventService;

    @RabbitListener(queues = RabbitMQConfig.CANCELLATION_WAITLIST_QUEUE)
    @Transactional
    public void handleCancellationForWaitlist(AppointmentEventPayload event, Message message, Channel channel) throws IOException {
        long tag = message.getMessageProperties().getDeliveryTag();
        try {
            if (!idempotencyService.tryMarkProcessed(event.getEventId(), "waitlist-consumer")) {
                channel.basicAck(tag, false);
                return;
            }

            List<WaitlistEntry> waiting = waitlistEntryRepository
                    .findByProviderIdAndStatusOrderByCreatedAtAsc(event.getProviderId(), WaitlistStatus.WAITING);

            if (!waiting.isEmpty()) {
                WaitlistEntry next = waiting.get(0);
                next.setStatus(WaitlistStatus.NOTIFIED);
                next.setNotifiedAt(LocalDateTime.now());
                waitlistEntryRepository.save(next);

                Notification saved = notificationRepository.save(Notification.builder()
                        .user(next.getPatient())
                        .appointmentId(event.getAppointmentId())
                        .type(NotificationType.WAITLIST_ALERT)
                        .title("A Slot Just Opened Up!")
                        .message(String.format(
                                "Good news! A slot with %s (%s) on %s just became available. Book it now before it's taken!",
                                event.getProviderName(),
                                event.getSpecialization(),
                                event.getSlotStartTime().format(FMT)))
                        .read(false)
                        .build());

                realtimeEventService.sendNotificationAfterCommit(
                        next.getPatient().getId(),
                        NotificationService.toDto(saved)
                );
                log.info("Notified waitlisted patient {} for reopened slot with provider {}",
                        next.getPatient().getId(), event.getProviderId());
            }

            channel.basicAck(tag, false);
        } catch (Exception ex) {
            log.error("Failed to process waitlist cancellation event {}: {}", event.getEventId(), ex.getMessage());
            channel.basicNack(tag, false, false);
        }
    }
}
