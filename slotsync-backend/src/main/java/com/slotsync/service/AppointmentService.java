package com.slotsync.service;

import com.slotsync.dto.AppointmentDtos.AppointmentResponse;
import com.slotsync.dto.PageResponse;
import com.slotsync.entity.*;
import com.slotsync.exception.BadRequestException;
import com.slotsync.exception.ConflictException;
import com.slotsync.exception.ForbiddenException;
import com.slotsync.exception.ResourceNotFoundException;
import com.slotsync.messaging.AppointmentEventPayload;
import com.slotsync.messaging.OutboxEventWriter;
import com.slotsync.messaging.RabbitMQConfig;
import com.slotsync.realtime.RealtimeEventService;
import com.slotsync.repository.AppointmentRepository;
import com.slotsync.repository.AppointmentSlotRepository;
import com.slotsync.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Core synchronous appointment booking service.
 *
 * Concurrency safety is guaranteed by three layered defenses:
 *  1. @Transactional (MySQL InnoDB ACID transaction boundary)
 *  2. @Lock(LockModeType.PESSIMISTIC_WRITE) -> SELECT ... FOR UPDATE on the slot row
 *  3. MySQL generated-column UNIQUE index `uk_appointments_active_slot` on `appointments.active_slot_id`
 *
 * RabbitMQ is NEVER on the critical booking path; events are written to `outbox_events`
 * inside the same DB transaction and published asynchronously by OutboxPublisherScheduler.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final AppointmentSlotRepository slotRepository;
    private final UserRepository userRepository;
    private final OutboxEventWriter outboxEventWriter;
    private final RealtimeEventService realtimeEventService;

    @Transactional
    public AppointmentResponse bookAppointment(Long patientId, Long slotId) {
        return bookAppointment(patientId, slotId, null, null);
    }

    @Transactional
    public AppointmentResponse bookAppointment(Long patientId, Long slotId, String reasonForVisit, String notes) {
        User patient = userRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found with id: " + patientId));

        if (!patient.isEnabled()) {
            throw new ForbiddenException("Patient account is disabled");
        }

        // Acquire exclusive MySQL row-level lock (SELECT ... FOR UPDATE) on the slot row
        AppointmentSlot slot = slotRepository.findByIdForUpdate(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment slot not found with id: " + slotId));

        if (!slot.getProvider().isActive() || !slot.getProvider().getUser().isEnabled()) {
            throw new ConflictException("This service provider is currently inactive");
        }

        if (slot.getProvider().getUser().getId().equals(patientId)) {
            throw new BadRequestException("A provider cannot book their own appointment slot");
        }

        if (slot.getStartTime().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Cannot book an appointment slot in the past");
        }

        if (slot.getStatus() != SlotStatus.AVAILABLE) {
            throw new ConflictException("This appointment slot is no longer available");
        }

        slot.setStatus(SlotStatus.BOOKED);
        slotRepository.save(slot);

        String refCode = "SS-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        Appointment appointment = Appointment.builder()
                .referenceCode(refCode)
                .patient(patient)
                .slot(slot)
                .status(AppointmentStatus.BOOKED)
                .bookingTime(LocalDateTime.now())
                .reasonForVisit(trimToNull(reasonForVisit))
                .notes(trimToNull(notes))
                .reminderSent(false)
                .build();

        // Flush immediately so any unique constraint violation surfaces inside this transaction
        Appointment saved = appointmentRepository.saveAndFlush(appointment);

        outboxEventWriter.recordAppointmentEvent(
                RabbitMQConfig.RK_APPOINTMENT_CREATED,
                buildPayload(saved, patientId)
        );
        realtimeEventService.sendSlotUpdateAfterCommit(
                slot.getProvider().getId(),
                SlotService.toResponse(slot)
        );

        log.info("Booked appointment {} for patient {} on slot {}", saved.getId(), patientId, slotId);
        return toResponse(saved);
    }

    @Transactional
    public AppointmentResponse cancelAppointment(Long appointmentId, Long actorId, Role actorRole, String reason) {
        Appointment appointment = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));

        boolean isPatient = appointment.getPatient().getId().equals(actorId);
        boolean isProvider = appointment.getSlot().getProvider().getUser().getId().equals(actorId);
        boolean isAdmin = actorRole == Role.ADMIN;

        if (!isPatient && !isProvider && !isAdmin) {
            throw new ForbiddenException("You are not authorized to cancel this appointment");
        }

        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new ConflictException("Only BOOKED appointments can be cancelled (current status: " + appointment.getStatus() + ")");
        }

        // Lock slot row before releasing availability
        AppointmentSlot slot = slotRepository.findByIdForUpdate(appointment.getSlot().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Associated slot not found"));

        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointment.setCancellationReason(reason == null ? null : reason.trim());
        Appointment saved = appointmentRepository.saveAndFlush(appointment);

        if (slot.getStartTime().isAfter(LocalDateTime.now())) {
            slot.setStatus(SlotStatus.AVAILABLE);
            slotRepository.save(slot);
            realtimeEventService.sendSlotUpdateAfterCommit(
                    slot.getProvider().getId(),
                    SlotService.toResponse(slot)
            );
        }

        outboxEventWriter.recordAppointmentEvent(
                RabbitMQConfig.RK_APPOINTMENT_CANCELLED,
                buildPayload(saved, actorId)
        );

        log.info("Cancelled appointment {} by user {} ({})", saved.getId(), actorId, actorRole);
        return toResponse(saved);
    }

    /**
     * Atomically reschedules a BOOKED appointment to another AVAILABLE slot of the same provider.
     * Acquires pessimistic locks on both slots in ascending ID order to prevent MySQL deadlocks.
     */
    @Transactional
    public AppointmentResponse rescheduleAppointment(Long appointmentId, Long actorId, Role actorRole, Long newSlotId) {
        Appointment appointment = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));

        boolean isPatient = appointment.getPatient().getId().equals(actorId);
        boolean isProvider = appointment.getSlot().getProvider().getUser().getId().equals(actorId);
        boolean isAdmin = actorRole == Role.ADMIN;

        if (!isPatient && !isProvider && !isAdmin) {
            throw new ForbiddenException("You are not authorized to reschedule this appointment");
        }

        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new ConflictException("Only BOOKED appointments can be rescheduled (current status: " + appointment.getStatus() + ")");
        }

        Long oldSlotId = appointment.getSlot().getId();
        if (oldSlotId.equals(newSlotId)) {
            throw new BadRequestException("Please choose a different slot to reschedule to");
        }

        // Lock both slots in ascending ID order to eliminate lock-order deadlocks
        Long firstId = Math.min(oldSlotId, newSlotId);
        Long secondId = Math.max(oldSlotId, newSlotId);
        AppointmentSlot first = slotRepository.findByIdForUpdate(firstId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment slot not found with id: " + firstId));
        AppointmentSlot second = slotRepository.findByIdForUpdate(secondId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment slot not found with id: " + secondId));

        AppointmentSlot oldSlot = oldSlotId.equals(firstId) ? first : second;
        AppointmentSlot newSlot = newSlotId.equals(firstId) ? first : second;

        if (!newSlot.getProvider().getId().equals(oldSlot.getProvider().getId())) {
            throw new BadRequestException("You can only reschedule to another slot with the same provider");
        }
        if (newSlot.getStartTime().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Cannot reschedule to a slot in the past");
        }
        if (newSlot.getStatus() != SlotStatus.AVAILABLE) {
            throw new ConflictException("The selected slot is no longer available");
        }

        if (oldSlot.getStartTime().isAfter(LocalDateTime.now())) {
            oldSlot.setStatus(SlotStatus.AVAILABLE);
            slotRepository.save(oldSlot);
        }
        newSlot.setStatus(SlotStatus.BOOKED);
        slotRepository.save(newSlot);

        appointment.setSlot(newSlot);
        appointment.setReminderSent(false);
        Appointment saved = appointmentRepository.saveAndFlush(appointment);

        outboxEventWriter.recordAppointmentEvent(
                RabbitMQConfig.RK_APPOINTMENT_RESCHEDULED,
                buildPayload(saved, actorId)
        );
        Long providerId = newSlot.getProvider().getId();
        realtimeEventService.sendSlotUpdateAfterCommit(providerId, SlotService.toResponse(oldSlot));
        realtimeEventService.sendSlotUpdateAfterCommit(providerId, SlotService.toResponse(newSlot));

        log.info("Rescheduled appointment {} from slot {} to slot {} by user {}", saved.getId(), oldSlotId, newSlotId, actorId);
        return toResponse(saved);
    }

    @Transactional
    public AppointmentResponse completeAppointment(Long appointmentId, Long actorId, Role actorRole) {
        Appointment appointment = appointmentRepository.findByIdWithDetails(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found with id: " + appointmentId));

        boolean isProvider = appointment.getSlot().getProvider().getUser().getId().equals(actorId);
        boolean isAdmin = actorRole == Role.ADMIN;

        if (!isProvider && !isAdmin) {
            throw new ForbiddenException("Only the assigned provider or an admin can complete this appointment");
        }

        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new ConflictException("Only BOOKED appointments can be marked COMPLETED (current status: " + appointment.getStatus() + ")");
        }

        appointment.setStatus(AppointmentStatus.COMPLETED);
        Appointment saved = appointmentRepository.saveAndFlush(appointment);

        outboxEventWriter.recordAppointmentEvent(
                RabbitMQConfig.RK_APPOINTMENT_COMPLETED,
                buildPayload(saved, actorId)
        );

        log.info("Completed appointment {} by user {} ({})", saved.getId(), actorId, actorRole);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<AppointmentResponse> getMyAppointments(Long patientId, AppointmentStatus status, Pageable pageable) {
        Page<AppointmentResponse> page = appointmentRepository
                .findByPatientIdAndStatus(patientId, status, pageable)
                .map(AppointmentService::toResponse);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public PageResponse<AppointmentResponse> getProviderAppointments(Long providerUserId, AppointmentStatus status, Pageable pageable) {
        Page<AppointmentResponse> page = appointmentRepository
                .findByProviderUserIdAndStatus(providerUserId, status, pageable)
                .map(AppointmentService::toResponse);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public PageResponse<AppointmentResponse> getAllAppointments(AppointmentStatus status, Pageable pageable) {
        Page<AppointmentResponse> page = appointmentRepository
                .findAllByStatus(status, pageable)
                .map(AppointmentService::toResponse);
        return PageResponse.from(page);
    }

    private AppointmentEventPayload buildPayload(Appointment a, Long actorId) {
        AppointmentSlot slot = a.getSlot();
        ProviderProfile provider = slot.getProvider();
        return AppointmentEventPayload.builder()
                .appointmentId(a.getId())
                .patientId(a.getPatient().getId())
                .patientName(a.getPatient().getName())
                .patientEmail(a.getPatient().getEmail())
                .providerId(provider.getId())
                .providerUserId(provider.getUser().getId())
                .providerName(provider.getUser().getName())
                .specialization(provider.getSpecialization())
                .consultationFee(provider.getConsultationFee())
                .slotId(slot.getId())
                .slotStartTime(slot.getStartTime())
                .slotEndTime(slot.getEndTime())
                .status(a.getStatus().name())
                .cancellationReason(a.getCancellationReason())
                .actorId(actorId)
                .occurredAt(LocalDateTime.now())
                .build();
    }

    public static AppointmentResponse toResponse(Appointment a) {
        AppointmentSlot s = a.getSlot();
        ProviderProfile p = s.getProvider();
        return AppointmentResponse.builder()
                .id(a.getId())
                .referenceCode(a.getReferenceCode())
                .patientId(a.getPatient().getId())
                .patientName(a.getPatient().getName())
                .patientEmail(a.getPatient().getEmail())
                .providerId(p.getId())
                .providerUserId(p.getUser().getId())
                .providerName(p.getUser().getName())
                .specialization(p.getSpecialization())
                .consultationFee(p.getConsultationFee())
                .slotId(s.getId())
                .slotStartTime(s.getStartTime())
                .slotEndTime(s.getEndTime())
                .status(a.getStatus())
                .bookingTime(a.getBookingTime())
                .reasonForVisit(a.getReasonForVisit())
                .notes(a.getNotes())
                .cancellationReason(a.getCancellationReason())
                .reminderSent(a.isReminderSent())
                .build();
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
