package com.slotsync.dto;

import com.slotsync.entity.SlotStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

public final class SlotDtos {

    private SlotDtos() {}

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateSlotRequest {
        @NotNull(message = "Start time is required")
        private LocalDateTime startTime;

        @NotNull(message = "End time is required")
        private LocalDateTime endTime;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UpdateSlotRequest {
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private SlotStatus status;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SlotResponse {
        private Long id;
        private Long providerId;
        private String providerName;
        private String specialization;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private SlotStatus status;
        private LocalDateTime createdAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BulkSlotRequest {
        @NotNull(message = "Start date is required")
        private LocalDate startDate;

        @NotNull(message = "End date is required")
        private LocalDate endDate;

        @NotNull(message = "Daily start time is required")
        private LocalTime dailyStartTime;

        @NotNull(message = "Daily end time is required")
        private LocalTime dailyEndTime;

        @NotNull(message = "Slot duration is required")
        @Min(value = 10, message = "Slot duration must be at least 10 minutes")
        @Max(value = 240, message = "Slot duration must be at most 240 minutes")
        private Integer slotDurationMinutes;

        private Set<DayOfWeek> daysOfWeek;
        private LocalTime breakStartTime;
        private LocalTime breakEndTime;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class BulkSlotResponse {
        private int createdCount;
        private int skippedCount;
        private List<SlotResponse> createdSlots;
    }
}
