package com.slotsync.messaging;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppointmentEventPayload {
    private String eventId;
    private String eventType;
    private Long appointmentId;
    private Long patientId;
    private String patientName;
    private String patientEmail;
    private Long providerId;
    private Long providerUserId;
    private String providerName;
    private String specialization;
    private BigDecimal consultationFee;
    private Long slotId;
    private LocalDateTime slotStartTime;
    private LocalDateTime slotEndTime;
    private String status;
    private String cancellationReason;
    private Long actorId;
    private LocalDateTime occurredAt;
}
