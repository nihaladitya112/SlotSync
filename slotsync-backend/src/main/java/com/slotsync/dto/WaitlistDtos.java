package com.slotsync.dto;

import com.slotsync.entity.WaitlistStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

public final class WaitlistDtos {

    private WaitlistDtos() {}

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class WaitlistResponse {
        private Long id;
        private Long providerId;
        private String providerName;
        private String specialization;
        private WaitlistStatus status;
        private LocalDateTime notifiedAt;
        private LocalDateTime createdAt;
    }
}
