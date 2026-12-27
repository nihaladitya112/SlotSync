package com.slotsync.messaging;

import com.rabbitmq.client.Channel;
import com.slotsync.entity.Notification;
import com.slotsync.entity.NotificationType;
import com.slotsync.entity.User;
import com.slotsync.realtime.RealtimeEventService;
import com.slotsync.repository.NotificationRepository;
import com.slotsync.repository.UserRepository;
import com.slotsync.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.format.DateTimeFormatter;

@Component
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class NotificationConsumer {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");
    private static final int MAX_CONSUMER_RETRIES = 3;

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final IdempotencyService idempotencyService;
    private final RabbitTemplate rabbitTemplate;
    private final RealtimeEventService realtimeEventService;

    @RabbitListener(queues = RabbitMQConfig.CONFIRMATION_QUEUE)
    @Transactional
    public void handleConfirmation(AppointmentEventPayload event, Message message, Channel channel) throws IOException {
        processWithManualAck(event, message, channel, "confirmation-consumer", () -> {
            User patient = userRepository.findById(event.getPatientId()).orElse(null);
            if (patient != null) {
                saveNotification(
                        patient,
                        event.getAppointmentId(),
                        NotificationType.BOOKING_CONFIRMATION,
                        "Appointment Confirmed",
                        String.format("Your appointment with %s (%s) on %s is confirmed.",
                                event.getProviderName(),
                                event.getSpecialization(),
                                event.getSlotStartTime().format(FMT))
                );
            }
            User providerUser = userRepository.findById(event.getProviderUserId()).orElse(null);
            if (providerUser != null) {
                saveNotification(
                        providerUser,
                        event.getAppointmentId(),
                        NotificationType.BOOKING_CONFIRMATION,
                        "New Appointment Booked",
                        String.format("%s booked an appointment with you on %s.",
                                event.getPatientName(),
                                event.getSlotStartTime().format(FMT))
                );
            }
            log.info("Processed confirmation notifications for appointment {}", event.getAppointmentId());
        });
    }

    /**
     * Bridge from TopicExchange (appointment.cancelled) to FanoutExchange so both
     * patient and provider cancellation queues receive the event independently.
     */
    @RabbitListener(queues = RabbitMQConfig.CANCELLATION_QUEUE)
    public void fanOutCancellation(AppointmentEventPayload event, Message message, Channel channel) throws IOException {
        long tag = message.getMessageProperties().getDeliveryTag();
        try {
            if (idempotencyService.tryMarkProcessed(event.getEventId(), "cancellation-fanout-bridge")) {
                rabbitTemplate.convertAndSend(RabbitMQConfig.CANCELLATION_FANOUT_EXCHANGE, "", event);
                log.info("Fanned out cancellation event {} for appointment {}", event.getEventId(), event.getAppointmentId());
            }
            channel.basicAck(tag, false);
        } catch (Exception ex) {
            handleFailure(ex, message, channel, tag);
        }
    }

    @RabbitListener(queues = RabbitMQConfig.CANCELLATION_PATIENT_QUEUE)
    @Transactional
    public void handleCancellationPatient(AppointmentEventPayload event, Message message, Channel channel) throws IOException {
        processWithManualAck(event, message, channel, "cancellation-patient-consumer", () -> {
            User patient = userRepository.findById(event.getPatientId()).orElse(null);
            if (patient != null) {
                String reason = event.getCancellationReason() != null && !event.getCancellationReason().isBlank()
                        ? " Reason: " + event.getCancellationReason()
                        : "";
                saveNotification(
                        patient,
                        event.getAppointmentId(),
                        NotificationType.CANCELLATION,
                        "Appointment Cancelled",
                        String.format("Your appointment with %s on %s was cancelled.%s",
                                event.getProviderName(),
                                event.getSlotStartTime().format(FMT),
                                reason)
                );
            }
        });
    }

    @RabbitListener(queues = RabbitMQConfig.CANCELLATION_PROVIDER_QUEUE)
    @Transactional
    public void handleCancellationProvider(AppointmentEventPayload event, Message message, Channel channel) throws IOException {
        processWithManualAck(event, message, channel, "cancellation-provider-consumer", () -> {
            User providerUser = userRepository.findById(event.getProviderUserId()).orElse(null);
            if (providerUser != null) {
                String reason = event.getCancellationReason() != null && !event.getCancellationReason().isBlank()
                        ? " Reason: " + event.getCancellationReason()
                        : "";
                saveNotification(
                        providerUser,
                        event.getAppointmentId(),
                        NotificationType.CANCELLATION,
                        "Appointment Cancelled by Participant",
                        String.format("Appointment with %s on %s was cancelled. The slot is now available again.%s",
                                event.getPatientName(),
                                event.getSlotStartTime().format(FMT),
                                reason)
                );
            }
        });
    }

    @RabbitListener(queues = RabbitMQConfig.REMINDER_QUEUE)
    @Transactional
    public void handleReminder(AppointmentEventPayload event, Message message, Channel channel) throws IOException {
        processWithManualAck(event, message, channel, "reminder-consumer", () -> {
            User patient = userRepository.findById(event.getPatientId()).orElse(null);
            if (patient != null) {
                saveNotification(
                        patient,
                        event.getAppointmentId(),
                        NotificationType.REMINDER,
                        "Upcoming Appointment Reminder",
                        String.format("Reminder: You have an appointment with %s (%s) on %s.",
                                event.getProviderName(),
                                event.getSpecialization(),
                                event.getSlotStartTime().format(FMT))
                );
            }
            log.info("Processed reminder notification for appointment {}", event.getAppointmentId());
        });
    }

    @RabbitListener(queues = RabbitMQConfig.REVIEW_PROMPT_QUEUE)
    @Transactional
    public void handleCompletedReviewPrompt(AppointmentEventPayload event, Message message, Channel channel) throws IOException {
        processWithManualAck(event, message, channel, "review-prompt-consumer", () -> {
            User patient = userRepository.findById(event.getPatientId()).orElse(null);
            if (patient != null) {
                saveNotification(
                        patient,
                        event.getAppointmentId(),
                        NotificationType.REVIEW_PROMPT,
                        "How was your visit?",
                        String.format("Your appointment with %s (%s) is complete. Rate your visit in My Appointments!",
                                event.getProviderName(),
                                event.getSpecialization())
                );
            }
            log.info("Sent review prompt notification for completed appointment {}", event.getAppointmentId());
        });
    }

    private void processWithManualAck(
            AppointmentEventPayload event,
            Message message,
            Channel channel,
            String consumerName,
            Runnable action
    ) throws IOException {
        long tag = message.getMessageProperties().getDeliveryTag();
        try {
            if (!idempotencyService.tryMarkProcessed(event.getEventId(), consumerName)) {
                channel.basicAck(tag, false);
                return;
            }
            action.run();
            channel.basicAck(tag, false);
        } catch (Exception ex) {
            handleFailure(ex, message, channel, tag);
        }
    }

    private void handleFailure(Exception ex, Message message, Channel channel, long tag) throws IOException {
        Integer retries = message.getMessageProperties().getHeader("x-retry-count");
        int attempt = retries == null ? 0 : retries;
        log.error("Consumer failure on attempt {}: {}", attempt + 1, ex.getMessage());

        if (attempt < MAX_CONSUMER_RETRIES) {
            message.getMessageProperties().setHeader("x-retry-count", attempt + 1);
            rabbitTemplate.send(RabbitMQConfig.RETRY_EXCHANGE, RabbitMQConfig.RK_RETRY, message);
            channel.basicAck(tag, false);
        } else {
            // Reject without requeue so RabbitMQ routes the message to the DLX -> DLQ
            channel.basicNack(tag, false, false);
        }
    }

    private void saveNotification(User user, Long appointmentId, NotificationType type, String title, String text) {
        Notification saved = notificationRepository.save(Notification.builder()
                .user(user)
                .appointmentId(appointmentId)
                .type(type)
                .title(title)
                .message(text)
                .read(false)
                .build());
        realtimeEventService.sendNotificationAfterCommit(user.getId(), NotificationService.toDto(saved));
    }
}
