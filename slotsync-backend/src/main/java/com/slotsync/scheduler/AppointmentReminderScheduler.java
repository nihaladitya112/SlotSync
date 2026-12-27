package com.slotsync.scheduler;

import com.slotsync.entity.Appointment;
import com.slotsync.messaging.AppointmentEventPayload;
import com.slotsync.messaging.OutboxEventWriter;
import com.slotsync.messaging.RabbitMQConfig;
import com.slotsync.repository.AppointmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Periodically finds upcoming BOOKED appointments within the reminder window
 * and enqueues reminder events via the Transactional Outbox Pattern.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AppointmentReminderScheduler {

    private final AppointmentRepository appointmentRepository;
    private final OutboxEventWriter outboxEventWriter;

    @Value("${app.reminder.window-hours:24}")
    private long windowHours;

    @Scheduled(fixedDelayString = "${app.reminder.poll-interval-ms:60000}")
    @Transactional
    public void scheduleUpcomingReminders() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cutoff = now.plusHours(windowHours);

        List<Appointment> upcoming = appointmentRepository.findUpcomingAppointmentsNeedingReminder(now, cutoff);
        if (upcoming.isEmpty()) {
            return;
        }

        for (Appointment appointment : upcoming) {
            appointment.setReminderSent(true);
            appointmentRepository.save(appointment);

            AppointmentEventPayload payload = AppointmentEventPayload.builder()
                    .appointmentId(appointment.getId())
                    .patientId(appointment.getPatient().getId())
                    .patientName(appointment.getPatient().getName())
                    .patientEmail(appointment.getPatient().getEmail())
                    .providerId(appointment.getSlot().getProvider().getId())
                    .providerUserId(appointment.getSlot().getProvider().getUser().getId())
                    .providerName(appointment.getSlot().getProvider().getUser().getName())
                    .specialization(appointment.getSlot().getProvider().getSpecialization())
                    .consultationFee(appointment.getSlot().getProvider().getConsultationFee())
                    .slotId(appointment.getSlot().getId())
                    .slotStartTime(appointment.getSlot().getStartTime())
                    .slotEndTime(appointment.getSlot().getEndTime())
                    .status(appointment.getStatus().name())
                    .actorId(null)
                    .occurredAt(now)
                    .build();

            outboxEventWriter.recordAppointmentEvent(RabbitMQConfig.RK_APPOINTMENT_REMINDER, payload);
        }
        log.info("Scheduled {} upcoming appointment reminder events", upcoming.size());
    }
}
