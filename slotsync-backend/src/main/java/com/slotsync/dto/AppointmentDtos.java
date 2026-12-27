package com.slotsync.dto;

import com.slotsync.entity.AppointmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class AppointmentDtos {

    private AppointmentDtos() {}

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BookAppointmentRequest {
        @NotNull(message = "slotId is required")
        private Long slotId;

        @Size(max = 255, message = "Reason for visit must be at most 255 characters")
        private String reasonForVisit;

        @Size(max = 1000, message = "Notes must be at most 1000 characters")
        private String notes;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CancelAppointmentRequest {
        @Size(max = 500, message = "Cancellation reason must be at most 500 characters")
        private String reason;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RescheduleAppointmentRequest {
        @NotNull(message = "newSlotId is required")
        private Long newSlotId;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AppointmentResponse {
        private Long id;
        private String referenceCode;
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
        private AppointmentStatus status;
        private LocalDateTime bookingTime;
        private String reasonForVisit;
        private String notes;
        private String cancellationReason;
        private boolean reminderSent;
    }
}
