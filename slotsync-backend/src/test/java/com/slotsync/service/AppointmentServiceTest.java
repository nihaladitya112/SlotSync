package com.slotsync.service;

import com.slotsync.dto.AppointmentDtos.AppointmentResponse;
import com.slotsync.entity.*;
import com.slotsync.exception.BadRequestException;
import com.slotsync.exception.ConflictException;
import com.slotsync.exception.ForbiddenException;
import com.slotsync.exception.ResourceNotFoundException;
import com.slotsync.messaging.OutboxEventWriter;
import com.slotsync.messaging.RabbitMQConfig;
import com.slotsync.realtime.RealtimeEventService;
import com.slotsync.repository.AppointmentRepository;
import com.slotsync.repository.AppointmentSlotRepository;
import com.slotsync.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    @Mock private AppointmentRepository appointmentRepository;
    @Mock private AppointmentSlotRepository slotRepository;
    @Mock private UserRepository userRepository;
    @Mock private OutboxEventWriter outboxEventWriter;
    @Mock private RealtimeEventService realtimeEventService;

    @InjectMocks private AppointmentService appointmentService;

    private User patient;
    private User providerUser;
    private ProviderProfile provider;
    private AppointmentSlot availableSlot;

    @BeforeEach
    void setUp() {
        patient = User.builder().id(10L).name("Aarav").email("aarav@test.com").role(Role.USER).enabled(true).build();
        providerUser = User.builder().id(20L).name("Dr. Priya").email("priya@test.com").role(Role.SERVICE_PROVIDER).enabled(true).build();
        provider = ProviderProfile.builder()
                .id(30L).user(providerUser).specialization("Cardiology")
                .consultationFee(new BigDecimal("1200.00")).active(true).build();
        availableSlot = AppointmentSlot.builder()
                .id(100L).provider(provider)
                .startTime(LocalDateTime.now().plusDays(1))
                .endTime(LocalDateTime.now().plusDays(1).plusMinutes(45))
                .status(SlotStatus.AVAILABLE).build();
    }

    @Test
    void bookAppointment_succeeds_locksSlot_andWritesOutboxEvent() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(patient));
        when(slotRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(availableSlot));
        when(appointmentRepository.saveAndFlush(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            a.setId(500L);
            return a;
        });

        AppointmentResponse resp = appointmentService.bookAppointment(10L, 100L);

        assertEquals(500L, resp.getId());
        assertEquals(AppointmentStatus.BOOKED, resp.getStatus());
        assertEquals(SlotStatus.BOOKED, availableSlot.getStatus());
        verify(slotRepository).findByIdForUpdate(100L);
        verify(outboxEventWriter).recordAppointmentEvent(eq(RabbitMQConfig.RK_APPOINTMENT_CREATED), any());
        verify(realtimeEventService).sendSlotUpdateAfterCommit(eq(30L), any());
    }

    @Test
    void bookAppointment_rejectsPastSlot() {
        availableSlot.setStartTime(LocalDateTime.now().minusHours(2));
        when(userRepository.findById(10L)).thenReturn(Optional.of(patient));
        when(slotRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(availableSlot));

        assertThrows(BadRequestException.class, () -> appointmentService.bookAppointment(10L, 100L));
        verify(appointmentRepository, never()).saveAndFlush(any());
        verify(outboxEventWriter, never()).recordAppointmentEvent(any(), any());
    }

    @Test
    void bookAppointment_rejectsUnavailableSlot() {
        availableSlot.setStatus(SlotStatus.BOOKED);
        when(userRepository.findById(10L)).thenReturn(Optional.of(patient));
        when(slotRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(availableSlot));

        assertThrows(ConflictException.class, () -> appointmentService.bookAppointment(10L, 100L));
        verify(outboxEventWriter, never()).recordAppointmentEvent(any(), any());
    }

    @Test
    void bookAppointment_rejectsInvalidPatient() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> appointmentService.bookAppointment(999L, 100L));
    }

    @Test
    void cancelAppointment_releasesFutureSlot_andWritesOutboxEvent() {
        availableSlot.setStatus(SlotStatus.BOOKED);
        Appointment appt = Appointment.builder()
                .id(500L).patient(patient).slot(availableSlot).status(AppointmentStatus.BOOKED).build();

        when(appointmentRepository.findByIdWithDetails(500L)).thenReturn(Optional.of(appt));
        when(slotRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(availableSlot));
        when(appointmentRepository.saveAndFlush(any(Appointment.class))).thenAnswer(inv -> inv.getArgument(0));

        AppointmentResponse resp = appointmentService.cancelAppointment(500L, 10L, Role.USER, "Schedule conflict");

        assertEquals(AppointmentStatus.CANCELLED, resp.getStatus());
        assertEquals(SlotStatus.AVAILABLE, availableSlot.getStatus());
        verify(outboxEventWriter).recordAppointmentEvent(eq(RabbitMQConfig.RK_APPOINTMENT_CANCELLED), any());
        verify(realtimeEventService).sendSlotUpdateAfterCommit(eq(30L), any());
    }

    @Test
    void cancelAppointment_rejectsUnauthorizedUser() {
        Appointment appt = Appointment.builder()
                .id(500L).patient(patient).slot(availableSlot).status(AppointmentStatus.BOOKED).build();
        when(appointmentRepository.findByIdWithDetails(500L)).thenReturn(Optional.of(appt));

        assertThrows(ForbiddenException.class,
                () -> appointmentService.cancelAppointment(500L, 999L, Role.USER, "Hack"));
    }

    @Test
    void completeAppointment_rejectsCancelledAppointment() {
        Appointment appt = Appointment.builder()
                .id(500L).patient(patient).slot(availableSlot).status(AppointmentStatus.CANCELLED).build();
        when(appointmentRepository.findByIdWithDetails(500L)).thenReturn(Optional.of(appt));

        assertThrows(ConflictException.class,
                () -> appointmentService.completeAppointment(500L, 20L, Role.SERVICE_PROVIDER));
    }
}
