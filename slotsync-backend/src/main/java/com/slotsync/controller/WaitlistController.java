package com.slotsync.controller;

import com.slotsync.dto.WaitlistDtos.WaitlistResponse;
import com.slotsync.security.CustomUserDetails;
import com.slotsync.service.WaitlistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "Waitlist", description = "Join provider waitlists and get notified automatically on cancellations")
public class WaitlistController {

    private final WaitlistService waitlistService;

    @PostMapping("/api/providers/{providerId}/waitlist")
    @PreAuthorize("hasRole('USER')")
    @Operation(summary = "Join a provider's waitlist for cancellation alerts")
    public ResponseEntity<WaitlistResponse> join(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long providerId
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(waitlistService.joinWaitlist(principal.getId(), providerId));
    }

    @GetMapping("/api/waitlist/my")
    @Operation(summary = "List logged-in patient's active waitlist entries")
    public ResponseEntity<List<WaitlistResponse>> myWaitlist(@AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(waitlistService.getMyWaitlist(principal.getId()));
    }

    @DeleteMapping("/api/waitlist/{id}")
    @Operation(summary = "Leave a waitlist entry")
    public ResponseEntity<Void> leave(
            @AuthenticationPrincipal CustomUserDetails principal,
            @PathVariable Long id
    ) {
        waitlistService.leaveWaitlist(id, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
