package com.slotsync.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class ProviderDtos {

    private ProviderDtos() {}

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProviderProfileRequest {
        @NotBlank(message = "Specialization is required")
        @Size(max = 100)
        private String specialization;

        @NotBlank(message = "Qualification is required")
        @Size(max = 150)
        private String qualification;

        @NotNull(message = "Experience is required")
        @Min(value = 0, message = "Experience cannot be negative")
        private Integer experience;

        @NotNull(message = "Consultation fee is required")
        @DecimalMin(value = "0.00", message = "Consultation fee cannot be negative")
        private BigDecimal consultationFee;

        @Size(max = 2000)
        private String description;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProviderResponse {
        private Long id;
        private Long userId;
        private String name;
        private String email;
        private String specialization;
        private String qualification;
        private Integer experience;
        private BigDecimal consultationFee;
        private String description;
        private boolean active;
        private LocalDateTime createdAt;
    }
}
