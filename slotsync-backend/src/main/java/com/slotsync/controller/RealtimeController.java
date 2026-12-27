package com.slotsync.controller;

import com.slotsync.realtime.RealtimeEventService;
import com.slotsync.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequiredArgsConstructor
@Tag(name = "Realtime", description = "Server-Sent Events (SSE) streams for live notifications and slot availability")
public class RealtimeController {

    private final RealtimeEventService realtimeEventService;

    @GetMapping(value = "/api/notifications/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Subscribe to real-time notifications for the authenticated user")
    public SseEmitter streamNotifications(@AuthenticationPrincipal CustomUserDetails principal) {
        return realtimeEventService.subscribeUserNotifications(principal.getId());
    }

    @GetMapping(value = "/api/providers/{providerId}/slots/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Subscribe to live slot availability updates for a provider")
    public SseEmitter streamProviderSlots(@PathVariable Long providerId) {
        return realtimeEventService.subscribeProviderSlots(providerId);
    }
}
